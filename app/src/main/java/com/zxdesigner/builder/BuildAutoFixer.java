package com.zxdesigner.builder;

import android.content.Context;

import com.zxdesigner.backend.BackendValidator;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Automatic pre-build and post-failure fixer for ZX Designer V2.
 * Safely repairs common project schema, permission, cache, and toolchain issues
 * before/after APK compilation, logging every action transparently.
 */
public final class BuildAutoFixer {
    private BuildAutoFixer() {}

    public static class FixReport {
        public final List<String> fixes = new ArrayList<>();
        public boolean changedProject = false;
        public boolean forceReextractToolchain = false;
        public boolean skipOptionalDepsClasspath = false;

        public void add(String msg) {
            fixes.add(msg);
        }

        public boolean hasFixes() {
            return !fixes.isEmpty();
        }
    }

    /** Runs safe automatic repairs on the project schema & local build environment before compiling. */
    public static FixReport autoFixProjectAndEnv(Context ctx, ZxProject project, ToolchainManager tc) {
        FixReport report = new FixReport();
        if (project == null) return report;

        // 1. Fix invalid or blank package name
        if (project.packageName == null || !project.packageName.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")) {
            String base = (project.appName == null ? "myapp" : project.appName)
                    .toLowerCase().replaceAll("[^a-z0-9]", "");
            if (base.isEmpty() || Character.isDigit(base.charAt(0))) base = "zx" + base;
            String old = String.valueOf(project.packageName);
            project.packageName = "com.zx." + base;
            report.changedProject = true;
            report.add("Fixed package name: '" + old + "' → '" + project.packageName + "'");
        }

        // 2. Fix blank app name or version
        if (project.appName == null || project.appName.trim().isEmpty()) {
            project.appName = "ZX App";
            report.changedProject = true;
            report.add("Set default app name: 'ZX App'");
        }
        if (project.versionName == null || project.versionName.trim().isEmpty()) {
            project.versionName = "1.0.0";
            report.changedProject = true;
            report.add("Set default versionName: '1.0.0'");
        }
        if (project.versionCode < 1) {
            project.versionCode = 1;
            report.changedProject = true;
            report.add("Set default versionCode: 1");
        }

        // 3. Ensure at least one activity is enabled & marked as start activity
        if (project.activities != null && !project.activities.isEmpty()) {
            ZxActivitySpec start = project.findStartActivity();
            if (start == null) {
                ZxActivitySpec first = null;
                for (ZxActivitySpec a : project.activities) {
                    if (a.enabled && a.included) { first = a; break; }
                }
                if (first == null) {
                    first = project.activities.get(0);
                    first.enabled = true;
                    first.included = true;
                }
                for (ZxActivitySpec a : project.activities) a.isStartActivity = false;
                first.isStartActivity = true;
                report.changedProject = true;
                report.add("Fixed Start Activity → " + first.name);
            }

            // 4. Prune broken OPEN_ACTIVITY links pointing to deleted/disabled screens
            for (ZxActivitySpec a : project.activities) {
                if (a.widgets == null) continue;
                for (ZxWidgetSpec w : a.widgets) {
                    if (w.action != null && "OPEN_ACTIVITY".equals(w.action.type)
                            && w.action.target != null && !w.action.target.isEmpty()) {
                        ZxActivitySpec target = project.findActivityById(w.action.target);
                        if (target == null || !target.enabled || !target.included) {
                            w.action.type = "NONE";
                            w.action.target = "";
                            report.changedProject = true;
                            report.add("Cleared broken nav link on " + a.name + "." + w.label);
                        }
                    }
                }
            }
        }

        // 5. Disable incompatible third-party libraries so build doesn't stall
        if (project.libraries != null) {
            for (ZxLibrarySpec lib : project.libraries) {
                if (lib.enabled && !lib.compatible) {
                    lib.enabled = false;
                    report.changedProject = true;
                    report.add("Disabled incompatible library: " + lib.name);
                }
            }
        }

        // 6. Verify backend safety (warn / auto-strip forbidden keys if accidentally pasted)
        BackendValidator.ValidationResult bCheck = BackendValidator.checkProjectBackendSafety(project);
        if (!bCheck.ok && bCheck.message != null && bCheck.message.startsWith("SECURITY BLOCK")) {
            if (project.backend != null) {
                project.backend.supabaseAnonKey = "";
                report.changedProject = true;
                report.add("Auto-cleared unsafe backend key (never embed service_role / private keys).");
            }
        }

        // 7. Repair DEX file immutability permissions for Android 14+ (API 34+)
        if (tc != null) {
            File tcDir = tc.getExtractedToolchainDir();
            File ecjDex = new File(tcDir, "dex/ecj-dex.jar");
            File d8Dex = new File(tcDir, "dex/d8-dex.jar");
            if (!ecjDex.exists() || !d8Dex.exists()) {
                report.forceReextractToolchain = true;
                report.add("Scheduled toolchain DEX re-extraction (missing ecj-dex/d8-dex).");
            } else {
                LocalApkCompiler.ensureReadOnly(ecjDex);
                LocalApkCompiler.ensureReadOnly(d8Dex);
            }
        }

        // 8. Kotlin compiler missing on-device: Compose projects generate .kt files,
        //    but the bundled toolchain ships no kotlin-dex.jar, so LocalApkCompiler
        //    can never compile them on-device. Auto-fallback: switch this project to
        //    the Native Java framework (same screens/widgets, generated as Android
        //    Views) so the on-device build succeeds. The Compose/Kotlin project ZIP
        //    can still be built via GitHub Actions / Android Studio if needed.
        if (ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework) && tc != null) {
            File kotlinDex = new File(tc.getExtractedToolchainDir(), "dex/kotlin-dex.jar");
            if (!kotlinDex.exists()) {
                project.projectFramework = ZxProject.FRAMEWORK_NATIVE_JAVA;
                report.changedProject = true;
                report.add("Kotlin compiler (kotlin-dex.jar) not bundled for on-device builds — auto-switched this project to Native Java framework. Same screens & widgets will build as a working APK now.");
            }
        }

        return report;
    }

    /** Diagnoses a failed build error/log and applies targeted recovery before automatic retry. */
    public static FixReport diagnoseAndRepairFailure(Context ctx, File projectBuildRoot, ToolchainManager tc, String errorText) {
        FixReport report = new FixReport();
        String e = errorText == null ? "" : errorText.toLowerCase();

        // Android 14+ writable DEX error or corrupted DEX/resource bundle
        if (e.contains("writable dex") || e.contains("securityexception")
                || e.contains("missingresourceexception") || e.contains("sourceversion")
                || e.contains("classnotfoundexception") || e.contains("noclassdeffounderror")
                || e.contains("ecj-dex") || e.contains("d8-dex") || e.contains("missing")) {
            report.forceReextractToolchain = true;
            cleanDir(new File(ctx.getCodeCacheDir(), "zx_dex_opt"));
            report.add("Cleared stale dex-opt cache & flagged fresh toolchain extraction (0444 read-only).");
        }

        // aapt2: "<manifest> must have a 'package' attribute" (Compose projects generated
        // before the manifest-package fix). Patch the generated manifest in place so the
        // automatic retry compiles without needing a full project regeneration.
        if (e.contains("must have a 'package' attribute") || e.contains("missing 'package' attribute")) {
            if (repairGeneratedManifestPackage(projectBuildRoot)) {
                report.add("Fixed AndroidManifest.xml: added missing package attribute (aapt2 link error).");
            }
        }

        // Missing Kotlin compiler on-device: the bundled toolchain has no
        // kotlin-dex.jar, so .kt sources can never compile here. ApkBuilder handles
        // the actual recovery (framework switch + full source regeneration as
        // Native Java); this note keeps the diagnosis transparent in the log.
        if (e.contains("kotlin-dex.jar") || e.contains("kotlin (.kt) files")) {
            report.add("Kotlin compiler (kotlin-dex.jar) is not bundled — ApkBuilder will regenerate this project as Native Java and retry (same screens & widgets).");
        }

        // Dependency classpath collision / D8 / R8 / OOM inside compiler
        if (e.contains("invocationtargetexception") || e.contains("classpath")
                || e.contains("ecj") || e.contains("bad class file") || e.contains("incompatible")
                || e.contains("nosuchmethodexception") || e.contains("addlibraryfiles")
                || e.contains("addprogramfiles") || e.contains("outofmemory")
                || e.contains("65536") || e.contains("multidex")) {
            report.skipOptionalDepsClasspath = true;
            report.add("Retrying ECJ/D8 with minimal Android API 34 bootclasspath (skipping unused deps/*.jar).");
        }

        // Stale intermediate build output
        if (projectBuildRoot != null) {
            cleanDir(new File(projectBuildRoot, "build_zx"));
            report.add("Cleaned intermediate build_zx/ output directory.");
        }

        return report;
    }

    private static void cleanDir(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) cleanDir(c);
        }
        f.delete();
    }

    /**
     * Repairs a generated AndroidManifest.xml that is missing the package attribute
     * (aapt2 link fails with "must have a 'package' attribute"). The package is derived
     * from the generated Java/Kotlin source tree (first directory under src/main/java
     * that contains a .java/.kt file), falling back to com.example.zxapp.
     * Returns true when the manifest was patched.
     */
    public static boolean repairGeneratedManifestPackage(File projectBuildRoot) {
        if (projectBuildRoot == null) return false;
        File manifest = new File(projectBuildRoot, "app/src/main/AndroidManifest.xml");
        if (!manifest.exists()) return false;
        try {
            String xml = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
            if (xml.contains("package=\"")) return false;
            String pkg = detectPackageFromSources(new File(projectBuildRoot, "app/src/main/java"));
            if (pkg == null || pkg.isEmpty()) pkg = "com.example.zxapp";
            String fixed;
            int lt = xml.indexOf("<manifest");
            if (lt < 0) return false;
            int gt = xml.indexOf('>', lt);
            if (gt < 0) return false;
            String head = xml.substring(lt, gt);
            if (head.endsWith("/")) {
                fixed = xml.substring(0, gt - 1) + " package=\"" + pkg + "\"/>" + xml.substring(gt + 1);
            } else {
                fixed = xml.substring(0, gt) + " package=\"" + pkg + "\">" + xml.substring(gt + 1);
            }
            try (FileOutputStream fos = new FileOutputStream(manifest)) {
                fos.write(fixed.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    private static String detectPackageFromSources(File javaRoot) {
        if (javaRoot == null || !javaRoot.exists()) return null;
        File[] kids = javaRoot.listFiles();
        if (kids == null) return null;
        for (File k : kids) {
            if (!k.isDirectory()) continue;
            String found = findPackageDir(k, k.getName(), 6);
            if (found != null) return found;
        }
        return null;
    }

    private static String findPackageDir(File dir, String path, int depth) {
        if (depth < 0 || dir == null) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && (f.getName().endsWith(".java") || f.getName().endsWith(".kt"))) {
                return path;
            }
        }
        for (File f : files) {
            if (f.isDirectory()) {
                String r = findPackageDir(f, path + "." + f.getName(), depth - 1);
                if (r != null) return r;
            }
        }
        return null;
    }
}
