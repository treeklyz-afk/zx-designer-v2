package com.zxdesigner.widget;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.List;

/**
 * Searchable browser for all 1,056+ Material 3 & Sketchware widgets inside zx-widgets-1000.aar.
 */
public final class WidgetPackPickerDialog {
    public interface OnPick {
        void onPicked(WidgetPackManager.PackWidget item);
    }

    private WidgetPackPickerDialog() {}

    public static void show(Context ctx, OnPick cb) {
        WidgetPackManager.PackCatalog cat = WidgetPackManager.load(ctx);
        Dialog dialog = new Dialog(ctx);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ColorUtil.roundRect(Color.parseColor("#0B0E14"), ColorUtil.dp(ctx, 18), ColorUtil.dp(ctx, 1), UiKit.STROKE));
        int p = ColorUtil.dp(ctx, 14);
        root.setPadding(p, p, p, p);

        root.addView(UiKit.label(ctx, "AAR Widget Library (" + cat.totalWidgets + "+)", 16f, Color.WHITE, true));
        root.addView(UiKit.label(ctx, "From zx-widgets-1000.aar • Tap any widget to place on canvas", 11.5f, UiKit.TEXT_SECONDARY, false));

        EditText search = UiKit.makeInput(ctx, "Search (banner, login, chart, M3, button...)", "", 0);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = ColorUtil.dp(ctx, 8);
        root.addView(search, slp);

        HorizontalScrollView gScroll = new HorizontalScrollView(ctx);
        gScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout gRow = new LinearLayout(ctx);
        gRow.setOrientation(LinearLayout.HORIZONTAL);
        gScroll.addView(gRow);
        root.addView(gScroll);

        ScrollView listScroll = new ScrollView(ctx);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(list);
        int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.52f);
        root.addView(listScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        root.addView(UiKit.secondaryButton(ctx, "Close", v -> dialog.dismiss()));

        final String[] activeGroup = {"All"};
        final Runnable[] renderList = new Runnable[1];
        final Runnable[] renderGroups = new Runnable[1];

        renderGroups[0] = () -> {
            gRow.removeAllViews();
            for (String g : WidgetPackManager.getGroups(ctx)) {
                boolean sel = g.equals(activeGroup[0]);
                TextView chip = UiKit.badge(ctx, g, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = ColorUtil.dp(ctx, 6);
                lp.bottomMargin = ColorUtil.dp(ctx, 6);
                chip.setOnClickListener(v -> {
                    activeGroup[0] = g;
                    renderGroups[0].run();
                    renderList[0].run();
                });
                gRow.addView(chip, lp);
            }
        };

        renderList[0] = () -> {
            list.removeAllViews();
            List<WidgetPackManager.PackWidget> found = WidgetPackManager.search(ctx, search.getText().toString(), activeGroup[0]);
            int max = Math.min(found.size(), 60);
            for (int i = 0; i < max; i++) {
                WidgetPackManager.PackWidget pw = found.get(i);
                int accent = ColorUtil.parseSafe(pw.accent, UiKit.NEON);
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(ctx, 11), ColorUtil.dp(ctx, 1), UiKit.STROKE));
                int rp = ColorUtil.dp(ctx, 10);
                row.setPadding(rp, rp, rp, rp);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = ColorUtil.dp(ctx, 6);
                row.setLayoutParams(rlp);

                TextView gl = new TextView(ctx);
                gl.setText(pw.glyph);
                gl.setGravity(Gravity.CENTER);
                gl.setTextSize(Responsive.safeSp(ctx, 14f));
                gl.setTypeface(Typeface.DEFAULT_BOLD);
                gl.setTextColor(accent);
                gl.setBackground(ColorUtil.roundRect(Color.argb(36, Color.red(accent), Color.green(accent), Color.blue(accent)), ColorUtil.dp(ctx, 9), 0, 0));
                row.addView(gl, new LinearLayout.LayoutParams(ColorUtil.dp(ctx, 38), ColorUtil.dp(ctx, 38)));

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(ColorUtil.dp(ctx, 10), 0, ColorUtil.dp(ctx, 6), 0);
                col.addView(UiKit.label(ctx, pw.name, 13f, Color.WHITE, true));
                col.addView(UiKit.label(ctx, pw.group + " • " + pw.type + " • " + pw.w + "×" + pw.h + "dp", 10.5f, UiKit.TEXT_SECONDARY, false));
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                row.addView(UiKit.badge(ctx, "+ ADD", UiKit.NEON));
                row.setOnClickListener(v -> {
                    if (cb != null) cb.onPicked(pw);
                    dialog.dismiss();
                });
                list.addView(row);
            }
            if (found.size() > max) {
                list.addView(UiKit.label(ctx, "Showing " + max + " of " + found.size() + " — type to filter", 11f, UiKit.TEXT_MUTED, false));
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { renderList[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        renderGroups[0].run();
        renderList[0].run();
        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            int w = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - ColorUtil.dp(ctx, 20), Responsive.maxContentWidthPx(ctx));
            dialog.getWindow().setLayout(w > 0 ? w : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();
    }
}
