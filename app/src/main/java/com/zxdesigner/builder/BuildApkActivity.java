package com.zxdesigner.builder;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.diagnostics.DiagnosticsActivity;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.io.File;

/**
 * Screen 15 — Build APK screen with real 9-stage build pipeline, live logs,
 * exact error reporting, Copy Error, Copy Full Logs, Retry Build, and Diagnostics.
 */
public class BuildApkActivity extends BaseZxActivity {
    private ZxProject project;
    private TextView stageTv, durationTv, logTv, errorCardTv;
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
        int p = ColorUtil.dp(this, 16);
        body.setPadding(p, p, p, p);

        // Status Card
        LinearLayout statusCard = UiKit.makeCard(this, true);
        stageTv = UiKit.label(this, "Ready to compile...", 16f, Color.WHITE, true);
        statusCard.addView(stageTv);
        durationTv = UiKit.label(this, "9-stage pipeline • real logs & verification", 12f, UiKit.TEXT_SECONDARY, false);
        durationTv.setPadding(0, ColorUtil.dp(this, 3), 0, ColorUtil.dp(this, 10));
        statusCard.addView(durationTv);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.getProgressDrawable().setColorFilter(UiKit.NEON, android.graphics.PorterDuff.Mode.SRC_IN);
        statusCard.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 8)));
        body.addView(statusCard);

        // Error Panel (hidden until real failure occurs)
        errorPanel = new LinearLayout(this);
        errorPanel.setOrientation(LinearLayout.VERTICAL);
        errorPanel.setVisibility(View.GONE);
        errorPanel.setBackground(ColorUtil.roundRect(Color.parseColor("#2A1114"), ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.RED));
        int ep = ColorUtil.dp(this, 14);
        errorPanel.setPadding(ep, ep, ep, ep);
        errorCardTv = UiKit.label(this, "", 12.5f, Color.parseColor("#FFD2D6"), false);
        errorPanel.addView(errorCardTv);

        LinearLayout errBtns = new LinearLayout(this);
        errBtns.setOrientation(LinearLayout.HORIZONTAL);
        errBtns.setPadding(0, ColorUtil.dp(this, 10), 0, 0);
        errBtns.addView(errChip("Copy Error", () -> UiKit.copyToClipboard(this, "Build Error", lastExactError)));
        errBtns.addView(errChip("Copy Logs", () -> UiKit.copyToClipboard(this, "Build Logs", logBuffer.toString())));
        errBtns.addView(errChip("Retry", this::startBuild));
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
        logScroll.setBackground(ColorUtil.roundRect(Color.parseColor("#030507"), ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        logTv = new TextView(this);
        logTv.setTypeface(Typeface.MONOSPACE);
        logTv.setTextSize(11f);
        logTv.setTextColor(UiKit.TEXT_PRIMARY);
        int lp = ColorUtil.dp(this, 12);
        logTv.setPadding(lp, lp, lp, lp);
        logScroll.addView(logTv);
        body.addView(logScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setPadding(0, ColorUtil.dp(this, 12), 0, 0);
        TextView copyLogs = UiKit.secondaryButton(this, "Copy Full Logs", v -> UiKit.copyToClipboard(this, "Full Build Logs", logBuffer.toString()));
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = ColorUtil.dp(this, 8);
        bottomRow.addView(copyLogs, b1);
        TextView runAgain = UiKit.primaryButton(this, "Rebuild", v -> startBuild());
        bottomRow.addView(runAgain, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(bottomRow);

        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        startBuild();
    }

    private void startBuild() {
        logBuffer.setLength(0);
        logTv.setText("");
        errorPanel.setVisibility(View.GONE);
        progressBar.setProgress(0);
        stageTv.setText("Starting build...");
        activeBuilder = new ApkBuilder();

        new Thread(() -> activeBuilder.runBuild(this, project, ZxApplication.get().toolchain(), new ApkBuilder.BuildListener() {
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
                    stageTv.setText("Build Stopped — Action Needed");
                    durationTv.setText("Duration: " + String.format("%.2fs", durationMs / 1000.0));
                    errorCardTv.setText(lastExactError);
                    errorPanel.setVisibility(View.VISIBLE);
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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
