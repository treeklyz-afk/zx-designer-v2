package com.zxdesigner.builder;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.codegen.CodeViewerActivity;
import com.zxdesigner.diagnostics.DiagnosticsActivity;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.io.File;

/**
 * Screen 15 — Enhanced 9-Stage Build APK Dashboard:
 * - Visual live 9-stage checklist (pending / active / passed / failed) + % readout
 * - Color-coded live compiler logs (green ✓, amber WARN, red ERROR, cyan [Stage])
 * - Smart Error-to-Editor Jump: parses exact ECJ/aapt2 file & line and opens
 *   CodeViewerActivity right at that exact line with 1-tap Save & Rebuild
 * - Auto-Fix & Rebuild (supports both fresh Canvas regeneration & edited-source mode)
 */
public class BuildApkActivity extends BaseZxActivity {
    private ZxProject project;
    private TextView stageTv, pctTv, durationTv, logTv, errorCardTv, openErrLineBtn, autoFixMainBtn;
    private ProgressBar progressBar;
    private LinearLayout errorPanel, stagesGrid;
    private final TextView[] stageChips = new TextView[ApkBuilder.STAGES.length];
    private ScrollView logScroll;
    private final StringBuilder rawLogBuffer = new StringBuilder();
    private final SpannableStringBuilder coloredLog = new SpannableStringBuilder();
    private String lastExactError = "";
    private BuildErrorParser.ParsedError lastParsedError;
    private File lastExportedZip;
    private ApkBuilder activeBuilder;
    private int currentStageIdx = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        boolean useExistingSrc = getIntent().getBooleanExtra("use_existing_src", false);
        boolean forceAutoFixStart = getIntent().getBooleanExtra("force_auto_fix", false);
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
        body.setPadding(ph, ColorUtil.dp(this, 12), ph, ColorUtil.dp(this, 12));

        // Enhanced Material 3 Build Progress Card
        LinearLayout statusCard = UiKit.makeCard(this, true);
        LinearLayout stHead = new LinearLayout(this);
        stHead.setOrientation(LinearLayout.HORIZONTAL);
        stHead.setGravity(Gravity.CENTER_VERTICAL);
        stHead.addView(UiKit.badge(this, "✦ AUTO-FIXER ON", UiKit.NEON));
        View sp = new View(this);
        stHead.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        pctTv = UiKit.label(this, "0%", Responsive.safeSp(this, 16f), UiKit.NEON, true);
        stHead.addView(pctTv);
        statusCard.addView(stHead);

        LinearLayout stageRow = new LinearLayout(this);
        stageRow.setOrientation(LinearLayout.HORIZONTAL);
        stageRow.setGravity(Gravity.CENTER_VERTICAL);
        stageRow.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 6));

        View buildGif = com.zxdesigner.util.GifView.create(this, "anim/zx_build_pulse.gif", android.widget.ImageView.ScaleType.FIT_CENTER);
        stageRow.addView(buildGif, new LinearLayout.LayoutParams(ColorUtil.dp(this, 48), ColorUtil.dp(this, 48)));

        LinearLayout stCol = new LinearLayout(this);
        stCol.setOrientation(LinearLayout.VERTICAL);
        stCol.setPadding(ColorUtil.dp(this, 10), 0, 0, 0);
        stageTv = UiKit.label(this, "Ready to compile...", 17f, Color.WHITE, true);
        stCol.addView(stageTv);
        durationTv = UiKit.label(this, useExistingSrc ? "Building with your Code Editor fixes..." : "9-stage pipeline • ECJ 4.6.1 • D8/R8 • Multi-DEX",
                11.5f, UiKit.TEXT_SECONDARY, false);
        stCol.addView(durationTv);
        stageRow.addView(stCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusCard.addView(stageRow);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.getProgressDrawable().setColorFilter(UiKit.NEON, android.graphics.PorterDuff.Mode.SRC_IN);
        statusCard.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 10)));

        // Compact 9-stage live status strip (3x3 grid)
        stagesGrid = new LinearLayout(this);
        stagesGrid.setOrientation(LinearLayout.VERTICAL);
        stagesGrid.setPadding(0, ColorUtil.dp(this, 10), 0, 0);
        String[] shortNames = new String[]{"Validate", "Activities", "Widgets", "aapt2 Res", "Deps", "ECJ Java", "D8 DEX", "Sign", "Verify"};
        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                TextView chip = new TextView(this);
                chip.setText("○ " + shortNames[idx]);
                chip.setTextSize(Responsive.safeSp(this, 10.5f));
                chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setTextColor(UiKit.TEXT_MUTED);
                chip.setPadding(ColorUtil.dp(this, 6), ColorUtil.dp(this, 4), ColorUtil.dp(this, 6), ColorUtil.dp(this, 4));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.rightMargin = c < 2 ? ColorUtil.dp(this, 4) : 0;
                clp.bottomMargin = ColorUtil.dp(this, 4);
                stageChips[idx] = chip;
                row.addView(chip, clp);
            }
            stagesGrid.addView(row);
        }
        statusCard.addView(stagesGrid);
        body.addView(statusCard);

        // Smart Error Panel with 1-tap Jump to Exact Line in Visual Code Editor!
        errorPanel = new LinearLayout(this);
        errorPanel.setOrientation(LinearLayout.VERTICAL);
        errorPanel.setVisibility(View.GONE);
        errorPanel.setBackground(ColorUtil.roundRect(Color.parseColor("#2A1114"), ColorUtil.dp(this, 16), ColorUtil.dp(this, 1), UiKit.RED));
        int ep = ColorUtil.dp(this, 14);
        errorPanel.setPadding(ep, ep, ep, ep);
        errorPanel.addView(UiKit.label(this, "Build Error Details", 14.5f, UiKit.RED, true));
        errorCardTv = UiKit.label(this, "", 12f, Color.parseColor("#FFD2D6"), false);
        errorCardTv.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 10));
        errorPanel.addView(errorCardTv);

        openErrLineBtn = UiKit.primaryButton(this, "✎ Open Error Line in Code Editor", v -> openErrorInCodeEditor());
        errorPanel.addView(openErrLineBtn);

        TextView openErrLogBtn = UiKit.secondaryButton(this, "📋 Open Full Error Log (Select & Copy)", v -> openErrorLogScreen("", 0, rawLogBuffer.toString()));
        errorPanel.addView(openErrLogBtn);

        TextView autoFixBtn = UiKit.secondaryButton(this, "✦ Auto-Fix & Regenerate APK", v -> startBuild(true, false));
        errorPanel.addView(autoFixBtn);

        LinearLayout errBtns = new LinearLayout(this);
        errBtns.setOrientation(LinearLayout.HORIZONTAL);
        errBtns.setPadding(0, ColorUtil.dp(this, 2), 0, 0);
        errBtns.addView(errChip("Copy Error", () -> UiKit.copyToClipboard(this, "Build Error", lastExactError)));
        errBtns.addView(errChip("Copy Logs", () -> UiKit.copyToClipboard(this, "Build Logs", rawLogBuffer.toString())));
        errBtns.addView(errChip("Export ZIP", () -> {
            if (lastExportedZip != null && lastExportedZip.exists()) {
                UiKit.shareFile(this, lastExportedZip, "application/zip", "Export ZX Project ZIP");
            } else {
                Toast.makeText(this, "Run build first to generate project ZIP.", Toast.LENGTH_SHORT).show();
            }
        }));
        errorPanel.addView(errBtns);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.bottomMargin = ColorUtil.dp(this, 8);
        body.addView(errorPanel, elp);

        body.addView(UiKit.sectionLabel(this, "Live Build Logs"));
        logScroll = new ScrollView(this);
        logScroll.setBackground(ColorUtil.roundRect(Color.parseColor("#030507"), ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.STROKE));
        logTv = new TextView(this);
        logTv.setTypeface(Typeface.MONOSPACE);
        logTv.setTextSize(Responsive.safeSp(this, 11f));
        logTv.setTextColor(UiKit.TEXT_PRIMARY);
        logTv.setTextIsSelectable(true);
        logTv.setLineSpacing(ColorUtil.dp(this, 2), 1f);
        int lp = ColorUtil.dp(this, 12);
        logTv.setPadding(lp, lp, lp, lp);
        logScroll.addView(logTv);
        body.addView(logScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        autoFixMainBtn = UiKit.primaryButton(this, "✦ Auto-Fix & Build APK", v -> startBuild(true, false));
        LinearLayout bottomRow = UiKit.makeResponsivePair(this,
                UiKit.secondaryButton(this, "Open Code", v -> {
                    Intent ci = new Intent(this, CodeViewerActivity.class);
                    ci.putExtra("project_id", project.id);
                    startActivity(ci);
                }),
                autoFixMainBtn, 0.85f, 1.35f);
        bottomRow.setPadding(0, ColorUtil.dp(this, 10), 0, 0);
        body.addView(bottomRow);

        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        startBuild(forceAutoFixStart, useExistingSrc);
    }

    private void updateStageStrip(int activeIdx, boolean failed) {
        String[] shortNames = new String[]{"Validate", "Activities", "Widgets", "aapt2 Res", "Deps", "ECJ Java", "D8 DEX", "Sign", "Verify"};
        for (int i = 0; i < stageChips.length; i++) {
            TextView tv = stageChips[i];
            if (tv == null) continue;
            if (failed && i == activeIdx) {
                tv.setText("✕ " + shortNames[i]);
                tv.setTextColor(UiKit.RED);
            } else if (i < activeIdx) {
                tv.setText("✓ " + shortNames[i]);
                tv.setTextColor(UiKit.NEON);
            } else if (i == activeIdx) {
                tv.setText("● " + shortNames[i]);
                tv.setTextColor(UiKit.CYAN);
            } else {
                tv.setText("○ " + shortNames[i]);
                tv.setTextColor(UiKit.TEXT_MUTED);
            }
        }
    }

    private void openErrorInCodeEditor() {
        Intent i = new Intent(this, CodeViewerActivity.class);
        i.putExtra("project_id", project.id);
        if (lastParsedError != null) {
            i.putExtra("error_file_path", lastParsedError.filePath);
            i.putExtra("error_line", lastParsedError.lineNumber);
            i.putExtra("error_message", lastParsedError.message);
        }
        startActivity(i);
    }

    private void openErrorLogScreen(String fileHint, int lineHint, String fullLog) {
        openErrorLogScreen(fileHint, lineHint, fullLog, 0L);
    }

    private void openErrorLogScreen(String fileHint, int lineHint, String fullLog, long durationMs) {
        Intent i = new Intent(this, BuildErrorLogActivity.class);
        i.putExtra("project_id", project.id);
        i.putExtra("exact_error", lastExactError);
        i.putExtra("full_log", fullLog != null ? fullLog : rawLogBuffer.toString());
        i.putExtra("file_hint", fileHint != null ? fileHint : (lastParsedError != null ? lastParsedError.filePath : ""));
        i.putExtra("line_hint", lineHint > 0 ? lineHint : (lastParsedError != null ? lastParsedError.lineNumber : 0));
        i.putExtra("duration_ms", durationMs);
        startActivity(i);
    }

    private void appendColoredLog(String line, boolean isError, boolean isWarning) {
        rawLogBuffer.append(line).append('\n');
        int start = coloredLog.length();
        coloredLog.append(line).append('\n');
        int color = UiKit.TEXT_PRIMARY;
        if (isError || line.startsWith("ERROR:")) color = UiKit.RED;
        else if (isWarning || line.startsWith("WARN:") || line.contains("✦")) color = UiKit.AMBER;
        else if (line.trim().startsWith("✓")) color = UiKit.NEON;
        else if (line.startsWith("[")) color = UiKit.CYAN;
        coloredLog.setSpan(new ForegroundColorSpan(color), start, coloredLog.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        logTv.setText(coloredLog);
        logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void startBuild(boolean forceAutoFix, boolean useExistingSrc) {
        rawLogBuffer.setLength(0);
        coloredLog.clear();
        logTv.setText("");
        errorPanel.setVisibility(View.GONE);
        progressBar.setProgress(0);
        pctTv.setText("0%");
        currentStageIdx = 0;
        updateStageStrip(0, false);
        autoFixMainBtn.clearAnimation();
        autoFixMainBtn.setText("✦ Auto-Fix & Build APK");
        stageTv.setText(useExistingSrc ? "Compiling your edited code..." : forceAutoFix ? "Running Auto-Fixer..." : "Starting build...");
        if (activeBuilder != null) activeBuilder.cancel();
        activeBuilder = new ApkBuilder();

        new Thread(() -> activeBuilder.runBuild(this, project, ZxApplication.get().toolchain(), forceAutoFix, useExistingSrc, new ApkBuilder.BuildListener() {
            @Override public void onStageChanged(int idx, String stageName, int pct) {
                runOnUiThread(() -> {
                    currentStageIdx = idx;
                    stageTv.setText(stageName);
                    progressBar.setProgress(pct);
                    pctTv.setText(pct + "%");
                    updateStageStrip(idx, false);
                });
            }

            @Override public void onLog(String line, boolean isError, boolean isWarning) {
                runOnUiThread(() -> appendColoredLog(line, isError, isWarning));
            }

            @Override public void onFailed(String exactError, String fileHint, int lineHint, String fullLog, long durationMs) {
                runOnUiThread(() -> {
                    lastExactError = exactError + (fileHint.isEmpty() ? "" : "\nFile: " + fileHint + (lineHint > 0 ? ":" + lineHint : ""));
                    lastParsedError = BuildErrorParser.parse(exactError, fileHint, lineHint);
                    File possibleZip = new File(getFilesDir(), "exports/" + project.appName.trim().toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_zx_project.zip");
                    if (possibleZip.exists()) lastExportedZip = possibleZip;
                    updateStageStrip(Math.max(0, currentStageIdx), true);
                    stageTv.setText("Build Stopped — Fix or Auto-Fix");
                    durationTv.setText("Duration: " + String.format("%.2fs", durationMs / 1000.0));
                    errorCardTv.setText(lastExactError);
                    if (lastParsedError.hasLocation()) {
                        openErrLineBtn.setText("✎ Fix Line " + lastParsedError.lineNumber + " in " + lastParsedError.shortFileName());
                        openErrLineBtn.setVisibility(View.VISIBLE);
                    } else {
                        openErrLineBtn.setText("✎ Open Code Editor");
                        openErrLineBtn.setVisibility(View.VISIBLE);
                    }
                    errorPanel.setVisibility(View.VISIBLE);
                    autoFixMainBtn.setText("✦ Tap Here: Auto-Fix & Rebuild");
                    if (com.zxdesigner.util.ZxPrefs.autoOpenErrorLog(BuildApkActivity.this)) {
                        openErrorLogScreen(fileHint, lineHint, fullLog, durationMs);
                    }
                });
            }

            @Override public void onSuccess(File apkFile, File exportedZip, long durationMs, String summary) {
                runOnUiThread(() -> {
                    progressBar.setProgress(100);
                    pctTv.setText("100%");
                    updateStageStrip(ApkBuilder.STAGES.length, false);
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
