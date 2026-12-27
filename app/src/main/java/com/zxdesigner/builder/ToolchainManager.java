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
 * Manages the bundled APK build toolchain stored inside assets/toolchain/.
 * Inspects manifest metadata, versions, SHA-256 entries, and ABI compatibility.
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

    public boolean isNativeBinaryCompatible() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null) return false;
        for (String abi : abis) {
            if ("x86_64".equalsIgnoreCase(abi)) return true;
        }
        return false;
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
        ToolchainManifest m = loadManifest();
        File root = getExtractedToolchainDir();
        List<String> extracted = new ArrayList<>();
        for (ToolEntry t : m.tools) {
            String rel = t.path.startsWith("toolchain/") ? t.path.substring("toolchain/".length()) : t.path;
            File out = new File(root, rel);
            if (out.getParentFile() != null && !out.getParentFile().exists()) {
                out.getParentFile().mkdirs();
            }
            if (!out.exists() || out.length() != t.sizeBytes) {
                try (InputStream in = context.getAssets().open(t.path);
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
                if (rel.startsWith("bin/")) {
                    out.setExecutable(true);
                }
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
