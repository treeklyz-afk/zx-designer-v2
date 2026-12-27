package com.zxdesigner.builder;

import android.content.Context;
import android.os.Build;

import com.google.gson.Gson;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Manages the bundled APK build toolchain stored in:
 * - jniLibs/arm64-v8a/libaapt2.so & libzipalign.so (executable on Android 10+ arm64 phones!)
 * - jniLibs/x86_64/libaapt2.so & libzipalign.so (executable on x86_64 emulators!)
 * - assets/toolchain/ (JVM jars + arm64-v8a & x86_64 binaries + CI workflow + manifest)
 *
 * extractAll() extracts EVERY manifest tool plus ci/template/licenses files so that
 * ProjectCodeGenerator can always copy zx_build.sh and the CI workflow into exported
 * projects, and verifies SHA-256 integrity of every extracted binary.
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

    /** Extra asset files that must also be extracted (not in the binary manifest). */
    private static final String[] EXTRA_ASSETS = {
            "toolchain/ci/build-apk.yml",
            "toolchain/template/zx_build.sh",
            "toolchain/licenses/ANDROID_BUILD_TOOLS_NOTICE.txt",
    };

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

    /** First ABI (in device preference order) for which we ship native aapt2/zipalign. */
    public String getPrimaryAbi() {
        if (Build.SUPPORTED_ABIS == null) return null;
        for (String abi : Build.SUPPORTED_ABIS) {
            if ("arm64-v8a".equalsIgnoreCase(abi) || "x86_64".equalsIgnoreCase(abi)) return abi;
        }
        return null;
    }

    public File getNativeAapt2() {
        String abi = getPrimaryAbi();
        if (abi != null) {
            File libFile = new File(context.getApplicationInfo().nativeLibraryDir, "libaapt2.so");
            if (libFile.exists() && libFile.canExecute()) return libFile;
            File extracted = new File(getExtractedToolchainDir(), "bin/" + abi + "/aapt2");
            if (extracted.exists() && extracted.canExecute()) return extracted;
        }
        return null;
    }

    public File getNativeZipalign() {
        String abi = getPrimaryAbi();
        if (abi != null) {
            File libFile = new File(context.getApplicationInfo().nativeLibraryDir, "libzipalign.so");
            if (libFile.exists() && libFile.canExecute()) return libFile;
            File extracted = new File(getExtractedToolchainDir(), "bin/" + abi + "/zipalign");
            if (extracted.exists() && extracted.canExecute()) return extracted;
        }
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

    public boolean supportsX86_64() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null) return false;
        for (String abi : abis) {
            if ("x86_64".equalsIgnoreCase(abi)) return true;
        }
        return false;
    }

    public boolean isNativeBinaryCompatible() {
        return getNativeAapt2() != null && getNativeZipalign() != null;
    }

    public String nativeAbiStatusSummary() {
        File aapt = getNativeAapt2();
        File zip = getNativeZipalign();
        String abi = getPrimaryAbi();
        if (aapt != null && zip != null) {
            return "Ready (" + (abi != null ? abi : "native") + "): " + aapt.getName() + " & " + zip.getName();
        }
        if (abi != null) {
            return abi + " bundled in assets/toolchain/bin/" + abi + "/ & jniLibs/" + abi + "/ — run Extract Toolchain in Settings";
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

    private static String sha256Hex(File f) {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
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
            boolean needExtract = force || !out.exists() || out.length() != t.sizeBytes;
            if (!needExtract && t.sha256 != null && !t.sha256.isEmpty()) {
                String actual = sha256Hex(out);
                if (actual == null || !actual.equalsIgnoreCase(t.sha256)) needExtract = true;
            }
            if (needExtract) {
                if (out.exists()) {
                    try { android.system.Os.chmod(out.getAbsolutePath(), 0644); } catch (Throwable ignored) {}
                    out.setWritable(true, true);
                    out.setReadable(true, true);
                    out.setExecutable(true, false);
                }
                try (InputStream in = context.getAssets().open(t.path);
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
                if (t.sha256 != null && !t.sha256.isEmpty()) {
                    String actual = sha256Hex(out);
                    if (actual != null && !actual.equalsIgnoreCase(t.sha256)) {
                        throw new IllegalStateException("SHA-256 mismatch for " + t.path + " — toolchain file corrupted, please re-download the app");
                    }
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
        // Extra non-binary assets: CI workflow template + portable build script + license
        for (String asset : EXTRA_ASSETS) {
            String rel = asset.startsWith("toolchain/") ? asset.substring("toolchain/".length()) : asset;
            File out = new File(root, rel);
            if (out.getParentFile() != null && !out.getParentFile().exists()) out.getParentFile().mkdirs();
            try (InputStream in = context.getAssets().open(asset);
                 FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            } catch (Exception e) {
                // non-fatal: exported projects just won't get the file
            }
            if (rel.endsWith(".sh")) out.setExecutable(true, false);
            extracted.add(out.getAbsolutePath());
        }
        return extracted;
    }

    public interface ExtractCallback {
        void onToolExtracted(String name, String version);
    }
}
