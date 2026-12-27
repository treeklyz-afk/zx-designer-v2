package com.zxdesigner.theme;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.backend.BackendManagerActivity;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxAssetSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.io.File;

/**
 * Screen 6 — Background & Theme Editor with 4 tabs:
 * 1. Background  2. Colors  3. Animation  4. Typography
 * Supports both global project theme and per-screen overrides.
 */
public class ThemeEditorActivity extends BaseZxActivity {
    private ZxProject project;
    private ZxThemeSpec activeTheme;
    private String selectedActivityId = ""; // empty = Global
    private boolean wizardMode = false;
    private int currentTab = 0;

    private FrameLayout livePreviewBox;
    private LinearLayout tabContent;
    private TextView[] tabButtons = new TextView[4];

    private final ActivityResultLauncher<String> bgPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && project != null) {
                    String path = ZxApplication.get().projects().importUriToProjectAssets(
                            project.id, uri, "bg_image.png", ZxAssetSpec.TYPE_BACKGROUND);
                    if (!path.isEmpty()) {
                        activeTheme.backgroundType = "IMAGE";
                        activeTheme.backgroundImagePath = path;
                        save();
                        renderPreview();
                        renderTab();
                        Toast.makeText(this, "Background image set!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        wizardMode = getIntent().getBooleanExtra("wizard_mode", false);
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        activeTheme = project.globalTheme;

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Background & Theme",
                wizardMode ? "Step 2 of 4 • Visual Style" : project.appName,
                wizardMode ? "Next →" : "Save", v -> {
                    save();
                    if (wizardMode) {
                        Intent i = new Intent(this, BackendManagerActivity.class);
                        i.putExtra("project_id", project.id);
                        i.putExtra("wizard_mode", true);
                        startActivity(i);
                    } else {
                        Toast.makeText(this, "Theme saved!", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        body.setPadding(p, p, p, p);

        // Live preview card
        livePreviewBox = new FrameLayout(this);
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 118));
        pvLp.bottomMargin = ColorUtil.dp(this, 12);
        body.addView(livePreviewBox, pvLp);

        // Scope selector: Global vs Individual screen
        LinearLayout scopeRow = new LinearLayout(this);
        scopeRow.setOrientation(LinearLayout.HORIZONTAL);
        scopeRow.setPadding(0, 0, 0, ColorUtil.dp(this, 10));
        TextView globalChip = makeSmallChip("Global Theme", true);
        globalChip.setOnClickListener(v -> {
            selectedActivityId = "";
            activeTheme = project.globalTheme;
            renderPreview();
            renderTab();
        });
        scopeRow.addView(globalChip);
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled) continue;
            TextView c = makeSmallChip(a.displayTitle, false);
            c.setOnClickListener(v -> {
                selectedActivityId = a.id;
                a.useCustomTheme = true;
                activeTheme = a.themeOverride;
                renderPreview();
                renderTab();
                Toast.makeText(this, "Editing theme for " + a.displayTitle, Toast.LENGTH_SHORT).show();
            });
            scopeRow.addView(c);
        }
        android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.addView(scopeRow);
        body.addView(hsv);

        // 4 Tabs
        String[] labels = new String[]{"Background", "Colors", "Animation", "Typography"};
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        int tp = ColorUtil.dp(this, 4);
        tabBar.setPadding(tp, tp, tp, tp);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tb = new TextView(this);
            tb.setText(labels[i]);
            tb.setGravity(Gravity.CENTER);
            tb.setTextSize(12f);
            tb.setTypeface(Typeface.DEFAULT_BOLD);
            tb.setOnClickListener(v -> { currentTab = idx; updateTabs(); renderTab(); });
            tabButtons[i] = tb;
            tabBar.addView(tb, new LinearLayout.LayoutParams(0, ColorUtil.dp(this, 36), 1f));
        }
        body.addView(tabBar);

        tabContent = new LinearLayout(this);
        tabContent.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tcLp.topMargin = ColorUtil.dp(this, 14);
        body.addView(tabContent, tcLp);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        updateTabs();
        renderPreview();
        renderTab();
    }

    private void updateTabs() {
        for (int i = 0; i < 4; i++) {
            boolean sel = i == currentTab;
            tabButtons[i].setBackground(sel ? ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 8), 0, 0) : null);
            tabButtons[i].setTextColor(sel ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
        }
    }

    private void renderPreview() {
        livePreviewBox.removeAllViews();
        int primary = ColorUtil.parseSafe(activeTheme.primaryColor, UiKit.NEON);
        int card = ColorUtil.parseSafe(activeTheme.cardColor, UiKit.CARD);
        int text = ColorUtil.parseSafe(activeTheme.textColor, Color.WHITE);

        if ("GRADIENT".equals(activeTheme.backgroundType)) {
            livePreviewBox.setBackground(ColorUtil.gradientRect(
                    ColorUtil.parseSafe(activeTheme.gradientStart, UiKit.BG),
                    ColorUtil.parseSafe(activeTheme.gradientEnd, Color.parseColor("#0D2B1D")),
                    ColorUtil.dp(this, 16), ColorUtil.dp(this, 1), UiKit.STROKE));
        } else {
            livePreviewBox.setBackground(ColorUtil.roundRect(
                    ColorUtil.parseSafe(activeTheme.backgroundColor, UiKit.BG),
                    ColorUtil.dp(this, 16), ColorUtil.dp(this, 1), UiKit.STROKE));
        }

        if ("IMAGE".equals(activeTheme.backgroundType) && !activeTheme.backgroundImagePath.isEmpty()
                && new File(activeTheme.backgroundImagePath).exists()) {
            ImageView iv = new ImageView(this);
            Bitmap bm = BitmapFactory.decodeFile(activeTheme.backgroundImagePath);
            if (bm != null) iv.setImageBitmap(bm);
            iv.setScaleType("FIT_CENTER".equals(activeTheme.imageFit) ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            iv.setAlpha(activeTheme.backgroundOpacity);
            livePreviewBox.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        int pad = ColorUtil.dp(this, 14);
        inner.setPadding(pad, pad, pad, pad);
        inner.setBackground(ColorUtil.roundRect(Color.argb(180, Color.red(card), Color.green(card), Color.blue(card)), ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));

        TextView head = new TextView(this);
        head.setText(selectedActivityId.isEmpty() ? "Global Theme Preview" : "Screen Theme Override");
        head.setTextColor(text);
        head.setTextSize(15f * activeTheme.fontScale);
        head.setTypeface(Typeface.create(activeTheme.fontFamily, "BOLD".equals(activeTheme.fontWeight) ? Typeface.BOLD : Typeface.NORMAL));
        inner.addView(head);

        TextView pill = new TextView(this);
        pill.setText("Anim: " + activeTheme.transitionAnimation + " • Particles: " + activeTheme.particleEffect);
        pill.setTextColor(UiKit.TEXT_SECONDARY);
        pill.setTextSize(11.5f);
        pill.setPadding(0, ColorUtil.dp(this, 2), 0, ColorUtil.dp(this, 8));
        inner.addView(pill);

        TextView sampleBtn = new TextView(this);
        sampleBtn.setText("Sample Button");
        sampleBtn.setTextColor(UiKit.NEON_DARK);
        sampleBtn.setTextSize(12f);
        sampleBtn.setTypeface(Typeface.DEFAULT_BOLD);
        sampleBtn.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(activeTheme.buttonColor, primary), ColorUtil.dp(this, 8), 0, 0));
        sampleBtn.setPadding(ColorUtil.dp(this, 12), ColorUtil.dp(this, 6), ColorUtil.dp(this, 12), ColorUtil.dp(this, 6));
        inner.addView(sampleBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.leftMargin = ColorUtil.dp(this, 16);
        lp.rightMargin = ColorUtil.dp(this, 16);
        livePreviewBox.addView(inner, lp);
    }

    private void renderTab() {
        tabContent.removeAllViews();
        if (currentTab == 0) renderBackgroundTab();
        else if (currentTab == 1) renderColorsTab();
        else if (currentTab == 2) renderAnimationTab();
        else renderTypographyTab();
    }

    private void renderBackgroundTab() {
        LinearLayout card = UiKit.makeCard(this, false);
        card.addView(UiKit.label(this, "Background Mode", 14.5f, Color.WHITE, true));
        addChoiceRow(card, new String[]{"SOLID", "GRADIENT", "IMAGE"}, activeTheme.backgroundType, val -> {
            activeTheme.backgroundType = val;
            save(); renderPreview(); renderTab();
        });
        card.addView(UiKit.primaryButton(this, "Pick Gallery Background Image", v -> bgPicker.launch("image/*")));

        card.addView(UiKit.sectionLabel(this, "Image Fit"));
        addChoiceRow(card, new String[]{"CENTER_CROP", "FIT_CENTER", "FIT_XY"}, activeTheme.imageFit, val -> {
            activeTheme.imageFit = val; save(); renderPreview();
        });

        card.addView(UiKit.sectionLabel(this, "Blur Radius: " + (int) activeTheme.blurRadius));
        SeekBar blur = new SeekBar(this);
        blur.setMax(25);
        blur.setProgress((int) activeTheme.blurRadius);
        blur.setOnSeekBarChangeListener(simpleSeek(p -> { activeTheme.blurRadius = p; save(); renderPreview(); }));
        card.addView(blur);

        card.addView(UiKit.sectionLabel(this, "Opacity: " + (int) (activeTheme.backgroundOpacity * 100) + "%"));
        SeekBar op = new SeekBar(this);
        op.setMax(100);
        op.setProgress((int) (activeTheme.backgroundOpacity * 100));
        op.setOnSeekBarChangeListener(simpleSeek(p -> { activeTheme.backgroundOpacity = Math.max(0.1f, p / 100f); save(); renderPreview(); }));
        card.addView(op);

        tabContent.addView(card);
    }

    private void renderColorsTab() {
        LinearLayout card = UiKit.makeCard(this, false);
        card.addView(UiKit.label(this, "Quick Accent Presets", 14.5f, Color.WHITE, true));
        String[] presets = new String[]{"#00FF87", "#7C4DFF", "#448AFF", "#00E5FF", "#FF9100", "#FF5252"};
        LinearLayout sw = new LinearLayout(this);
        sw.setOrientation(LinearLayout.HORIZONTAL);
        sw.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 10));
        for (String hex : presets) {
            View dot = new View(this);
            dot.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(hex, UiKit.NEON), ColorUtil.dp(this, 18), ColorUtil.dp(this, 2), Color.WHITE & 0x44FFFFFF));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ColorUtil.dp(this, 36), ColorUtil.dp(this, 36));
            dlp.rightMargin = ColorUtil.dp(this, 10);
            dot.setOnClickListener(v -> {
                activeTheme.primaryColor = hex;
                activeTheme.buttonColor = hex;
                save(); renderPreview(); renderTab();
            });
            sw.addView(dot, dlp);
        }
        card.addView(sw);

        addHexRow(card, "Primary Color", activeTheme.primaryColor, val -> activeTheme.primaryColor = val);
        addHexRow(card, "Secondary Color", activeTheme.secondaryColor, val -> activeTheme.secondaryColor = val);
        addHexRow(card, "Accent Color", activeTheme.accentColor, val -> activeTheme.accentColor = val);
        addHexRow(card, "Text Color", activeTheme.textColor, val -> activeTheme.textColor = val);
        addHexRow(card, "Button Color", activeTheme.buttonColor, val -> activeTheme.buttonColor = val);
        addHexRow(card, "Card Color", activeTheme.cardColor, val -> activeTheme.cardColor = val);
        tabContent.addView(card);
    }

    private void renderAnimationTab() {
        LinearLayout card = UiKit.makeCard(this, false);
        card.addView(UiKit.label(this, "Screen Transition", 14.5f, Color.WHITE, true));
        addChoiceRow(card, new String[]{"FADE", "SLIDE", "SCALE", "ZOOM", "NONE"}, activeTheme.transitionAnimation, val -> {
            activeTheme.transitionAnimation = val; save(); renderPreview(); renderTab();
        });

        card.addView(UiKit.sectionLabel(this, "Particle Effects"));
        addChoiceRow(card, new String[]{"NONE", "NEON_DOTS", "MATRIX_GRID", "GLOW_ORBS"}, activeTheme.particleEffect, val -> {
            activeTheme.particleEffect = val; save(); renderPreview(); renderTab();
        });

        card.addView(UiKit.sectionLabel(this, "Duration: " + activeTheme.animationDurationMs + " ms"));
        SeekBar dur = new SeekBar(this);
        dur.setMax(900);
        dur.setProgress(activeTheme.animationDurationMs);
        dur.setOnSeekBarChangeListener(simpleSeek(p -> { activeTheme.animationDurationMs = Math.max(100, p); save(); renderPreview(); }));
        card.addView(dur);
        tabContent.addView(card);
    }

    private void renderTypographyTab() {
        LinearLayout card = UiKit.makeCard(this, false);
        card.addView(UiKit.label(this, "Font Family", 14.5f, Color.WHITE, true));
        addChoiceRow(card, new String[]{"sans-serif", "sans-serif-medium", "monospace", "serif"}, activeTheme.fontFamily, val -> {
            activeTheme.fontFamily = val; save(); renderPreview(); renderTab();
        });

        card.addView(UiKit.sectionLabel(this, "Font Weight"));
        addChoiceRow(card, new String[]{"NORMAL", "MEDIUM", "BOLD"}, activeTheme.fontWeight, val -> {
            activeTheme.fontWeight = val; save(); renderPreview(); renderTab();
        });

        card.addView(UiKit.sectionLabel(this, "Font Scale: " + String.format("%.2fx", activeTheme.fontScale)));
        SeekBar sc = new SeekBar(this);
        sc.setMax(60);
        sc.setProgress((int) ((activeTheme.fontScale - 0.8f) * 100));
        sc.setOnSeekBarChangeListener(simpleSeek(p -> { activeTheme.fontScale = 0.8f + (p / 100f); save(); renderPreview(); }));
        card.addView(sc);
        tabContent.addView(card);
    }

    private interface StringConsumer { void accept(String s); }
    private interface IntConsumer { void accept(int v); }

    private void addHexRow(LinearLayout parent, String label, String current, StringConsumer onApply) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 6));

        View swatch = new View(this);
        swatch.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(current, UiKit.NEON), ColorUtil.dp(this, 8), ColorUtil.dp(this, 1), UiKit.STROKE));
        row.addView(swatch, new LinearLayout.LayoutParams(ColorUtil.dp(this, 30), ColorUtil.dp(this, 30)));

        TextView lbl = UiKit.label(this, label, 13f, UiKit.TEXT_PRIMARY, false);
        lbl.setPadding(ColorUtil.dp(this, 10), 0, 0, 0);
        row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText hex = UiKit.makeInput(this, "#00FF87", current, 0);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ColorUtil.dp(this, 106), ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = 0;
        hlp.rightMargin = ColorUtil.dp(this, 6);
        row.addView(hex, hlp);

        TextView set = UiKit.badge(this, "SET", UiKit.NEON);
        set.setOnClickListener(v -> {
            String val = hex.getText().toString().trim();
            if (!ColorUtil.isValidHex(val)) {
                Toast.makeText(this, "Enter valid HEX (e.g. #00FF87)", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!val.startsWith("#")) val = "#" + val;
            onApply.accept(val);
            swatch.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(val, UiKit.NEON), ColorUtil.dp(this, 8), ColorUtil.dp(this, 1), UiKit.STROKE));
            save();
            renderPreview();
        });
        row.addView(set);
        parent.addView(row);
    }

    private void addChoiceRow(LinearLayout parent, String[] options, String selected, StringConsumer onSelect) {
        android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 10));
        for (String opt : options) {
            TextView c = makeSmallChip(opt, opt.equalsIgnoreCase(selected));
            c.setOnClickListener(v -> onSelect.accept(opt));
            row.addView(c);
        }
        hsv.addView(row);
        parent.addView(hsv);
    }

    private TextView makeSmallChip(String text, boolean sel) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
        tv.setBackground(ColorUtil.roundRect(sel ? UiKit.NEON_SOFT : UiKit.CARD_ALT, ColorUtil.dp(this, 9), ColorUtil.dp(this, 1), sel ? UiKit.NEON : UiKit.STROKE));
        tv.setPadding(ColorUtil.dp(this, 12), ColorUtil.dp(this, 7), ColorUtil.dp(this, 12), ColorUtil.dp(this, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = ColorUtil.dp(this, 8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private SeekBar.OnSeekBarChangeListener simpleSeek(IntConsumer cb) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) cb.accept(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        };
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
    }
}
