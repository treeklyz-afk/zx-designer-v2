package com.zxdesigner.builder;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.codegen.CodeViewerActivity;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.List;

/**
 * Dedicated Build Error Log Screen (v2.9):
 * - Displays ALL parsed compiler/aapt2 errors as tappable cards with red line badges
 * - Tapping any error card jumps straight to that exact file & RED-highlighted line in CodeViewerActivity
 * - Selectable full error & build log text (long-press to select any part and copy!)
 * - 1-tap Copy All Errors, Copy Full Log, and Auto-Fix & Rebuild
 */
public class BuildErrorLogActivity extends BaseZxActivity {
    private ZxProject project;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        String exactError = safe(getIntent().getStringExtra("exact_error"));
        String fullLog = safe(getIntent().getStringExtra("full_log"));
        String fileHint = safe(getIntent().getStringExtra("file_hint"));
        int lineHint = getIntent().getIntExtra("line_hint", 0);
        long durationMs = getIntent().getLongExtra("duration_ms", 0);

        project = ZxApplication.get().projects().loadProject(pid);
        String titleSub = project != null ? project.appName + " • Select & Copy" : "Build Error Diagnostics";

        String combinedForParse = exactError + "\n" + fullLog;
        List<BuildErrorParser.ParsedError> errors = BuildErrorParser.parseAll(combinedForParse, fileHint, lineHint);

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Error Log", titleSub, "Copy All", v -> {
            UiKit.copyToClipboard(this, "ZX Build Error Log",
                    "=== ERRORS ===\n" + exactError + "\n\n=== FULL LOG ===\n" + fullLog);
            Toast.makeText(this, "Full error log copied!", Toast.LENGTH_SHORT).show();
        }));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 24));

        // Red Hero Summary Card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        int hp = ColorUtil.dp(this, 16);
        hero.setPadding(hp, hp, hp, hp);
        hero.setBackground(ColorUtil.gradientRect(Color.parseColor("#381117"), Color.parseColor("#18090C"),
                ColorUtil.dp(this, 18), ColorUtil.dp(this, 1), UiKit.RED));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = ColorUtil.dp(this, 12);
        hero.setLayoutParams(hlp);

        LinearLayout hRow = new LinearLayout(this);
        hRow.setOrientation(LinearLayout.HORIZONTAL);
        hRow.setGravity(Gravity.CENTER_VERTICAL);
        hRow.addView(UiKit.iconBadge(this, "✕", UiKit.RED, 44));
        LinearLayout hCol = new LinearLayout(this);
        hCol.setOrientation(LinearLayout.VERTICAL);
        hCol.setPadding(ColorUtil.dp(this, 12), 0, 0, 0);
        hCol.addView(UiKit.label(this, errors.size() + " Build Error(s) Detected", 17f, Color.WHITE, true));
        hCol.addView(UiKit.label(this,
                "Duration: " + String.format("%.2fs", durationMs / 1000.0) + " • Tap any error to open RED line",
                12f, Color.parseColor("#FFB5BC"), false));
        hRow.addView(hCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(hRow);

        LinearLayout copyRow = UiKit.makeResponsivePair(this,
                UiKit.secondaryButton(this, "📋 Copy Errors", v ->
                        UiKit.copyToClipboard(this, "Errors", exactError)),
                UiKit.secondaryButton(this, "📄 Copy Full Log", v ->
                        UiKit.copyToClipboard(this, "Full Log", fullLog.isEmpty() ? exactError : fullLog)),
                1f, 1f);
        copyRow.setPadding(0, ColorUtil.dp(this, 12), 0, 0);
        hero.addView(copyRow);
        body.addView(hero);

        // Clickable Error List Cards (jump to exact RED line in CodeViewerActivity)
        body.addView(UiKit.sectionLabel(this, "Click Error Line to Fix in Code Editor"));
        for (int i = 0; i < errors.size(); i++) {
            BuildErrorParser.ParsedError err = errors.get(i);
            LinearLayout card = UiKit.makeCard(this, false);
            card.setBackground(ColorUtil.roundRect(Color.parseColor("#240D11"),
                    ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), Color.parseColor("#99FF636B")));
            card.setOnClickListener(v -> openErrorLine(err));

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            String badgeTxt = err.hasLocation() ? (err.shortFileName() + " : LINE " + err.lineNumber) : ("ERROR #" + (i + 1));
            top.addView(UiKit.badge(this, badgeTxt, UiKit.RED));
            TextView openHint = UiKit.label(this, "  Open Fix ›", 12f, UiKit.NEON, true);
            openHint.setGravity(Gravity.END);
            top.addView(openHint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(top);

            TextView msgTv = UiKit.label(this, err.message.isEmpty() ? exactError : err.message, 12.5f, Color.parseColor("#FFE1E4"), false);
            msgTv.setPadding(0, ColorUtil.dp(this, 8), 0, 0);
            msgTv.setTextIsSelectable(true);
            card.addView(msgTv);

            if (err.hasLocation()) {
                TextView pathTv = UiKit.label(this, err.filePath, 10.5f, UiKit.TEXT_MUTED, false);
                pathTv.setPadding(0, ColorUtil.dp(this, 4), 0, 0);
                card.addView(pathTv);
            }
            body.addView(card);
        }

        // Selectable Exact Error Block (long-press select & copy any snippet)
        body.addView(UiKit.sectionLabel(this, "Exact Compiler Output (Long-Press to Select & Copy)"));
        LinearLayout rawCard = UiKit.makeCard(this, false);
        rawCard.setBackground(ColorUtil.roundRect(Color.parseColor("#040608"),
                ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.STROKE));
        TextView exactTv = new TextView(this);
        exactTv.setTypeface(Typeface.MONOSPACE);
        exactTv.setTextSize(Responsive.safeSp(this, 11f));
        exactTv.setTextColor(Color.parseColor("#FFB5BC"));
        exactTv.setTextIsSelectable(true);
        exactTv.setText(exactError.isEmpty() ? "No compiler error text captured." : exactError);
        rawCard.addView(exactTv);
        body.addView(rawCard);

        // Selectable Full Log
        if (!fullLog.isEmpty()) {
            body.addView(UiKit.sectionLabel(this, "Full Build Log (Selectable)"));
            LinearLayout logCard = UiKit.makeCard(this, false);
            logCard.setBackground(ColorUtil.roundRect(Color.parseColor("#030507"),
                    ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.STROKE));
            TextView logTv = new TextView(this);
            logTv.setTypeface(Typeface.MONOSPACE);
            logTv.setTextSize(Responsive.safeSp(this, 10.5f));
            logTv.setTextIsSelectable(true);
            logTv.setText(colorizeLog(fullLog));
            logCard.addView(logTv);
            body.addView(logCard);
        }

        // Bottom Actions
        LinearLayout bottomRow = UiKit.makeResponsivePair(this,
                UiKit.secondaryButton(this, "✎ Open Code", v -> {
                    if (!errors.isEmpty()) openErrorLine(errors.get(0));
                    else if (project != null) {
                        Intent ci = new Intent(this, CodeViewerActivity.class);
                        ci.putExtra("project_id", project.id);
                        startActivity(ci);
                    }
                }),
                UiKit.primaryButton(this, "✦ Auto-Fix & Rebuild", v -> {
                    if (project == null) { finish(); return; }
                    Intent bi = new Intent(this, BuildApkActivity.class);
                    bi.putExtra("project_id", project.id);
                    bi.putExtra("force_auto_fix", true);
                    startActivity(bi);
                    finish();
                }), 0.9f, 1.3f);
        body.addView(bottomRow);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void openErrorLine(BuildErrorParser.ParsedError err) {
        if (project == null) {
            Toast.makeText(this, "Open a project to edit code.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, CodeViewerActivity.class);
        i.putExtra("project_id", project.id);
        i.putExtra("error_file_path", err.filePath);
        i.putExtra("error_line", err.lineNumber);
        i.putExtra("error_message", err.message);
        startActivity(i);
    }

    private SpannableStringBuilder colorizeLog(String raw) {
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        for (String line : raw.split("\n", -1)) {
            int start = ssb.length();
            ssb.append(line).append('\n');
            int c = UiKit.TEXT_PRIMARY;
            if (line.contains("ERROR") || line.startsWith("✕")) c = UiKit.RED;
            else if (line.contains("WARN") || line.contains("✦")) c = UiKit.AMBER;
            else if (line.trim().startsWith("✓")) c = UiKit.NEON;
            else if (line.startsWith("[")) c = UiKit.CYAN;
            ssb.setSpan(new ForegroundColorSpan(c), start, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return ssb;
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
