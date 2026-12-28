package com.zxdesigner.util;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Visual dark-neon Material 3 Color Picker Dialog with:
 * - 20 curated preset swatches
 * - Live R / G / B SeekBar sliders
 * - Direct HEX editor synced both ways
 */
public final class ColorPickerDialog {
    public interface OnColorSelected {
        void onPick(String hex);
    }

    private static final String[] PRESETS = new String[]{
            "#00FF87", "#00E5FF", "#448AFF", "#9C7BFF", "#FF5252",
            "#FF9100", "#FFD740", "#00C853", "#F50057", "#1DE9B6",
            "#FFFFFF", "#B0BCCC", "#8695A8", "#2A3648", "#18202C",
            "#111720", "#0C1016", "#040608", "#0D2F20", "#2A1215"
    };

    private ColorPickerDialog() {}

    public static void show(Context ctx, String title, String initialHex, OnColorSelected cb) {
        final int[] rgb = new int[3];
        int parsed = ColorUtil.parseSafe(initialHex, UiKit.NEON);
        rgb[0] = Color.red(parsed);
        rgb[1] = Color.green(parsed);
        rgb[2] = Color.blue(parsed);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = ColorUtil.dp(ctx, 18);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.parseColor("#0D1219"));

        // Live preview banner
        TextView preview = new TextView(ctx);
        preview.setGravity(Gravity.CENTER);
        preview.setTextSize(Responsive.safeSp(ctx, 15f));
        preview.setTypeface(Typeface.DEFAULT_BOLD);
        preview.setMinimumHeight(ColorUtil.dp(ctx, 56));
        root.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(ctx, 56)));

        EditText hexEt = UiKit.makeInput(ctx, "#00FF87", toHex(rgb), 0);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = ColorUtil.dp(ctx, 12);
        root.addView(hexEt, hlp);

        SeekBar rBar = makeBar(ctx, rgb[0], Color.parseColor("#FF5252"));
        SeekBar gBar = makeBar(ctx, rgb[1], Color.parseColor("#00FF87"));
        SeekBar bBar = makeBar(ctx, rgb[2], Color.parseColor("#448AFF"));

        root.addView(sliderRow(ctx, "R", rBar));
        root.addView(sliderRow(ctx, "G", gBar));
        root.addView(sliderRow(ctx, "B", bBar));

        final boolean[] updating = new boolean[]{false};
        Runnable syncPreview = () -> {
            int col = Color.rgb(rgb[0], rgb[1], rgb[2]);
            preview.setBackground(ColorUtil.roundRect(col, ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 1), UiKit.STROKE));
            double luma = 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2];
            preview.setTextColor(luma > 140 ? Color.BLACK : Color.WHITE);
            String hx = toHex(rgb);
            preview.setText(hx);
            if (!updating[0]) {
                updating[0] = true;
                hexEt.setText(hx);
                hexEt.setSelection(hx.length());
                rBar.setProgress(rgb[0]);
                gBar.setProgress(rgb[1]);
                bBar.setProgress(rgb[2]);
                updating[0] = false;
            }
        };

        SeekBar.OnSeekBarChangeListener sbl = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser || updating[0]) return;
                rgb[0] = rBar.getProgress();
                rgb[1] = gBar.getProgress();
                rgb[2] = bBar.getProgress();
                syncPreview.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        };
        rBar.setOnSeekBarChangeListener(sbl);
        gBar.setOnSeekBarChangeListener(sbl);
        bBar.setOnSeekBarChangeListener(sbl);

        hexEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (updating[0]) return;
                String v = s.toString().trim();
                if (ColorUtil.isValidHex(v)) {
                    int c = ColorUtil.parseSafe(v, UiKit.NEON);
                    rgb[0] = Color.red(c);
                    rgb[1] = Color.green(c);
                    rgb[2] = Color.blue(c);
                    updating[0] = true;
                    rBar.setProgress(rgb[0]);
                    gBar.setProgress(rgb[1]);
                    bBar.setProgress(rgb[2]);
                    preview.setBackground(ColorUtil.roundRect(c, ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 1), UiKit.STROKE));
                    double luma = 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2];
                    preview.setTextColor(luma > 140 ? Color.BLACK : Color.WHITE);
                    preview.setText(toHex(rgb));
                    updating[0] = false;
                }
            }
        });

        root.addView(UiKit.sectionLabel(ctx, "Presets"));
        GridLayout grid = new GridLayout(ctx);
        grid.setColumnCount(5);
        int swSize = ColorUtil.dp(ctx, 42);
        int m = ColorUtil.dp(ctx, 5);
        for (String pHex : PRESETS) {
            View sw = new View(ctx);
            int pCol = Color.parseColor(pHex);
            sw.setBackground(ColorUtil.roundRect(pCol, ColorUtil.dp(ctx, 10), ColorUtil.dp(ctx, 1), Color.parseColor("#3B4A60")));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = swSize;
            glp.height = swSize;
            glp.setMargins(m, m, m, m);
            sw.setOnClickListener(v -> {
                rgb[0] = Color.red(pCol);
                rgb[1] = Color.green(pCol);
                rgb[2] = Color.blue(pCol);
                syncPreview.run();
            });
            grid.addView(sw, glp);
        }
        root.addView(grid);

        syncPreview.run();

        new AlertDialog.Builder(ctx)
                .setTitle(title != null ? title : "Pick Color")
                .setView(root)
                .setPositiveButton("Use Color", (d, w) -> {
                    if (cb != null) cb.onPick(toHex(rgb));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static SeekBar makeBar(Context ctx, int initial, int tint) {
        SeekBar bar = new SeekBar(ctx);
        bar.setMax(255);
        bar.setProgress(initial);
        bar.getProgressDrawable().setColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_IN);
        bar.getThumb().setColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_IN);
        return bar;
    }

    private static LinearLayout sliderRow(Context ctx, String label, SeekBar bar) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ColorUtil.dp(ctx, 4), 0, ColorUtil.dp(ctx, 4));
        TextView tv = UiKit.label(ctx, label, 13f, UiKit.TEXT_SECONDARY, true);
        tv.setMinimumWidth(ColorUtil.dp(ctx, 22));
        row.addView(tv);
        row.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private static String toHex(int[] rgb) {
        return String.format("#%02X%02X%02X", rgb[0], rgb[1], rgb[2]);
    }
}
