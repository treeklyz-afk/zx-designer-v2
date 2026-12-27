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
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Hardened 100% shell-free on-device APK compiler for Android 7–15+ (API 24–35).
 * Fixes:
 *  - Exit code 127 (no bash/java/zip/keytool required)
 *  - Android 14+ SecurityException: "Writable dex file is not allowed"
 *    by enforcing immutable read-only permissions on ecj-dex.jar & d8-dex.jar before DexClassLoader
 *  - Safe STORED CRC32 handling when repackaging resources.arsc
 *  - Automatic classpath support for pre-bundled offline jars in toolchain/deps/
 */
public final class LocalApkCompiler {
    public interface Callback {
        void onStage(int stageIndex, String stageName, int percent);
        void onLog(String line, boolean isError, boolean isWarning);
    }

    private static ClassLoader cachedEcjLoader;
    private static ClassLoader cachedD8Loader;

    private LocalApkCompiler() {}

    public static File compile(Context ctx, File projectRoot, ToolchainManager tc, Callback cb) throws Throwable {
        File aapt2 = tc.getNativeAapt2();
        File zipalign = tc.getNativeZipalign();
        if (aapt2 == null || zipalign == null) {
            throw new IllegalStateException("Native aapt2/zipalign binaries not found for " + tc.getDeviceAbis());
        }

        File tcDir = tc.getExtractedToolchainDir();
        File androidJar = new File(tcDir, "lib/android.jar");
        File lambdaStubs = new File(tcDir, "lib/core-lambda-stubs.jar");
        File ecjDex = new File(tcDir, "dex/ecj-dex.jar");
        File d8Dex = new File(tcDir, "dex/d8-dex.jar");
        File depsDir = new File(tcDir, "deps");
        File optDir = new File(ctx.getCodeCacheDir(), "zx_dex_opt");
        if (!optDir.exists()) optDir.mkdirs();

        // Ensure Android 14+ DCL immutability BEFORE any DexClassLoader call
        ensureReadOnly(androidJar);
        ensureReadOnly(lambdaStubs);
        ecjDex = ensureReadOnly(ecjDex);
        d8Dex = ensureReadOnly(d8Dex);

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

        // 3. In-process ECJ Java compilation (read-only DEX for Android 14+)
        cb.onStage(5, "6. In-Process Java Compilation (ECJ)", 64);
        List<File> javaFiles = new ArrayList<>();
        collectFiles(javaSrcDir, ".java", javaFiles);
        collectFiles(genDir, ".java", javaFiles);
        cb.onLog("Compiling " + javaFiles.size() + " Java files in-process with ECJ (read-only DEX)...", false, false);

        if (!ecjDex.exists()) {
            throw new IllegalStateException("ecj-dex.jar missing in toolchain assets. Re-extract toolchain in Settings.");
        }
        StringBuilder cp = new StringBuilder();
        if (depsDir.exists()) {
            File[] jars = depsDir.listFiles((d, name) -> name.endsWith(".jar"));
            if (jars != null) {
                for (File j : jars) {
                    ensureReadOnly(j);
                    if (cp.length() > 0) cp.append(File.pathSeparator);
                    cp.append(j.getAbsolutePath());
                }
            }
        }

        List<String> ecjArgs = new ArrayList<>();
        ecjArgs.add("-1.8");
        ecjArgs.add("-nowarn");
        ecjArgs.add("-bootclasspath");
        ecjArgs.add(androidJar.getAbsolutePath() + File.pathSeparator + lambdaStubs.getAbsolutePath());
        if (cp.length() > 0) {
            ecjArgs.add("-classpath");
            ecjArgs.add(cp.toString());
        }
        ecjArgs.add("-d");
        ecjArgs.add(clsDir.getAbsolutePath());
        for (File jf : javaFiles) ecjArgs.add(jf.getAbsolutePath());

        if (cachedEcjLoader == null) {
            cachedEcjLoader = new DexClassLoader(
                    ecjDex.getAbsolutePath(), optDir.getAbsolutePath(), null, ctx.getClassLoader());
        }
        StringWriter ecjOut = new StringWriter();
        StringWriter ecjErr = new StringWriter();
        Class<?> ecjMain = cachedEcjLoader.loadClass("org.eclipse.jdt.internal.compiler.batch.Main");
        Class<?> progressCls = cachedEcjLoader.loadClass("org.eclipse.jdt.core.compiler.CompilationProgress");
        Method compileMethod = ecjMain.getMethod("compile", String[].class, PrintWriter.class, PrintWriter.class, progressCls);
        Object ok = compileMethod.invoke(null, ecjArgs.toArray(new String[0]),
                new PrintWriter(ecjOut, true), new PrintWriter(ecjErr, true), null);

        if (ecjOut.toString().trim().length() > 0) cb.onLog(ecjOut.toString().trim(), false, false);
        if (ecjErr.toString().trim().length() > 0) cb.onLog(ecjErr.toString().trim(), !Boolean.TRUE.equals(ok), Boolean.TRUE.equals(ok));
        if (!Boolean.TRUE.equals(ok)) {
            throw new IllegalStateException("ECJ compilation failed:\n" + ecjErr);
        }
        cb.onLog("✓ ECJ compilation succeeded!", false, false);

        // 4. In-process D8 DEX compilation (read-only DEX for Android 14+)
        cb.onStage(6, "7. DEX Packaging (D8 + Zip)", 78);
        List<File> classFiles = new ArrayList<>();
        collectFiles(clsDir, ".class", classFiles);
        cb.onLog("Dexing " + classFiles.size() + " .class files in-process with D8 (read-only DEX)...", false, false);

        if (!d8Dex.exists()) {
            throw new IllegalStateException("d8-dex.jar missing in toolchain assets. Re-extract toolchain in Settings.");
        }
        List<String> d8Args = new ArrayList<>();
        d8Args.add("--min-api");
        d8Args.add("24");
        d8Args.add("--lib");
        d8Args.add(androidJar.getAbsolutePath());
        d8Args.add("--output");
        d8Args.add(dexDir.getAbsolutePath());
        for (File cf : classFiles) d8Args.add(cf.getAbsolutePath());

        if (cachedD8Loader == null) {
            cachedD8Loader = new DexClassLoader(
                    d8Dex.getAbsolutePath(), optDir.getAbsolutePath(), null, ctx.getClassLoader());
        }
        Class<?> d8Class = cachedD8Loader.loadClass("com.android.tools.r8.D8");
        Method d8Main = d8Class.getMethod("main", String[].class);
        d8Main.invoke(null, (Object) d8Args.toArray(new String[0]));

        File classesDex = new File(dexDir, "classes.dex");
        if (!classesDex.exists()) {
            throw new IllegalStateException("D8 did not produce classes.dex");
        }
        cb.onLog("✓ classes.dex generated (" + (classesDex.length() / 1024) + " KB)", false, false);

        // 5. Pure Java zip packaging (NO zip CLI, safe CRC32 for STORED resources.arsc!)
        cb.onLog("Packaging classes.dex into APK (pure Java ZipOutputStream)...", false, false);
        addDexToApk(unsignedApk, classesDex, unalignedApk);

        // 6. zipalign
        cb.onLog("Aligning APK with " + zipalign.getName() + "...", false, false);
        runNative(cb, zipalign.getAbsolutePath(), "-f", "-p", "4", unalignedApk.getAbsolutePath(), alignedApk.getAbsolutePath());

        // 7. Pure Java apksig signing & verification (NO keytool!)
        cb.onStage(7, "8. APK Signing (In-Process apksig)", 90);
        cb.onLog("Generating RSA-2048 debug certificate & signing v1/v2/v3...", false, false);
        cb.onStage(8, "9. APK Verification", 96);
        InProcessSigner.signAndVerify(alignedApk, signedApk);
        cb.onLog("✓ Signed & verified via Google apksig (v1/v2/v3)!", false, false);
        return signedApk;
    }

    /** Enforces immutable read-only permissions (POSIX 0444) required by Android 14+ Safer DCL. */
    private static File ensureReadOnly(File f) {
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
