package com.zxdesigner.builder;

import android.content.Context;

import dalvik.system.DexClassLoader;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Advanced 100% shell-free on-device APK compiler for Android 7–16 (API 24–36).
 *
 * Key hardening:
 *  - Exit code 127 fixed (zero bash/java/zip/keytool CLI needed)
 *  - Android 14+ DCL immutability fixed (POSIX 0444 read-only dex/jar files)
 *  - ECJ 4.6.1 with ALL .rsc/.properties resources bundled (zero java.compiler dependency)
 *  - FIXED D8/R8 NoSuchMethodException: addLibraryFiles/addProgramFiles/addClasspathFiles
 *    use java.util.Collection (verified against bundled d8.jar 34.0.0), with automatic
 *    multi-signature fallback: Collection -> Path[] -> Iterable
 *  - Smart D8 classpath separation: only merges bundled deps into classes.dex when
 *    generated sources actually reference them (prevents phone OOM & 65K overflow)
 *  - Optional R8 programmatic optimization helper (R8Command + R8.run)
 *  - True Multi-DEX packaging (classes.dex, classes2.dex, classes3.dex, ...)
 *  - Zip-slip-protected AAR extraction with timestamp caching
 *  - Full InvocationTargetException unwrapping + per-stage timing metrics
 */
public final class LocalApkCompiler {
    public interface Callback {
        void onStage(int stageIndex, String stageName, int percent);
        void onLog(String line, boolean isError, boolean isWarning);
    }

    private static ClassLoader cachedEcjLoader;
    private static String cachedEcjStamp = "";
    private static ClassLoader cachedD8Loader;
    private static String cachedD8Stamp = "";
    private static ClassLoader cachedKotlinLoader;
    private static String cachedKotlinStamp = "";

    private LocalApkCompiler() {}

    public static void clearLoaderCache() {
        cachedEcjLoader = null;
        cachedEcjStamp = "";
        cachedD8Loader = null;
        cachedD8Stamp = "";
        cachedKotlinLoader = null;
        cachedKotlinStamp = "";
    }

    public static File compile(Context ctx, File projectRoot, ToolchainManager tc, Callback cb) throws Throwable {
        return compile(ctx, projectRoot, tc, false, false, cb);
    }

    public static File compile(Context ctx, File projectRoot, ToolchainManager tc,
                               boolean skipOptionalDepsClasspath, Callback cb) throws Throwable {
        return compile(ctx, projectRoot, tc, skipOptionalDepsClasspath, false, cb);
    }

    public static File compile(Context ctx, File projectRoot, ToolchainManager tc,
                               boolean skipOptionalDepsClasspath, boolean useR8Shrink, Callback cb) throws Throwable {
        File aapt2 = tc.getNativeAapt2();
        File zipalign = tc.getNativeZipalign();
        if (aapt2 == null || zipalign == null) {
            throw new IllegalStateException("Native aapt2/zipalign binaries not found for " + tc.getDeviceAbis()
                    + ". Open Settings → Extract Toolchain, then retry.");
        }

        File tcDir = tc.getExtractedToolchainDir();
        File androidJar = new File(tcDir, "lib/android.jar");
        File lambdaStubs = new File(tcDir, "lib/core-lambda-stubs.jar");
        File ecjDex = new File(tcDir, "dex/ecj-dex.jar");
        File d8Dex = new File(tcDir, "dex/d8-dex.jar");
        File kotlinDex = new File(tcDir, "dex/kotlin-dex.jar");
        File depsDir = new File(tcDir, "deps");
        File optDir = new File(ctx.getCodeCacheDir(), "zx_dex_opt");
        if (!optDir.exists()) optDir.mkdirs();

        // Ensure Android 14+ DCL immutability BEFORE any DexClassLoader call
        ensureReadOnly(androidJar);
        ensureReadOnly(lambdaStubs);
        ecjDex = ensureReadOnly(ecjDex);
        d8Dex = ensureReadOnly(d8Dex);
        if (kotlinDex.exists()) ensureReadOnly(kotlinDex);

        File outDir = new File(projectRoot, "build_zx");
        deleteRecursive(outDir);
        File genDir = new File(outDir, "gen");
        File clsDir = new File(outDir, "classes");
        File dexDir = new File(outDir, "dex");
        genDir.mkdirs();
        clsDir.mkdirs();
        dexDir.mkdirs();

        File resDir = new File(projectRoot, "app/src/main/res");
        File manifestFile = new File(projectRoot, "app/src/main/AndroidManifest.xml");
        File javaSrcDir = new File(projectRoot, "app/src/main/java");
        if (usesGoogleMobileAdsSdk(javaSrcDir)) {
            throw new IllegalStateException("This project includes the real Google Mobile Ads SDK. The bundled offline compiler cannot download Google's AAR dependency. Build the exported Gradle project with GitHub Actions or Android Studio to compile AdMob correctly.");
        }
        File compiledResZip = new File(outDir, "compiled_res.zip");
        File unsignedApk = new File(outDir, "unsigned.apk");
        File unalignedApk = new File(outDir, "unaligned.apk");
        File alignedApk = new File(outDir, "aligned.apk");
        File signedApk = new File(outDir, "output-debug.apk");

        // 1. aapt2 compile
        long t0 = System.currentTimeMillis();
        cb.onStage(3, "4. Resource Compilation", 48);
        cb.onLog("Running native " + aapt2.getName() + " compile...", false, false);
        runNative(cb, aapt2.getAbsolutePath(), "compile", "--dir", resDir.getAbsolutePath(), "-o", compiledResZip.getAbsolutePath());
        cb.onLog("✓ aapt2 compile done (" + (System.currentTimeMillis() - t0) + " ms)", false, false);

        // 2. aapt2 link -> unsigned.apk + R.java (explicit min/target SDK for Android 14+ install)
        long t1 = System.currentTimeMillis();
        cb.onLog("Running native " + aapt2.getName() + " link (minSdk 24, targetSdk 34)...", false, false);
        runNative(cb, aapt2.getAbsolutePath(), "link",
                "-o", unsignedApk.getAbsolutePath(),
                "-I", androidJar.getAbsolutePath(),
                "--manifest", manifestFile.getAbsolutePath(),
                "--java", genDir.getAbsolutePath(),
                "--min-sdk-version", "24",
                "--target-sdk-version", "34",
                "--auto-add-overlay",
                compiledResZip.getAbsolutePath());
        cb.onLog("✓ aapt2 link done (" + (System.currentTimeMillis() - t1) + " ms)", false, false);

        // 3. Collect classpath: separate project libs from bundled deps to avoid phone OOM / 65K overflow.
        //    Sketchware-style: every generated project also carries its own lib/ folder with
        //    copies of the bundled deps (see ProjectCodeGenerator.copyBundledDepsToLib);
        //    lib/, libs/ and app/libs/ are all honoured as project-lib locations.
        cb.onLog("Preparing dependency classpath (bundled + project libs)...", false, false);
        List<File> bundledJars = new ArrayList<>();
        if (!skipOptionalDepsClasspath) {
            collectBundledDeps(ctx, depsDir, bundledJars);
        }
        List<File> projectLibJars = new ArrayList<>();
        collectProjectLibs(ctx, new File(projectRoot, "lib"), projectLibJars);
        collectProjectLibs(ctx, new File(projectRoot, "libs"), projectLibJars);
        collectProjectLibs(ctx, new File(projectRoot, "app/libs"), projectLibJars);

        List<File> allCpJars = new ArrayList<>();
        allCpJars.addAll(projectLibJars);
        allCpJars.addAll(bundledJars);
        cb.onLog("Classpath libs: " + projectLibJars.size() + " project + " + bundledJars.size() + " bundled", false, false);

        // 4. Kotlin compilation (only if generated project contains .kt sources)
        List<File> ktFiles = new ArrayList<>();
        collectFiles(javaSrcDir, ".kt", ktFiles);
        collectFiles(genDir, ".kt", ktFiles);
        if (!ktFiles.isEmpty()) {
            if (!kotlinDex.exists()) {
                throw new IllegalStateException("Project contains " + ktFiles.size() + " Kotlin (.kt) files but the bundled Kotlin compiler (dex/kotlin-dex.jar) is missing. "
                        + "Use the Native Java framework for on-device builds, or build this Compose project via GitHub Actions / Android Studio.");
            }
            compileKotlin(ktFiles, allCpJars, androidJar, clsDir, kotlinDex, optDir, cb);
        }

        // 5. In-process ECJ 4.6.1 Java compilation (read-only DEX for Android 14+)
        cb.onStage(5, "6. In-Process Java Compilation (ECJ)", 64);
        List<File> javaFiles = new ArrayList<>();
        collectFiles(javaSrcDir, ".java", javaFiles);
        collectFiles(genDir, ".java", javaFiles);
        cb.onLog("Compiling " + javaFiles.size() + " Java files in-process with ECJ 4.6.1...", false, false);

        if (!ecjDex.exists()) {
            throw new IllegalStateException("ecj-dex.jar missing in toolchain assets. Tap Auto-Fix or re-extract toolchain in Settings.");
        }
        StringBuilder cp = new StringBuilder();
        for (File j : allCpJars) {
            if (cp.length() > 0) cp.append(File.pathSeparator);
            cp.append(j.getAbsolutePath());
        }

        List<String> ecjArgs = new ArrayList<>();
        ecjArgs.add("-1.8");
        ecjArgs.add("-proc:none");
        ecjArgs.add("-nowarn");
        ecjArgs.add("-encoding");
        ecjArgs.add("UTF-8");
        ecjArgs.add("-bootclasspath");
        ecjArgs.add(androidJar.getAbsolutePath() + File.pathSeparator + lambdaStubs.getAbsolutePath());
        if (cp.length() > 0) {
            ecjArgs.add("-classpath");
            ecjArgs.add(cp.toString());
        }
        ecjArgs.add("-d");
        ecjArgs.add(clsDir.getAbsolutePath());
        for (File jf : javaFiles) ecjArgs.add(jf.getAbsolutePath());

        long t2 = System.currentTimeMillis();
        ClassLoader ecjLoader = getEcjLoader(ecjDex, optDir);
        StringWriter ecjOut = new StringWriter();
        StringWriter ecjErr = new StringWriter();
        boolean ok;
        try {
            Class<?> ecjMain = ecjLoader.loadClass("org.eclipse.jdt.internal.compiler.batch.Main");
            Class<?> progressCls = ecjLoader.loadClass("org.eclipse.jdt.core.compiler.CompilationProgress");
            Method compileMethod = findMethod(ecjMain, "compile", String[].class, PrintWriter.class, PrintWriter.class, progressCls);
            Object result = compileMethod.invoke(null, ecjArgs.toArray(new String[0]),
                    new PrintWriter(ecjOut, true), new PrintWriter(ecjErr, true), null);
            ok = Boolean.TRUE.equals(result);
        } catch (Throwable t) {
            Throwable root = unwrap(t);
            throw new IllegalStateException("ECJ engine error: " + describeThrowable(root), root);
        }

        if (ecjOut.toString().trim().length() > 0) cb.onLog(ecjOut.toString().trim(), false, false);
        if (ecjErr.toString().trim().length() > 0) cb.onLog(ecjErr.toString().trim(), !ok, ok);
        if (!ok) {
            throw new IllegalStateException("ECJ compilation failed:\n" + ecjErr);
        }
        cb.onLog("✓ ECJ compilation succeeded (" + (System.currentTimeMillis() - t2) + " ms)", false, false);

        // 6. In-process D8 / R8 DEX compilation via SAFE programmatic API (NO System.exit!)
        cb.onStage(6, useR8Shrink ? "7. R8 Shrinking & DEX Packaging" : "7. DEX Packaging (D8 + Multi-DEX)", 78);
        List<File> classFiles = new ArrayList<>();
        collectFiles(clsDir, ".class", classFiles);
        if (classFiles.isEmpty()) {
            throw new IllegalStateException("ECJ produced 0 .class files — check Java source errors.");
        }

        // Smart selection: only merge bundled deps into program dex if user code references them
        List<File> neededBundledAsProgram = new ArrayList<>();
        List<File> classpathOnlyDeps = new ArrayList<>();
        String combinedSrc = readCombinedSourceText(javaSrcDir, ktFiles);
        for (File dep : bundledJars) {
            if (isDependencyReferenced(dep.getName(), combinedSrc)) {
                neededBundledAsProgram.add(dep);
            } else {
                classpathOnlyDeps.add(dep);
            }
        }
        List<File> programJars = new ArrayList<>(projectLibJars);
        programJars.addAll(neededBundledAsProgram);

        cb.onLog("Dexing " + classFiles.size() + " classes ("
                + programJars.size() + " merged libs, " + classpathOnlyDeps.size() + " classpath-only) via "
                + (useR8Shrink ? "R8" : "D8") + "...", false, false);

        if (!d8Dex.exists()) {
            throw new IllegalStateException("d8-dex.jar missing in toolchain assets. Tap Auto-Fix or re-extract toolchain in Settings.");
        }

        long t3 = System.currentTimeMillis();
        List<File> libFiles = new ArrayList<>();
        libFiles.add(androidJar);
        if (lambdaStubs.exists()) libFiles.add(lambdaStubs);

        try {
            if (useR8Shrink) {
                runR8(d8Dex, optDir, classFiles, programJars, classpathOnlyDeps, libFiles, dexDir, cb);
            } else {
                runD8(d8Dex, optDir, classFiles, programJars, classpathOnlyDeps, libFiles, dexDir, cb);
            }
        } catch (Throwable firstDexErr) {
            Throwable root = unwrap(firstDexErr);
            // Smart recovery: if optional merged libs caused OOM / conflict / missing type, retry clean with app classes only
            if (!programJars.isEmpty()) {
                cb.onLog("WARN: " + (useR8Shrink ? "R8" : "D8") + " retry without bundled dep merge (" + describeThrowable(root) + ")...", false, true);
                deleteRecursive(dexDir);
                dexDir.mkdirs();
                List<File> allAsCp = new ArrayList<>(allCpJars);
                try {
                    runD8(d8Dex, optDir, classFiles, Collections.<File>emptyList(), allAsCp, libFiles, dexDir, cb);
                } catch (Throwable secondErr) {
                    Throwable r2 = unwrap(secondErr);
                    throw new IllegalStateException("D8 engine error: " + describeThrowable(r2), r2);
                }
            } else {
                throw new IllegalStateException((useR8Shrink ? "R8" : "D8") + " engine error: " + describeThrowable(root), root);
            }
        }

        List<File> dexFiles = collectDexFiles(dexDir);
        if (dexFiles.isEmpty()) {
            throw new IllegalStateException("D8/R8 did not produce any classes*.dex file.");
        }
        long dexBytes = 0;
        for (File df : dexFiles) dexBytes += df.length();
        cb.onLog("✓ Generated " + dexFiles.size() + " DEX file(s) (" + (dexBytes / 1024) + " KB) in " + (System.currentTimeMillis() - t3) + " ms", false, false);

        // 7. Pure Java Multi-DEX zip packaging (safe CRC32 for STORED resources.arsc!)
        cb.onLog("Packaging " + dexFiles.size() + " DEX file(s) into APK...", false, false);
        addAllDexToApk(unsignedApk, dexFiles, unalignedApk);

        // 8. zipalign
        long t4 = System.currentTimeMillis();
        cb.onLog("Aligning APK with " + zipalign.getName() + "...", false, false);
        runNative(cb, zipalign.getAbsolutePath(), "-f", "-p", "4", unalignedApk.getAbsolutePath(), alignedApk.getAbsolutePath());
        cb.onLog("✓ zipalign done (" + (System.currentTimeMillis() - t4) + " ms)", false, false);

        // 9. Pure Java apksig signing & verification (NO keytool!)
        cb.onStage(7, "8. APK Signing (In-Process apksig)", 90);
        cb.onLog("Generating RSA-2048 debug certificate & signing v1/v2/v3...", false, false);
        cb.onStage(8, "9. APK Verification", 96);
        long t5 = System.currentTimeMillis();
        try {
            InProcessSigner.signAndVerify(alignedApk, signedApk);
        } catch (Throwable t) {
            Throwable root = unwrap(t);
            throw new IllegalStateException("APK signing error: " + describeThrowable(root), root);
        }
        cb.onLog("✓ Signed & verified via Google apksig v1/v2/v3 (" + (System.currentTimeMillis() - t5) + " ms)", false, false);
        return signedApk;
    }

    private static ClassLoader getEcjLoader(File ecjDex, File optDir) {
        String stamp = ecjDex.length() + ":" + ecjDex.lastModified();
        if (cachedEcjLoader == null || !stamp.equals(cachedEcjStamp)) {
            cachedEcjLoader = new DexClassLoader(
                    ecjDex.getAbsolutePath(), optDir.getAbsolutePath(), null, ClassLoader.getSystemClassLoader());
            cachedEcjStamp = stamp;
        }
        return cachedEcjLoader;
    }

    private static ClassLoader getD8Loader(File d8Dex, File optDir) {
        String stamp = d8Dex.length() + ":" + d8Dex.lastModified();
        if (cachedD8Loader == null || !stamp.equals(cachedD8Stamp)) {
            cachedD8Loader = new DexClassLoader(
                    d8Dex.getAbsolutePath(), optDir.getAbsolutePath(), null, ClassLoader.getSystemClassLoader());
            cachedD8Stamp = stamp;
        }
        return cachedD8Loader;
    }

    private static ClassLoader getKotlinLoader(File kotlinDex, File optDir) {
        String stamp = kotlinDex.length() + ":" + kotlinDex.lastModified();
        if (cachedKotlinLoader == null || !stamp.equals(cachedKotlinStamp)) {
            cachedKotlinLoader = new DexClassLoader(
                    kotlinDex.getAbsolutePath(), optDir.getAbsolutePath(), null, ClassLoader.getSystemClassLoader());
            cachedKotlinStamp = stamp;
        }
        return cachedKotlinLoader;
    }

    /**
     * Programmatic D8 execution — NEVER calls D8.main() (which triggers System.exit!).
     * Uses Collection.class (verified against bundled d8.jar 34.0.0 / R8 8.2.2 via javap +
     * dexdump) with automatic fallback to Path[].class and Iterable.class, and every lookup
     * goes through findMethod(), which walks the superclass chain (addLibraryFiles lives on
     * BaseCommand$Builder) so inherited public methods resolve reliably on-device.
     * Dependency jars go in as PROGRAM files so their classes are merged into classes.dex.
     * (D8 strips classpath-only inputs.)
     */
    public static void runD8WithClassLoader(ClassLoader cl, List<File> classFiles, List<File> programJars,
                                            List<File> classpathJars, List<File> libFiles,
                                            File dexDir, boolean releaseMode) throws Throwable {
        Class<?> d8CommandCls = cl.loadClass("com.android.tools.r8.D8Command");
        Class<?> builderCls = cl.loadClass("com.android.tools.r8.D8Command$Builder");
        Class<?> d8Cls = cl.loadClass("com.android.tools.r8.D8");
        Class<?> outputModeCls = cl.loadClass("com.android.tools.r8.OutputMode");
        Class<?> compModeCls = cl.loadClass("com.android.tools.r8.CompilationMode");
        Class<?> compilationFailedCls = cl.loadClass("com.android.tools.r8.CompilationFailedException");

        Object builder = findMethod(d8CommandCls, "builder").invoke(null);
        builder = invokeBuilder(builder, findMethod(builderCls, "setMinApiLevel", int.class), 24);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object compMode = Enum.valueOf((Class<Enum>) compModeCls, releaseMode ? "RELEASE" : "DEBUG");
        builder = builderCls.getMethod("setMode", compModeCls).invoke(builder, compMode);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object dexIndexed = Enum.valueOf((Class<Enum>) outputModeCls, "DexIndexed");
        builder = invokeBuilder(builder, findMethod(builderCls, "setOutput", Path.class, outputModeCls),
                dexDir.toPath(), dexIndexed);

        builder = invokeAddPaths(builderCls, builder, "addLibraryFiles", toPaths(libFiles));

        if (classpathJars != null && !classpathJars.isEmpty()) {
            builder = invokeAddPaths(builderCls, builder, "addClasspathFiles", toPaths(classpathJars));
        }

        List<Path> programPaths = new ArrayList<>(toPaths(classFiles));
        if (programJars != null) programPaths.addAll(toPaths(programJars));
        builder = invokeAddPaths(builderCls, builder, "addProgramFiles", programPaths);

        Object command = invokeBuilder(builder, findMethod(builderCls, "build"));
        Method run = findMethod(d8Cls, "run", d8CommandCls);
        try {
            run.invoke(null, command);
        } catch (InvocationTargetException ite) {
            Throwable cause = unwrap(ite);
            if (compilationFailedCls.isInstance(cause)) {
                throw new IllegalStateException("D8 dexing failed: " + cause.getMessage(), cause);
            }
            throw cause;
        }
    }

    /**
     * Programmatic R8 shrink/optimize/dex execution (verified against bundled d8.jar 34.0.0).
     * Never calls System.exit(). Uses safe keep behavior so generated Activities remain intact.
     */
    public static void runR8WithClassLoader(ClassLoader cl, List<File> classFiles, List<File> programJars,
                                            List<File> classpathJars, List<File> libFiles,
                                            File dexDir) throws Throwable {
        Class<?> r8CommandCls = cl.loadClass("com.android.tools.r8.R8Command");
        Class<?> builderCls = cl.loadClass("com.android.tools.r8.R8Command$Builder");
        Class<?> r8Cls = cl.loadClass("com.android.tools.r8.R8");
        Class<?> outputModeCls = cl.loadClass("com.android.tools.r8.OutputMode");
        Class<?> compModeCls = cl.loadClass("com.android.tools.r8.CompilationMode");
        Class<?> originCls = cl.loadClass("com.android.tools.r8.origin.Origin");
        Class<?> compilationFailedCls = cl.loadClass("com.android.tools.r8.CompilationFailedException");

        Object builder = r8CommandCls.getMethod("builder").invoke(null);
        builder = builderCls.getMethod("setMinApiLevel", int.class).invoke(builder, 24);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object releaseMode = Enum.valueOf((Class<Enum>) compModeCls, "RELEASE");
        builder = builderCls.getMethod("setMode", compModeCls).invoke(builder, releaseMode);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object dexIndexed = Enum.valueOf((Class<Enum>) outputModeCls, "DexIndexed");
        builder = builderCls.getMethod("setOutput", Path.class, outputModeCls).invoke(builder, dexDir.toPath(), dexIndexed);

        builder = invokeAddPaths(builderCls, builder, "addLibraryFiles", toPaths(libFiles));
        if (classpathJars != null && !classpathJars.isEmpty()) {
            builder = invokeAddPaths(builderCls, builder, "addClasspathFiles", toPaths(classpathJars));
        }

        List<Path> programPaths = new ArrayList<>(toPaths(classFiles));
        if (programJars != null) programPaths.addAll(toPaths(programJars));
        builder = invokeAddPaths(builderCls, builder, "addProgramFiles", programPaths);

        // Keep Android Activity classes & XML inflation entry points safe during R8 shrink
        Object unknownOrigin = originCls.getMethod("unknown").invoke(null);
        List<String> keepRules = Arrays.asList(
                "-dontobfuscate",
                "-dontwarn **",
                "-keep public class * extends android.app.Activity { public *; }",
                "-keep public class * extends android.app.Application { public *; }",
                "-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }"
        );
        try {
            builder = builderCls.getMethod("addProguardConfiguration", List.class, originCls)
                    .invoke(builder, keepRules, unknownOrigin);
        } catch (NoSuchMethodException ignored) {}

        Object command = builderCls.getMethod("build").invoke(builder);
        Method run = r8Cls.getMethod("run", r8CommandCls);
        try {
            run.invoke(null, command);
        } catch (InvocationTargetException ite) {
            Throwable cause = unwrap(ite);
            if (compilationFailedCls.isInstance(cause)) {
                throw new IllegalStateException("R8 build failed: " + cause.getMessage(), cause);
            }
            throw cause;
        }
    }

    private static void runD8(File d8Dex, File optDir, List<File> classFiles, List<File> programJars,
                              List<File> classpathJars, List<File> libFiles, File dexDir, Callback cb) throws Throwable {
        ClassLoader cl = getD8Loader(d8Dex, optDir);
        runD8WithClassLoader(cl, classFiles, programJars, classpathJars, libFiles, dexDir, false);
        cb.onLog("✓ D8 dexing succeeded (Collection API, no System.exit)", false, false);
    }

    private static void runR8(File d8Dex, File optDir, List<File> classFiles, List<File> programJars,
                              List<File> classpathJars, List<File> libFiles, File dexDir, Callback cb) throws Throwable {
        ClassLoader cl = getD8Loader(d8Dex, optDir);
        runR8WithClassLoader(cl, classFiles, programJars, classpathJars, libFiles, dexDir);
        cb.onLog("✓ R8 shrinking & dexing succeeded (Collection API, no System.exit)", false, false);
    }

    /**
     * Multi-version-safe reflection invoker for BaseCommand$Builder.add{Library,Program,Classpath}Files.
     * Tries Collection.class (standard D8/R8 8.x/34.0.0), then Path[].class, then Iterable.class.
     */
    private static Object invokeAddPaths(Class<?> builderCls, Object builder, String methodName, List<Path> paths) throws Throwable {
        if (paths == null || paths.isEmpty()) return builder;
        try {
            Method m = builderCls.getMethod(methodName, Collection.class);
            return m.invoke(builder, paths);
        } catch (NoSuchMethodException ignored) {}
        try {
            Method m = builderCls.getMethod(methodName, Path[].class);
            return m.invoke(builder, (Object) paths.toArray(new Path[0]));
        } catch (NoSuchMethodException ignored) {}
        Method m = builderCls.getMethod(methodName, Iterable.class);
        return m.invoke(builder, paths);
    }

    private static List<Path> toPaths(List<File> files) {
        List<Path> out = new ArrayList<>();
        if (files == null) return out;
        for (File f : files) {
            if (f != null && f.exists()) out.add(f.toPath());
        }
        return out;
    }

    private static String readCombinedSourceText(File javaSrcDir, List<File> ktFiles) {
        StringBuilder sb = new StringBuilder();
        List<File> srcs = new ArrayList<>();
        collectFiles(javaSrcDir, ".java", srcs);
        if (ktFiles != null) srcs.addAll(ktFiles);
        byte[] buf = new byte[8192];
        for (File f : srcs) {
            if (f.length() > 512 * 1024) continue;
            try (FileInputStream in = new FileInputStream(f);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                sb.append(out.toString(StandardCharsets.UTF_8.name())).append('\n');
            } catch (Exception ignored) {}
        }
        return sb.toString();
    }

    private static boolean isDependencyReferenced(String jarOrAarName, String src) {
        if (src == null || src.isEmpty()) return false;
        String low = jarOrAarName.toLowerCase();
        if (low.contains("okhttp")) return src.contains("okhttp3.");
        if (low.contains("okio")) return src.contains("okio.") || src.contains("okhttp3.");
        if (low.contains("gson")) return src.contains("com.google.gson.");
        if (low.contains("firebase-auth")) return src.contains("com.google.firebase.auth");
        if (low.contains("firebase-database")) return src.contains("com.google.firebase.database");
        if (low.contains("material")) return src.contains("com.google.android.material.");
        if (low.contains("kotlin-stdlib")) return src.contains("kotlin.");
        return false;
    }

    /**
     * Finds a method by walking the full superclass chain (and interfaces).
     * CRITICAL on-device fix: Class.getMethod() on D8Command$Builder failed to
     * resolve addLibraryFiles(Collection) inherited from BaseCommand$Builder
     * when the class was loaded from the re-dexed d8-dex.jar. Walking the
     * hierarchy with getDeclaredMethod makes the lookup deterministic.
     */
    private static Method findMethod(Class<?> cls, String name, Class<?>... paramTypes) throws NoSuchMethodException {
        // 1) Fast path: normal public lookup (works on desktop JVM / well-formed jars)
        try {
            Method m = cls.getMethod(name, paramTypes);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException ignored) {
            // fall through to hierarchy walk
        }
        // 2) Walk superclass chain with getDeclaredMethod
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, paramTypes);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                // keep walking
            }
        }
        // 3) Interfaces (in case a future R8 moves Builder methods to an interface)
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Class<?> iface : c.getInterfaces()) {
                try {
                    Method m = iface.getMethod(name, paramTypes);
                    m.setAccessible(true);
                    return m;
                } catch (NoSuchMethodException ignored) {
                    // keep searching
                }
            }
        }
        throw new NoSuchMethodException(cls.getName() + "." + name + Arrays.toString(paramTypes)
                + " (searched full hierarchy)");
    }

    /** Invokes a builder method; some R8 versions return the builder, some void — both handled. */
    private static Object invokeBuilder(Object builder, Method m, Object... args) throws Throwable {
        try {
            Object r = m.invoke(builder, args);
            return r != null ? r : builder;
        } catch (InvocationTargetException ite) {
            throw ite.getCause() != null ? ite.getCause() : ite;
        }
    }

    /**
     * Calls addLibraryFiles/addProgramFiles/addClasspathFiles with a Collection<Path>.
     * Falls back to the varargs (Path...) overload when the Collection overload is absent.
     */
    private static Object invokeFiles(Object builder, Class<?> builderCls, String name, List<Path> files) throws Throwable {
        try {
            return invokeBuilder(builder, findMethod(builderCls, name, java.util.Collection.class), files);
        } catch (NoSuchMethodException e) {
            Method varargs = findMethod(builderCls, name, Path[].class);
            return invokeBuilder(builder, varargs, new Object[]{files.toArray(new Path[0])});
        }
    }

    /** Compiles .kt sources with the bundled Kotlin compiler dex (K2JVMCompiler.mainCLI via reflection, guarded). */
    private static void compileKotlin(List<File> ktFiles, List<File> cpJars,
                                      File androidJar, File clsDir, File kotlinDex, File optDir, Callback cb) throws Throwable {
        cb.onLog("Compiling " + ktFiles.size() + " Kotlin files with bundled kotlinc...", false, false);
        ClassLoader kotlinLoader = getKotlinLoader(kotlinDex, optDir);
        StringBuilder cp = new StringBuilder(androidJar.getAbsolutePath());
        for (File j : cpJars) cp.append(File.pathSeparator).append(j.getAbsolutePath());

        List<String> args = new ArrayList<>();
        args.add("-classpath");
        args.add(cp.toString());
        args.add("-d");
        args.add(clsDir.getAbsolutePath());
        args.add("-jvm-target");
        args.add("1.8");
        for (File f : ktFiles) args.add(f.getAbsolutePath());

        Class<?> compilerCls = kotlinLoader.loadClass("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler");
        Method mainCli = compilerCls.getMethod("mainCLI", String[].class, String.class, java.io.PrintStream.class);
        Object exitCode = mainCli.invoke(null, args.toArray(new String[0]), "kotlinc-zx", System.err);
        String codeStr = exitCode != null ? exitCode.toString() : "null";
        if (!"OK".equalsIgnoreCase(codeStr) && !"0".equals(codeStr)) {
            throw new IllegalStateException("Kotlin compilation failed (exit " + codeStr + "). See logcat for kotlinc output.");
        }
        cb.onLog("✓ Kotlin compilation succeeded!", false, false);
    }

    /** Unwraps InvocationTargetException chains to expose the REAL root cause. */
    public static Throwable unwrap(Throwable t) {
        Throwable cur = t;
        int depth = 0;
        while (cur instanceof InvocationTargetException && cur.getCause() != null && depth++ < 8) {
            cur = cur.getCause();
        }
        return cur != null ? cur : t;
    }

    public static String describeThrowable(Throwable t) {
        Throwable root = unwrap(t);
        String msg = root.getClass().getSimpleName() + (root.getMessage() != null ? ": " + root.getMessage() : "");
        Throwable cause = root.getCause();
        if (cause != null && cause != root) {
            msg += " | Caused by " + cause.getClass().getSimpleName()
                    + (cause.getMessage() != null ? ": " + cause.getMessage() : "");
        }
        return msg;
    }

    public static String stackTrace(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String full = sw.toString();
        return full.length() > 1600 ? full.substring(0, 1600) + "\n..." : full;
    }

    private static void collectBundledDeps(Context ctx, File depsDir, List<File> out) {
        if (depsDir == null || !depsDir.exists()) return;
        File[] files = depsDir.listFiles();
        if (files == null) return;
        File aarOutDir = new File(ctx.getCodeCacheDir(), "zx_aar_classes");
        if (!aarOutDir.exists()) aarOutDir.mkdirs();
        for (File f : files) {
            String name = f.getName().toLowerCase();
            if (name.endsWith(".jar")) {
                ensureReadOnly(f);
                out.add(f);
            } else if (name.endsWith(".aar")) {
                extractAarCached(f, aarOutDir, true, out);
            }
        }
    }

    private static void collectProjectLibs(Context ctx, File libsDir, List<File> out) {
        if (libsDir == null || !libsDir.exists()) return;
        File[] files = libsDir.listFiles();
        if (files == null) return;
        File aarOutDir = new File(ctx.getCodeCacheDir(), "zx_project_aar_classes");
        if (!aarOutDir.exists()) aarOutDir.mkdirs();
        for (File f : files) {
            String name = f.getName().toLowerCase();
            if (name.endsWith(".jar")) {
                out.add(f);
            } else if (name.endsWith(".aar")) {
                extractAarCached(f, aarOutDir, false, out);
            }
        }
    }

    private static void extractAarCached(File aar, File aarOutDir, boolean markReadOnly, List<File> out) {
        try {
            File aarDir = new File(aarOutDir, aar.getName().replaceAll("[^A-Za-z0-9_.-]", "_"));
            File stampFile = new File(aarDir, ".zx_stamp");
            String expected = aar.length() + ":" + aar.lastModified();
            boolean validCache = stampFile.exists() && expected.equals(readSmall(stampFile));
            if (!validCache) {
                deleteRecursive(aarDir);
                aarDir.mkdirs();
                extractAar(aar, aarDir);
                try (FileOutputStream fos = new FileOutputStream(stampFile)) {
                    fos.write(expected.getBytes(StandardCharsets.UTF_8));
                }
            }
            File classesJar = new File(aarDir, "classes.jar");
            if (classesJar.exists()) {
                if (markReadOnly) ensureReadOnly(classesJar);
                out.add(classesJar);
            }
            File libsSub = new File(aarDir, "libs");
            File[] inner = libsSub.listFiles((d, n) -> n.toLowerCase().endsWith(".jar"));
            if (inner != null) {
                for (File j : inner) {
                    if (markReadOnly) ensureReadOnly(j);
                    out.add(j);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static String readSmall(File f) {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[128];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toString(StandardCharsets.UTF_8.name()).trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static void extractAar(File aar, File outDir) throws Exception {
        String baseCanonical = outDir.getCanonicalPath() + File.separator;
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(aar))) {
            ZipEntry entry;
            byte[] buf = new byte[65536];
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.equals("classes.jar") || (name.startsWith("libs/") && name.toLowerCase().endsWith(".jar"))) {
                    File out = new File(outDir, name);
                    if (!out.getCanonicalPath().startsWith(baseCanonical)) continue;
                    if (out.getParentFile() != null && !out.getParentFile().exists()) out.getParentFile().mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        int n;
                        while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                }
            }
        }
    }

    /** Enforces immutable read-only permissions (POSIX 0444) required by Android 14+ Safer DCL. */
    public static File ensureReadOnly(File f) {
        if (f != null && f.exists()) {
            try {
                f.setWritable(false, false);
                f.setReadable(true, false);
                f.setReadOnly();
                android.system.Os.chmod(f.getAbsolutePath(), 0444);
            } catch (Throwable ignored) {}
        }
        return f;
    }

    private static void runNative(Callback cb, String... cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        StringBuilder out = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                out.append(line).append('\n');
                cb.onLog("  " + line, false, false);
            }
        }
        int code = p.waitFor();
        if (code != 0) {
            throw new IllegalStateException(new File(cmd[0]).getName() + " exited with code " + code + ":\n" + out);
        }
    }

    public static List<File> collectDexFiles(File dexDir) {
        List<File> out = new ArrayList<>();
        File[] list = dexDir != null ? dexDir.listFiles() : null;
        if (list == null) return out;
        for (File f : list) {
            if (f.isFile() && f.getName().matches("^classes\\d*\\.dex$")) {
                out.add(f);
            }
        }
        Collections.sort(out, Comparator.comparing(File::getName));
        return out;
    }

    /** Multi-DEX safe APK packager (packs classes.dex, classes2.dex, ... + preserves STORED resources.arsc CRC32). */
    public static void addAllDexToApk(File baseApk, List<File> dexFiles, File outApk) throws Exception {
        Set<String> dexNames = new LinkedHashSet<>();
        for (File df : dexFiles) dexNames.add(df.getName());

        byte[] buf = new byte[16384];
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(baseApk));
             ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outApk))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (dexNames.contains(entry.getName()) || entry.getName().matches("^classes\\d*\\.dex$")) continue;
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                int n;
                while ((n = zis.read(buf)) > 0) raw.write(buf, 0, n);
                byte[] data = raw.toByteArray();

                ZipEntry copy = new ZipEntry(entry.getName());
                if (entry.getMethod() == ZipEntry.STORED || "resources.arsc".equals(entry.getName())) {
                    CRC32 crc = new CRC32();
                    crc.update(data);
                    copy.setMethod(ZipEntry.STORED);
                    copy.setSize(data.length);
                    copy.setCompressedSize(data.length);
                    copy.setCrc(crc.getValue());
                }
                zos.putNextEntry(copy);
                zos.write(data);
                zos.closeEntry();
            }
            for (File df : dexFiles) {
                zos.putNextEntry(new ZipEntry(df.getName()));
                try (FileInputStream fis = new FileInputStream(df)) {
                    int n;
                    while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
                }
                zos.closeEntry();
            }
        }
    }

    private static void collectFiles(File root, String ext, List<File> out) {
        if (root == null || !root.exists()) return;
        File[] list = root.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) collectFiles(f, ext, out);
            else if (f.getName().endsWith(ext)) out.add(f);
        }
    }

    private static boolean usesGoogleMobileAdsSdk(File sourceRoot) {
        List<File> sources = new ArrayList<>();
        collectFiles(sourceRoot, ".java", sources);
        collectFiles(sourceRoot, ".kt", sources);
        for (File source : sources) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(source), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().startsWith("import ") && line.contains("com.google.android.gms.ads")) return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] c = f.listFiles();
            if (c != null) for (File x : c) deleteRecursive(x);
        }
        f.delete();
    }
}
