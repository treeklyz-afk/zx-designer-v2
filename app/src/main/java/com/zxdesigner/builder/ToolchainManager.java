package com.zxdesigner.builder;

import android.content.Context;
import android.os.Build;

import com.google.gson.Gson;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Manages the bundled APK build toolchain stored in:
 * - jniLibs/arm64-v8a/libaapt2.so & libzipalign.so (executable on Android 10+ arm64 phones!)
 * - assets/toolchain/ (JVM jars + arm64-v8a & x86_64 binaries + CI workflow + manifest)
 */
public class ToolchainManager {
    public static class ToolEntry {
        public String path;
        public String name;
        public String version;
        public String abi;
        public String role;
        public long sizeBytes;
        public String sha256;
    }

    public static class ToolchainManifest {
        public String bundleVersion;
        public int compileSdk;
        public int minSdk;
        public int targetSdk;
        public String notes;
        public List<ToolEntry> tools = new ArrayList<>();
    }

    private final Context context;
    private ToolchainManifest cached;

    public ToolchainManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public ToolchainManifest loadManifest() {
        if (cached != null) return cached;
        try (InputStream in = context.getAssets().open("toolchain/toolchain.json");
             InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            cached = new Gson().fromJson(r, ToolchainManifest.class);
        } catch (Exception e) {
            cached = new ToolchainManifest();
        }
        return cached;
    }

    public File getExtractedToolchainDir() {
        File dir = new File(context.getFilesDir(), "toolchain");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getNativeAapt2() {
        File libFile = new File(context.getApplicationInfo().nativeLibraryDir, "libaapt2.so");
        if (libFile.exists() && libFile.canExecute()) return libFile;
        File x86 = new File(getExtractedToolchainDir(), "bin/x86_64/aapt2");
        if (x86.exists() && x86.canExecute()) return x86;
        return null;
    }

    public File getNativeZipalign() {
        File libFile = new File(context.getApplicationInfo().nativeLibraryDir, "libzipalign.so");
        if (libFile.exists() && libFile.canExecute()) return libFile;
        File x86 = new File(getExtractedToolchainDir(), "bin/x86_64/zipalign");
        if (x86.exists() && x86.canExecute()) return x86;
        return null;
    }

    public boolean supportsArm64() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null) return false;
        for (String abi : abis) {
            if ("arm64-v8a".equalsIgnoreCase(abi)) return true;
        }
        return false;
    }

    public boolean isNativeBinaryCompatible() {
        if (getNativeAapt2() != null && getNativeZipalign() != null) return true;
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null) return false;
        for (String abi : abis) {
            if ("arm64-v8a".equalsIgnoreCase(abi) || "x86_64".equalsIgnoreCase(abi)) return true;
        }
        return false;
    }

    public String nativeAbiStatusSummary() {
        File aapt = getNativeAapt2();
        File zip = getNativeZipalign();
        if (aapt != null && zip != null) {
            return "Ready (" + (supportsArm64() ? "arm64-v8a" : "x86_64") + "): " + aapt.getName() + " & " + zip.getName();
        }
        if (supportsArm64()) {
            return "arm64-v8a bundled in assets/toolchain/bin/arm64-v8a/ & jniLibs/arm64-v8a/";
        }
        return "Device: " + getDeviceAbis() + " — use GitHub Actions cloud build for final link";
    }

    public String getDeviceAbis() {
        return Build.SUPPORTED_ABIS != null ? Arrays.toString(Build.SUPPORTED_ABIS) : "unknown";
    }

    public boolean assetExists(String assetPath) {
        try (InputStream in = context.getAssets().open(assetPath)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    public int countPresentTools() {
        ToolchainManifest m = loadManifest();
        int count = 0;
        for (ToolEntry t : m.tools) {
            if (assetExists(t.path)) count++;
        }
        return count;
    }

    public List<String> extractAll(ExtractCallback cb) throws Exception {
        return extractAll(cb, false);
    }

    public List<String> extractAll(ExtractCallback cb, boolean force) throws Exception {
        ToolchainManifest m = loadManifest();
        File root = getExtractedToolchainDir();
        List<String> extracted = new ArrayList<>();
        for (ToolEntry t : m.tools) {
            String rel = t.path.startsWith("toolchain/") ? t.path.substring("toolchain/".length()) : t.path;
            File out = new File(root, rel);
            if (out.getParentFile() != null && !out.getParentFile().exists()) {
                out.getParentFile().mkdirs();
            }
            if (force || !out.exists() || out.length() != t.sizeBytes) {
                if (out.exists()) {
                    try { android.system.Os.chmod(out.getAbsolutePath(), 0644); } catch (Throwable ignored) {}
                    out.setWritable(true, true);
                }
                try (InputStream in = context.getAssets().open(t.path);
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
            }
            if (rel.startsWith("bin/")) {
                out.setExecutable(true, false);
            } else if (rel.startsWith("dex/") || rel.startsWith("lib/") || rel.startsWith("deps/")) {
                // CRITICAL for Android 14+ (API 34+): DexClassLoader throws
                // SecurityException if dex/jar file is writable!
                out.setReadOnly();
                try { android.system.Os.chmod(out.getAbsolutePath(), 0444); } catch (Throwable ignored) {}
            }
            extracted.add(out.getAbsolutePath());
            if (cb != null) cb.onToolExtracted(t.name, t.version);
        }
        return extracted;
    }

    public interface ExtractCallback {
        void onToolExtracted(String name, String version);
    }
}
