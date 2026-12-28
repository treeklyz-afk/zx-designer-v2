package com.zxdesigner.builder;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.diagnostics.DiagnosticsActivity;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.io.File;

/**
 * Screen 15 — Build APK screen with real 9-stage build pipeline, live logs,
 * built-in Auto-Fixer (Auto-Fix & Rebuild button), exact error unwrapping,
 * Copy Error, Copy Full Logs, Export ZIP, and Diagnostics.
 */
public class BuildApkActivity extends BaseZxActivity {
    private ZxProject project;
    private TextView stageTv, durationTv, logTv, errorCardTv, autoFixBadge;
    private TextView autoFixMainBtn;
    private ProgressBar progressBar;
    private LinearLayout errorPanel;
    private ScrollView logScroll;
    private final StringBuilder logBuffer = new StringBuilder();
    private String lastExactError = "";
    private File lastExportedZip;
    private ApkBuilder activeBuilder;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Build APK", project.appName + " • v" + project.versionName,
                "Diagnostics", v -> {
                    Intent i = new Intent(this, DiagnosticsActivity.class);
                    i.putExtra("project_id", project.id);
                    startActivity(i);
                }));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 14));

        // Bold Material 3 Build Status Card
        LinearLayout statusCard = UiKit.makeCard(this, true);
        LinearLayout stHead = new LinearLayout(this);
        stHead.setOrientation(LinearLayout.HORIZONTAL);
        stHead.setGravity(Gravity.CENTER_VERTICAL);
        autoFixBadge = UiKit.badge(this, "✦ AUTO-FIXER ON", UiKit.NEON);
        stHead.addView(autoFixBadge);
        View sp = new View(this);
        stHead.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        stHead.addView(UiKit.label(this, "ECJ 4.6.1 • D8", Responsive.safeSp(this, 11f), UiKit.CYAN, true));
        statusCard.addView(stHead);

        stageTv = UiKit.label(this, "Ready to compile...", 18f, Color.WHITE, true);
        stageTv.setPadding(0, ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 2));
        statusCard.addView(stageTv);

        durationTv = UiKit.label(this, "9-stage pipeline • real logs, auto-fixer & verification", 12.5f, UiKit.TEXT_SECONDARY, false);
        durationTv.setPadding(0, 0, 0, ColorUtil.dp(this, 12));
        statusCard.addView(durationTv);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.getProgressDrawable().setColorFilter(UiKit.NEON, android.graphics.PorterDuff.Mode.SRC_IN);
        statusCard.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 10)));
        body.addView(statusCard);

        // Error Panel with Auto-Fix & Retry CTA (hidden until real failure occurs)
        errorPanel = new LinearLayout(this);
        errorPanel.setOrientation(LinearLayout.VERTICAL);
        errorPanel.setVisibility(View.GONE);
        errorPanel.setBackground(ColorUtil.roundRect(Color.parseColor("#2A1114"), ColorUtil.dp(this, 16), ColorUtil.dp(this, 1), UiKit.RED));
        int ep = ColorUtil.dp(this, 14);
        errorPanel.setPadding(ep, ep, ep, ep);
        errorPanel.addView(UiKit.label(this, "Build Error Details", 14.5f, UiKit.RED, true));
        errorCardTv = UiKit.label(this, "", 12.5f, Color.parseColor("#FFD2D6"), false);
        errorCardTv.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 10));
        errorPanel.addView(errorCardTv);

        TextView autoFixBtn = UiKit.primaryButton(this, "✦ Auto-Fix & Rebuild", v -> startBuild(true));
        errorPanel.addView(autoFixBtn);

        LinearLayout errBtns = new LinearLayout(this);
        errBtns.setOrientation(LinearLayout.HORIZONTAL);
        errBtns.setPadding(0, ColorUtil.dp(this, 4), 0, 0);
        errBtns.addView(errChip("Copy Error", () -> UiKit.copyToClipboard(this, "Build Error", lastExactError)));
        errBtns.addView(errChip("Copy Logs", () -> UiKit.copyToClipboard(this, "Build Logs", logBuffer.toString())));
        errBtns.addView(errChip("Export ZIP", () -> {
            if (lastExportedZip != null && lastExportedZip.exists()) {
                UiKit.shareFile(this, lastExportedZip, "application/zip", "Export ZX Project ZIP");
            } else {
                Toast.makeText(this, "Run build first to generate project ZIP.", Toast.LENGTH_SHORT).show();
            }
        }));
        errorPanel.addView(errBtns);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.bottomMargin = ColorUtil.dp(this, 10);
        body.addView(errorPanel, elp);

        body.addView(UiKit.sectionLabel(this, "Live Build Logs"));
        logScroll = new ScrollView(this);
        logScroll.setBackground(ColorUtil.roundRect(Color.parseColor("#030507"), ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.STROKE));

        // ALWAYS-VISIBLE Auto-Fixer CTA: user asked that on any build failure one tap on
        // Auto-Fix repairs the project (package, manifest, toolchain, classpath) and rebuilds.
        autoFixMainBtn = UiKit.primaryButton(this, "✦ Auto-Fix & Build APK", v -> startBuild(true));
        LinearLayout.LayoutParams afLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        afLp.topMargin = ColorUtil.dp(this, 12);
        afLp.bottomMargin = ColorUtil.dp(this, 10);
        body.addView(autoFixMainBtn, afLp);

        logTv = new TextView(this);
        logTv.setTypeface(Typeface.MONOSPACE);
        logTv.setTextSize(Responsive.safeSp(this, 11.5f));
        logTv.setTextColor(UiKit.TEXT_PRIMARY);
        logTv.setLineSpacing(ColorUtil.dp(this, 2), 1f);
        int lp = ColorUtil.dp(this, 12);
        logTv.setPadding(lp, lp, lp, lp);
        logScroll.addView(logTv);
        body.addView(logScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottomRow = UiKit.makeResponsivePair(this,
                UiKit.secondaryButton(this, "Copy Logs", v -> UiKit.copyToClipboard(this, "Full Build Logs", logBuffer.toString())),
                UiKit.primaryButton(this, "✦ Auto-Fix & Build", v -> startBuild(true)),
                1f, 1.3f);
        bottomRow.setPadding(0, ColorUtil.dp(this, 12), 0, 0);
        body.addView(bottomRow);

        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        startBuild(false);
    }

    private void startBuild(boolean forceAutoFix) {
        logBuffer.setLength(0);
        logTv.setText("");
        errorPanel.setVisibility(View.GONE);
        progressBar.setProgress(0);
        stageTv.setText(forceAutoFix ? "Running Auto-Fixer..." : "Starting build...");
        if (activeBuilder != null) activeBuilder.cancel();
        activeBuilder = new ApkBuilder();

        new Thread(() -> activeBuilder.runBuild(this, project, ZxApplication.get().toolchain(), forceAutoFix, new ApkBuilder.BuildListener() {
            @Override public void onStageChanged(int idx, String stageName, int pct) {
                runOnUiThread(() -> {
                    stageTv.setText(stageName);
                    progressBar.setProgress(pct);
                });
            }

            @Override public void onLog(String line, boolean isError, boolean isWarning) {
                runOnUiThread(() -> {
                    logBuffer.append(line).append('\n');
                    logTv.setText(logBuffer.toString());
                    logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
                });
            }

            @Override public void onFailed(String exactError, String fileHint, int lineHint, String fullLog, long durationMs) {
                runOnUiThread(() -> {
                    lastExactError = exactError + (fileHint.isEmpty() ? "" : "\nFile: " + fileHint + (lineHint > 0 ? ":" + lineHint : ""));
                    File possibleZip = new File(getFilesDir(), "exports/" + project.appName.trim().toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_zx_project.zip");
                    if (possibleZip.exists()) lastExportedZip = possibleZip;
                    stageTv.setText("Build Stopped — Tap Auto-Fix Below");
                    durationTv.setText("Duration: " + String.format("%.2fs", durationMs / 1000.0));
                    errorCardTv.setText(lastExactError);
                    errorPanel.setVisibility(View.VISIBLE);
                    // Pulse the always-visible Auto-Fix button so the recovery action is obvious.
                    if (autoFixMainBtn != null) {
                        autoFixMainBtn.setText("✦ Tap Here: Auto-Fix & Rebuild");
                        android.view.animation.Animation pulse = android.view.animation.AnimationUtils.loadAnimation(
                                BuildApkActivity.this, android.R.anim.fade_in);
                        pulse.setRepeatCount(android.view.animation.Animation.INFINITE);
                        pulse.setRepeatMode(android.view.animation.Animation.REVERSE);
                        pulse.setDuration(700);
                        autoFixMainBtn.startAnimation(pulse);
                    }
                });
            }

            @Override public void onSuccess(File apkFile, File exportedZip, long durationMs, String summary) {
                runOnUiThread(() -> {
                    progressBar.setProgress(100);
                    stageTv.setText("Build Verified!");
                    durationTv.setText("Completed in " + String.format("%.2fs", durationMs / 1000.0));
                    Intent i = new Intent(BuildApkActivity.this, ApkSuccessActivity.class);
                    i.putExtra("project_id", project.id);
                    i.putExtra("apk_path", apkFile.getAbsolutePath());
                    i.putExtra("zip_path", exportedZip.getAbsolutePath());
                    i.putExtra("duration_ms", durationMs);
                    startActivity(i);
                });
            }
        })).start();
    }

    private TextView errChip(String text, Runnable click) {
        TextView tv = UiKit.badge(this, text, UiKit.TEXT_PRIMARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = ColorUtil.dp(this, 6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (activeBuilder != null) activeBuilder.cancel();
    }
}
