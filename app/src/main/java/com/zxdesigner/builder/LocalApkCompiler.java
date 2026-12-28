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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Hardened 100% shell-free on-device APK compiler for Android 7–16 (API 24–36).
 * Fixes:
 *  - Exit code 127 (no bash/java/zip/keytool required)
 *  - Android 14+ SecurityException: "Writable dex file is not allowed"
 *    by enforcing immutable read-only permissions on ecj-dex.jar & d8-dex.jar before DexClassLoader
 *  - ECJ InvocationTargetException: null — uses Android-safe ECJ 4.6.1 with ALL
 *    .rsc/.properties resources bundled inside ecj-dex.jar (zero java.compiler dependency),
 *    isolated system-parent ClassLoader, and full cause unwrapping (never hides root cause)
 *  - D8.main() calls System.exit() on failure — this kills the whole ZX Designer app!
 *    Fixed by using the programmatic D8Command + D8.run() API instead.
 *    Verified against the bundled d8.jar (API 34): Builder.setMinApiLevel(int),
 *    Builder.setOutput(Path, OutputMode.DexIndexed), addLibraryFiles/addProgramFiles/
 *    addClasspathFiles(Collection), D8.run(D8Command). Dependency jars are added as
 *    PROGRAM files so Material3/Firebase/OkHttp classes are actually merged into the
 *    generated APK's classes.dex (classpath-only files would be stripped by D8).
 *  - Bundled .aar dependencies (Material3/Firebase) were silently skipped on the
 *    ECJ classpath (only *.jar was collected). Fixed: AARs are extracted to
 *    classes.jar (+ libs/*.jar) and added to compile AND dex inputs.
 *  - Generated Kotlin (.kt) sources in Compose projects were ignored.
 *    Fixed: Kotlin sources are compiled with the bundled kotlinc dex jar when present.
 *  - Project-local libs/*.jar (downloaded via Library Manager) were ignored.
 *    Fixed: <project>/libs/*.jar and *.aar are now on the classpath.
 *  - Safe STORED CRC32 handling when repackaging resources.arsc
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
        return compile(ctx, projectRoot, tc, false, cb);
    }

    public static File compile(Context ctx, File projectRoot, ToolchainManager tc, boolean skipOptionalDepsClasspath, Callback cb) throws Throwable {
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
        File compiledResZip = new File(outDir, "compiled_res.zip");
        File unsignedApk = new File(outDir, "unsigned.apk");
        File unalignedApk = new File(outDir, "unaligned.apk");
        File alignedApk = new File(outDir, "aligned.apk");
        File signedApk = new File(outDir, "output-debug.apk");

        // 1. aapt2 compile
        cb.onStage(3, "4. Resource Compilation", 48);
        cb.onLog("Running native " + aapt2.getName() + " compile...", false, false);
        runNative(cb, aapt2.getAbsolutePath(), "compile", "--dir", resDir.getAbsolutePath(), "-o", compiledResZip.getAbsolutePath());

        // 2. aapt2 link -> unsigned.apk + R.java (explicit min/target SDK for Android 14+ install)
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

        // 3. Build classpath: bundled deps (jar + aar classes) + project lib(s)/*.jar|*.aar
        //    Sketchware-style: every generated project carries its own lib/ folder with
        //    copies of the deps it needs (see ProjectCodeGenerator.copyBundledDepsToLib).
        //    Both lib/ and libs/ are honoured. skipOptionalDepsClasspath=true (Auto-Fixer
        //    minimal retry) skips only the TOOLCHAIN deps/ folder — project lib/ deps are
        //    always included, so the retry still resolves Material/Firebase/etc. classes.
        cb.onLog("Preparing dependency classpath (bundled + project libs)...", false, false);
        List<File> cpJars = new ArrayList<>();
        if (!skipOptionalDepsClasspath) {
            collectBundledDeps(ctx, depsDir, cpJars);
        }
        collectProjectLibs(ctx, new File(projectRoot, "lib"), cpJars);
        collectProjectLibs(ctx, new File(projectRoot, "libs"), cpJars);
        cb.onLog("Classpath libraries: " + cpJars.size() + " (project lib/ + bundled deps, incl. Material3/Firebase AAR classes)", false, false);

        // 4. Kotlin compilation (only if the generated project contains .kt sources)
        List<File> ktFiles = new ArrayList<>();
        collectFiles(javaSrcDir, ".kt", ktFiles);
        collectFiles(genDir, ".kt", ktFiles);
        if (!ktFiles.isEmpty()) {
            if (!kotlinDex.exists()) {
                throw new IllegalStateException("Project contains " + ktFiles.size() + " Kotlin (.kt) files but the bundled Kotlin compiler (dex/kotlin-dex.jar) is missing. "
                        + "Auto-Fix will switch this build to the Native Java framework (same screens & widgets) and retry automatically. "
                        + "To keep Kotlin/Compose sources, build via GitHub Actions / Android Studio instead.");
            }
            compileKotlin(ctx, ktFiles, cpJars, androidJar, clsDir, kotlinDex, optDir, cb);
        }

        // 5. In-process ECJ Java compilation (Android-safe ECJ 4.6.1, read-only DEX for Android 14+)
        cb.onStage(5, "6. In-Process Java Compilation (ECJ)", 64);
        List<File> javaFiles = new ArrayList<>();
        collectFiles(javaSrcDir, ".java", javaFiles);
        collectFiles(genDir, ".java", javaFiles);
        cb.onLog("Compiling " + javaFiles.size() + " Java files in-process with ECJ 4.6.1 (read-only DEX)...", false, false);

        if (!ecjDex.exists()) {
            throw new IllegalStateException("ecj-dex.jar missing in toolchain assets. Tap Auto-Fix or re-extract toolchain in Settings.");
        }
        StringBuilder cp = new StringBuilder();
        for (File j : cpJars) {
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
        cb.onLog("✓ ECJ compilation succeeded!", false, false);

        // 6. In-process D8 DEX compilation via SAFE programmatic API (never D8.main — it calls System.exit!)
        cb.onStage(6, "7. DEX Packaging (D8 + Zip)", 78);
        List<File> classFiles = new ArrayList<>();
        collectFiles(clsDir, ".class", classFiles);
        if (classFiles.isEmpty()) {
            throw new IllegalStateException("ECJ produced 0 .class files — check Java source errors.");
        }
        cb.onLog("Dexing " + classFiles.size() + " .class files in-process with D8 (read-only DEX)...", false, false);

        if (!d8Dex.exists()) {
            throw new IllegalStateException("d8-dex.jar missing in toolchain assets. Tap Auto-Fix or re-extract toolchain in Settings.");
        }
        try {
            runD8(ctx, d8Dex, optDir, classFiles, cpJars, androidJar, dexDir, cb);
        } catch (Throwable t) {
            Throwable root = unwrap(t);
            throw new IllegalStateException("D8 engine error: " + describeThrowable(root), root);
        }

        File classesDex = new File(dexDir, "classes.dex");
        if (!classesDex.exists()) {
            throw new IllegalStateException("D8 did not produce classes.dex");
        }
        cb.onLog("✓ classes.dex generated (" + (classesDex.length() / 1024) + " KB)", false, false);

        // 7. Pure Java zip packaging (NO zip CLI, safe CRC32 for STORED resources.arsc!)
        cb.onLog("Packaging classes.dex into APK (pure Java ZipOutputStream)...", false, false);
        addDexToApk(unsignedApk, classesDex, unalignedApk);

        // 8. zipalign
        cb.onLog("Aligning APK with " + zipalign.getName() + "...", false, false);
        runNative(cb, zipalign.getAbsolutePath(), "-f", "-p", "4", unalignedApk.getAbsolutePath(), alignedApk.getAbsolutePath());

        // 9. Pure Java apksig signing & verification (NO keytool!)
        cb.onStage(7, "8. APK Signing (In-Process apksig)", 90);
        cb.onLog("Generating RSA-2048 debug certificate & signing v1/v2/v3...", false, false);
        cb.onStage(8, "9. APK Verification", 96);
        try {
            InProcessSigner.signAndVerify(alignedApk, signedApk);
        } catch (Throwable t) {
            Throwable root = unwrap(t);
            throw new IllegalStateException("APK signing error: " + describeThrowable(root), root);
        }
        cb.onLog("✓ Signed & verified via Google apksig (v1/v2/v3)!", false, false);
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
     * Dexes with D8 through its programmatic API.
     * IMPORTANT: D8.main() calls System.exit() on both success and failure,
     * which would kill the ZX Designer app process itself. D8Command + D8.run()
     * throws CompilationFailedException instead — safe to call in-process.
     * Verified against the bundled d8.jar (R8 8.2.2, API 34) via javap + dexdump:
     *   D8Command.builder() declares setMinApiLevel/setOutput (inherited from
     *   BaseCompilerCommand$Builder) and addLibraryFiles/addProgramFiles
     *   (inherited from BaseCommand$Builder). On-device, Class.getMethod() on
     *   D8Command$Builder does NOT reliably resolve those inherited public
     *   methods from a re-dexed jar (NoSuchMethodException seen in user logs),
     *   so every call goes through findMethod(), which walks the superclass
     *   chain explicitly and falls back to the varargs overloads.
     * Dependency jars go in as PROGRAM files so their classes are merged into
     * classes.dex (D8 strips classpath-only inputs).
     */
    private static void runD8(Context ctx, File d8Dex, File optDir, List<File> classFiles,
                              List<File> cpJars, File androidJar, File dexDir, Callback cb) throws Throwable {
        ClassLoader cl = getD8Loader(d8Dex, optDir);
        Class<?> d8CommandCls = cl.loadClass("com.android.tools.r8.D8Command");
        Class<?> builderCls = cl.loadClass("com.android.tools.r8.D8Command$Builder");
        Class<?> d8Cls = cl.loadClass("com.android.tools.r8.D8");
        Class<?> compilationFailedCls = cl.loadClass("com.android.tools.r8.CompilationFailedException");

        Object builder = findMethod(d8CommandCls, "builder").invoke(null);
        builder = invokeBuilder(builder, findMethod(builderCls, "setMinApiLevel", int.class), 24);

        Class<?> outputModeCls = cl.loadClass("com.android.tools.r8.OutputMode");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object dexIndexed = Enum.valueOf((Class<Enum>) outputModeCls, "DexIndexed");
        builder = invokeBuilder(builder, findMethod(builderCls, "setOutput", Path.class, outputModeCls),
                dexDir.toPath(), dexIndexed);

        // android.jar is the LIBRARY (referenced, not merged). addLibraryFiles lives
        // on BaseCommand$Builder in R8 8.2.2 — findMethod walks the hierarchy.
        builder = invokeFiles(builder, builderCls, "addLibraryFiles",
                Collections.singletonList(androidJar.toPath()));

        // Program files: the project's own .class files + dependency jars (merged into dex)
        List<Path> programPaths = new ArrayList<>();
        for (File cf : classFiles) programPaths.add(cf.toPath());
        for (File j : cpJars) programPaths.add(j.toPath());
        builder = invokeFiles(builder, builderCls, "addProgramFiles", programPaths);

        Object command = invokeBuilder(builder, findMethod(builderCls, "build"));
        Method run = findMethod(d8Cls, "run", d8CommandCls);
        try {
            run.invoke(null, command);
        } catch (InvocationTargetException ite) {
            Throwable cause = ite.getCause() != null ? ite.getCause() : ite;
            if (compilationFailedCls.isInstance(cause)) {
                throw new IllegalStateException("D8 dexing failed: " + cause.getMessage(), cause);
            }
            throw cause;
        }
        cb.onLog("✓ D8 dexing succeeded (programmatic API, no System.exit)", false, false);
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
    private static void compileKotlin(Context ctx, List<File> ktFiles, List<File> cpJars,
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
        // mainCLI returns ExitCode; invoking it directly avoids System.exit in main().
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

    /**
     * Collects bundled dependency jars for the ECJ/D8 classpath.
     * Plain .jar files are used directly; .aar files are extracted:
     * classes.jar + libs/*.jar (jni/*.so ignored — native libs can't be dexed).
     */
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
                try {
                    File aarDir = new File(aarOutDir, f.getName().replaceAll("[^A-Za-z0-9_.-]", "_"));
                    if (!aarDir.exists()) aarDir.mkdirs();
                    extractAar(f, aarDir);
                    File classesJar = new File(aarDir, "classes.jar");
                    if (classesJar.exists()) {
                        ensureReadOnly(classesJar);
                        out.add(classesJar);
                    }
                    File libsDir = new File(aarDir, "libs");
                    File[] inner = libsDir.listFiles((d, n) -> n.toLowerCase().endsWith(".jar"));
                    if (inner != null) {
                        for (File j : inner) {
                            ensureReadOnly(j);
                            out.add(j);
                        }
                    }
                } catch (Throwable ignored) {
                    // AAR without classes.jar (resource-only) — safe to skip
                }
            }
        }
    }

    /** Collects project-local libs/*.jar and libs/*.aar (downloaded via Library Manager). */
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
                try {
                    File aarDir = new File(aarOutDir, f.getName().replaceAll("[^A-Za-z0-9_.-]", "_"));
                    if (!aarDir.exists()) aarDir.mkdirs();
                    extractAar(f, aarDir);
                    File classesJar = new File(aarDir, "classes.jar");
                    if (classesJar.exists()) out.add(classesJar);
                    File libsSub = new File(aarDir, "libs");
                    File[] inner = libsSub.listFiles((d, n) -> n.toLowerCase().endsWith(".jar"));
                    if (inner != null) Collections.addAll(out, inner);
                } catch (Throwable ignored) {}
            }
        }
    }

    private static void extractAar(File aar, File outDir) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(aar))) {
            ZipEntry entry;
            byte[] buf = new byte[65536];
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.equals("classes.jar") || (name.startsWith("libs/") && name.toLowerCase().endsWith(".jar"))) {
                    File out = new File(outDir, name);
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

    private static void addDexToApk(File baseApk, File dexFile, File outApk) throws Exception {
        byte[] buf = new byte[16384];
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(baseApk));
             ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outApk))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("classes.dex".equals(entry.getName())) continue;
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
            zos.putNextEntry(new ZipEntry("classes.dex"));
            try (FileInputStream fis = new FileInputStream(dexFile)) {
                int n;
                while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
            }
            zos.closeEntry();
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

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] c = f.listFiles();
            if (c != null) for (File x : c) deleteRecursive(x);
        }
        f.delete();
    }
}
