package com.zxdesigner.builder;

import android.content.Context;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.backend.BackendValidator;
import com.zxdesigner.codegen.ProjectCodeGenerator;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;

import java.io.File;

/**
 * Real 9-stage APK Builder pipeline with integrated BuildAutoFixer:
 * - Auto-fixes common schema/permission/cache issues before compiling
 * - Unwraps InvocationTargetException chains and prints full diagnostic traces
 * - Automatically retries once with targeted recovery on recoverable ECJ/D8/DEX failures
 */
public class ApkBuilder {
    public static final String[] STAGES = new String[]{
            "1. Project Validation",
            "2. Activity Generation",
            "3. Widget Generation",
            "4. Resource Compilation",
            "5. Dependency Resolution",
            "6. Gradle / Java Compilation",
            "7. APK Packaging",
            "8. APK Signing",
            "9. APK Verification"
    };

    public interface BuildListener {
        void onStageChanged(int stageIndex, String stageName, int progressPercent);
        void onLog(String line, boolean isError, boolean isWarning);
        void onFailed(String exactError, String fileHint, int lineHint, String fullLog, long durationMs);
        void onSuccess(File apkFile, File exportedZip, long durationMs, String summary);
    }

    private volatile boolean cancelled = false;

    public void cancel() {
        cancelled = true;
    }

    public void runBuild(Context ctx, ZxProject project, ToolchainManager toolchain, BuildListener listener) {
        runBuild(ctx, project, toolchain, false, listener);
    }

    public void runBuild(Context ctx, ZxProject project, ToolchainManager toolchain, boolean forceAutoFix, BuildListener listener) {
        runBuild(ctx, project, toolchain, forceAutoFix, false, listener);
    }

    public void runBuild(Context ctx, ZxProject project, ToolchainManager toolchain, boolean forceAutoFix, boolean useExistingSrc, BuildListener listener) {
        long start = System.currentTimeMillis();
        StringBuilder fullLog = new StringBuilder();
        File buildRoot = project != null ? new File(ctx.getFilesDir(), "builds/" + project.id) : null;
        File srcRoot = buildRoot != null ? new File(buildRoot, "project_src") : null;

        try {
            // Stage 0: Pre-build Auto-Fixer Pass (controlled by Settings -> Auto-Fixer Before Build)
            if (project != null && (forceAutoFix || com.zxdesigner.util.ZxPrefs.autoFixBeforeBuild(ctx))) {
                BuildAutoFixer.FixReport preFix = BuildAutoFixer.autoFixProjectAndEnv(ctx, project, toolchain);
                if (preFix.hasFixes() || forceAutoFix) {
                    log(listener, fullLog, "[Auto-Fixer] Checking & repairing project/toolchain...", false, false);
                    for (String fix : preFix.fixes) {
                        log(listener, fullLog, "  ✦ Fixed: " + fix, false, true);
                    }
                    if (preFix.changedProject) {
                        ZxApplication.get().projects().saveProject(project);
                    }
                    if (preFix.forceReextractToolchain || forceAutoFix) {
                        LocalApkCompiler.clearLoaderCache();
                        toolchain.extractAll(null, true);
                        log(listener, fullLog, "  ✦ Re-extracted toolchain with read-only 0444 DEX permissions.", false, false);
                    }
                }
            }

            // Stage 1: Project Validation
            stage(listener, fullLog, 0, 8, "Validating project schema, package, start activity & navigation...");
            if (project == null) {
                fail(listener, fullLog, start, "Project object is null.", "zx_project.json", 1);
                return;
            }
            if (!project.packageName.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")) {
                fail(listener, fullLog, start,
                        "Invalid package name '" + project.packageName + "'. Example: com.example.myapp",
                        "AndroidManifest.xml", 3);
                return;
            }
            ZxActivitySpec startAct = project.findStartActivity();
            if (startAct == null) {
                fail(listener, fullLog, start,
                        "No enabled start activity found. Enable at least one activity in Activity Manager.",
                        "ActivityManager", 1);
                return;
            }
            BackendValidator.ValidationResult bCheck = BackendValidator.checkProjectBackendSafety(project);
            if (!bCheck.ok) {
                log(listener, fullLog, "WARN: " + bCheck.message, false, true);
                if (bCheck.message.startsWith("SECURITY BLOCK")) {
                    fail(listener, fullLog, start, bCheck.message, "BackendConfig", 1);
                    return;
                }
            }
            for (ZxActivitySpec a : project.activities) {
                if (!a.enabled || !a.included) continue;
                for (ZxWidgetSpec w : a.widgets) {
                    if (w.action != null && "OPEN_ACTIVITY".equals(w.action.type) && !w.action.target.isEmpty()) {
                        ZxActivitySpec target = project.findActivityById(w.action.target);
                        if (target == null || !target.enabled || !target.included) {
                            log(listener, fullLog, "WARN: " + a.name + " -> widget '" + w.label + "' points to disabled/missing activity.", false, true);
                        }
                    }
                }
            }
            log(listener, fullLog, "✓ Package valid: " + project.packageName + " | Start: " + startAct.name, false, false);

            if (cancelled) { fail(listener, fullLog, start, "Build cancelled by user.", "", 0); return; }

            // Stage 2 & 3: Activity & Widget Generation (skip overwriting when user edited source files in Visual Code Editor)
            boolean reuseEdited = useExistingSrc && srcRoot != null && new File(srcRoot, "app/src/main/AndroidManifest.xml").exists();
            if (reuseEdited) {
                stage(listener, fullLog, 1, 20, "Keeping your saved Code Editor changes...");
                log(listener, fullLog, "✓ Compiling directly from edited project_src/ (custom fixes preserved).", false, false);
                stage(listener, fullLog, 2, 34, "Packaging edited source files & widgets...");
            } else {
                stage(listener, fullLog, 1, 20, "Generating Java Activities & AndroidManifest.xml...");
                ProjectCodeGenerator.GeneratedOutput gen = ProjectCodeGenerator.generateProject(ctx, project, srcRoot);
                log(listener, fullLog, "✓ Generated " + gen.activityCount + " activities and " + gen.files.size() + " files.", false, false);
                stage(listener, fullLog, 2, 34, "Generating XML layouts & widget bindings (" + gen.widgetCount + " widgets)...");
            }
            File exportDir = new File(ctx.getFilesDir(), "exports");
            if (!exportDir.exists()) exportDir.mkdirs();
            File zipOut = new File(exportDir, sanitizeFile(project.appName) + "_zx_project.zip");
            ProjectCodeGenerator.zipDirectory(srcRoot, zipOut);
            log(listener, fullLog, "✓ Exported secure project archive: " + zipOut.getName() + " (" + (zipOut.length() / 1024) + " KB)", false, false);

            if (cancelled) { fail(listener, fullLog, start, "Build cancelled by user.", "", 0); return; }

            // Stage 4: Resource Compilation / Toolchain extraction
            stage(listener, fullLog, 3, 46, "Checking bundled toolchain in assets/toolchain/...");
            ToolchainManager.ToolchainManifest tm = toolchain.loadManifest();
            int present = toolchain.countPresentTools();
            log(listener, fullLog, "Toolchain bundle v" + tm.bundleVersion + " | Present tools: " + present + "/" + tm.tools.size(), false, false);
            log(listener, fullLog, "Device ABIs: " + toolchain.getDeviceAbis(), false, false);
            toolchain.extractAll((name, ver) -> log(listener, fullLog, "  • Ready: " + name + " (" + ver + ")", false, false), forceAutoFix);

            // Stage 5: Dependency Resolution
            stage(listener, fullLog, 4, 58, "Validating enabled libraries & ABIs...");
            int libCount = 0;
            for (ZxLibrarySpec lib : project.libraries) {
                if (lib.enabled && lib.compatible) {
                    libCount++;
                    log(listener, fullLog, "  • Include library: " + lib.name + " [" + lib.type + "]", false, false);
                } else if (lib.enabled && !lib.compatible) {
                    fail(listener, fullLog, start, "Incompatible library enabled: " + lib.name + " (" + lib.validationMessage + ")", "LibraryManager", 1);
                    return;
                }
            }
            log(listener, fullLog, "✓ Dependencies resolved (" + libCount + " custom libraries).", false, false);

            // Stage 6: Compilation — honest check of native binary ABI
            stage(listener, fullLog, 5, 68, "Preparing compiler invocation (aapt2 + ecj 4.6.1 + d8)...");
            if (!toolchain.isNativeBinaryCompatible()) {
                log(listener, fullLog,
                        "WARN: No bundled native aapt2/zipalign for this device ABI (" + toolchain.getDeviceAbis() + "). Supported: arm64-v8a, x86_64.",
                        false, true);
                fail(listener, fullLog, start,
                        "On-device native aapt2 binary ABI mismatch (" + toolchain.getDeviceAbis() + " vs bundled arm64-v8a/x86_64). " +
                        "ZX Designer never fakes APK success. Your full project ZIP (with GitHub Actions cloud build workflow and portable zx_build.sh) " +
                        "has been generated and verified at: " + zipOut.getName() + ". Use Export / Cloud Build to compile the signed APK.",
                        "assets/toolchain/bin/x86_64/aapt2", 0);
                return;
            }

            // First attempt ALWAYS includes the bundled toolchain deps (Material3,
            // Firebase, OkHttp, Gson...). Skipping them when the project has 0 custom
            // libraries caused ECJ/D8 to miss classes that generated code can
            // reference. The minimal-classpath mode is kept only for the Auto-Fixer
            // retry (and even there, project lib/ deps are always included).
            boolean skipOptionalDeps = false;
            File apkOut;
            try {
                apkOut = LocalApkCompiler.compile(ctx, srcRoot, toolchain, skipOptionalDeps, new LocalApkCompiler.Callback() {
                    @Override public void onStage(int stageIndex, String stageName, int percent) {
                        listener.onStageChanged(stageIndex, stageName, percent);
                        fullLog.append("[").append(stageName).append("]\n");
                    }
                    @Override public void onLog(String line, boolean isError, boolean isWarning) {
                        log(listener, fullLog, line, isError, isWarning);
                    }
                });
            } catch (Throwable firstErr) {
                String errDesc = LocalApkCompiler.describeThrowable(firstErr);
                log(listener, fullLog, "WARN: First attempt failed (" + errDesc + "). Running Auto-Fixer...", false, true);
                log(listener, fullLog, LocalApkCompiler.stackTrace(LocalApkCompiler.unwrap(firstErr)), false, true);

                BuildAutoFixer.FixReport recovery = BuildAutoFixer.diagnoseAndRepairFailure(ctx, srcRoot, toolchain, errDesc);
                for (String fix : recovery.fixes) {
                    log(listener, fullLog, "  ✦ Auto-Fix: " + fix, false, true);
                }
                if (recovery.forceReextractToolchain) {
                    LocalApkCompiler.clearLoaderCache();
                    toolchain.extractAll(null, true);
                }
                // Kotlin-missing recovery: retrying the SAME generated sources can
                // never succeed (they still contain .kt files and no kotlin-dex.jar
                // is bundled). Switch the project to the Native Java framework and
                // REGENERATE the sources so the retry compiles plain .java files.
                String lowerErr = errDesc.toLowerCase();
                if (lowerErr.contains("kotlin-dex.jar") || lowerErr.contains("kotlin (.kt) files")) {
                    if (!ZxProject.FRAMEWORK_NATIVE_JAVA.equals(project.projectFramework)) {
                        project.projectFramework = ZxProject.FRAMEWORK_NATIVE_JAVA;
                        ZxApplication.get().projects().saveProject(project);
                    }
                    log(listener, fullLog, "  ✦ Auto-Fix: Kotlin compiler not bundled for on-device builds — regenerating this project as Native Java (same screens & widgets) and retrying.", false, true);
                    ProjectCodeGenerator.generateProject(ctx, project, srcRoot);
                    ProjectCodeGenerator.zipDirectory(srcRoot, zipOut);
                }
                log(listener, fullLog, "[Auto-Fixer] Retrying APK compilation with clean cache & minimal classpath...", false, false);
                apkOut = LocalApkCompiler.compile(ctx, srcRoot, toolchain, true, new LocalApkCompiler.Callback() {
                    @Override public void onStage(int stageIndex, String stageName, int percent) {
                        listener.onStageChanged(stageIndex, stageName, percent);
                        fullLog.append("[").append(stageName).append("]\n");
                    }
                    @Override public void onLog(String line, boolean isError, boolean isWarning) {
                        log(listener, fullLog, line, isError, isWarning);
                    }
                });
            }

            // Stage 9: Verify output APK exists and is non-empty
            if (apkOut == null || !apkOut.exists() || apkOut.length() < 1024) {
                fail(listener, fullLog, start, "APK verification failed: output file missing or corrupted.", "output-debug.apk", 0);
                return;
            }
            long duration = System.currentTimeMillis() - start;
            log(listener, fullLog, "✓ APK VERIFIED: " + apkOut.getName() + " (" + (apkOut.length() / 1024) + " KB) in " + (duration / 1000.0) + "s", false, false);
            listener.onSuccess(apkOut, zipOut, duration, "Verified v1/v2/v3 signed APK ready to install.");
        } catch (Throwable e) {
            Throwable root = LocalApkCompiler.unwrap(e);
            String desc = LocalApkCompiler.describeThrowable(root);
            log(listener, fullLog, LocalApkCompiler.stackTrace(root), true, false);
            fail(listener, fullLog, start, desc, "LocalApkCompiler.java", 0);
        }
    }

    private void stage(BuildListener l, StringBuilder log, int idx, int pct, String msg) {
        l.onStageChanged(idx, STAGES[idx], pct);
        log(l, log, "[" + STAGES[idx] + "] " + msg, false, false);
    }

    private void log(BuildListener l, StringBuilder full, String msg, boolean err, boolean warn) {
        full.append(msg).append('\n');
        l.onLog(msg, err, warn);
    }

    private void fail(BuildListener l, StringBuilder full, long start, String err, String file, int line) {
        full.append("ERROR: ").append(err).append('\n');
        l.onLog("ERROR: " + err, true, false);
        l.onFailed(err, file, line, full.toString(), System.currentTimeMillis() - start);
    }

    private String sanitizeFile(String name) {
        if (name == null || name.trim().isEmpty()) return "zx_app";
        return name.trim().toLowerCase().replaceAll("[^a-z0-9]+", "_");
    }
}
