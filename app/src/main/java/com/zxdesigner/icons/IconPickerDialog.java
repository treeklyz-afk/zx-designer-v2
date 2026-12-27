package com.zxdesigner.icons;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.List;

/**
 * Searchable visual picker dialog for all 1,200+ bundled icons in icon.pack.zip.
 */
public final class IconPickerDialog {
    public interface OnIconSelected {
        void onSelected(IconPackManager.IconItem item, String vectorXml);
    }

    private IconPickerDialog() {}

    public static void show(Context ctx, OnIconSelected cb) {
        IconPackManager mgr = new IconPackManager(ctx);
        Dialog dialog = new Dialog(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ColorUtil.roundRect(Color.parseColor("#0B0E14"), ColorUtil.dp(ctx, 18), ColorUtil.dp(ctx, 1), UiKit.STROKE));
        int p = ColorUtil.dp(ctx, 14);
        root.setPadding(p, p, p, p);

        int total = mgr.loadManifest().totalIcons;
        root.addView(UiKit.label(ctx, "Icon Pack (" + total + " icons)", 16f, Color.WHITE, true));
        root.addView(UiKit.label(ctx, "Search & tap any icon to use in your project", 11.5f, UiKit.TEXT_SECONDARY, false));

        EditText search = UiKit.makeInput(ctx, "Search icons (home, cart, star, bolt...)", "", 0);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = ColorUtil.dp(ctx, 10);
        root.addView(search, slp);

        HorizontalScrollView catScroll = new HorizontalScrollView(ctx);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = new LinearLayout(ctx);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(catRow);
        root.addView(catScroll);

        ScrollView gridScroll = new ScrollView(ctx);
        GridLayout grid = new GridLayout(ctx);
        grid.setColumnCount(4);
        gridScroll.addView(grid);
        int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.52f);
        root.addView(gridScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        TextView closeBtn = UiKit.secondaryButton(ctx, "Close", v -> dialog.dismiss());
        root.addView(closeBtn);

        final String[] activeCat = {"All"};
        final Runnable[] renderGrid = new Runnable[1];

        Runnable renderCats = () -> {
            catRow.removeAllViews();
            for (String cat : mgr.getCategories()) {
                boolean sel = cat.equals(activeCat[0]);
                TextView tv = UiKit.badge(ctx, cat, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = ColorUtil.dp(ctx, 6);
                lp.bottomMargin = ColorUtil.dp(ctx, 6);
                tv.setOnClickListener(v -> {
                    activeCat[0] = cat;
                    renderGrid[0].run();
                });
                catRow.addView(tv, lp);
            }
        };

        renderGrid[0] = () -> {
            grid.removeAllViews();
            List<IconPackManager.IconItem> list = mgr.search(search.getText().toString(), activeCat[0]);
            int showCount = Math.min(list.size(), 80); // keep scroll snappy on low-RAM phones
            int cellSize = Math.max(ColorUtil.dp(ctx, 64), (ctx.getResources().getDisplayMetrics().widthPixels - ColorUtil.dp(ctx, 88)) / 4);
            for (int i = 0; i < showCount; i++) {
                IconPackManager.IconItem item = list.get(i);
                LinearLayout cell = new LinearLayout(ctx);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(ctx, 10), ColorUtil.dp(ctx, 1), UiKit.STROKE));
                cell.setPadding(ColorUtil.dp(ctx, 4), ColorUtil.dp(ctx, 8), ColorUtil.dp(ctx, 4), ColorUtil.dp(ctx, 6));

                ImageView iv = new ImageView(ctx);
                iv.setImageBitmap(mgr.renderBitmap(item.file, ColorUtil.dp(ctx, 26), UiKit.NEON));
                cell.addView(iv, new LinearLayout.LayoutParams(ColorUtil.dp(ctx, 26), ColorUtil.dp(ctx, 26)));

                TextView lbl = UiKit.label(ctx, item.name, 9.5f, UiKit.TEXT_SECONDARY, false);
                lbl.setMaxLines(1);
                lbl.setGravity(Gravity.CENTER);
                lbl.setPadding(0, ColorUtil.dp(ctx, 3), 0, 0);
                cell.addView(lbl);

                cell.setOnClickListener(v -> {
                    String xml = mgr.toVectorDrawableXml(item.file, "#00FF87");
                    if (cb != null) cb.onSelected(item, xml);
                    dialog.dismiss();
                });

                GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
                glp.width = cellSize;
                glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                glp.setMargins(ColorUtil.dp(ctx, 3), ColorUtil.dp(ctx, 3), ColorUtil.dp(ctx, 3), ColorUtil.dp(ctx, 3));
                grid.addView(cell, glp);
            }
            if (list.size() > showCount) {
                TextView more = UiKit.label(ctx, "Showing " + showCount + " of " + list.size() + " — type to filter", 11f, UiKit.TEXT_MUTED, false);
                more.setPadding(ColorUtil.dp(ctx, 6), ColorUtil.dp(ctx, 8), 0, 0);
                GridLayout.LayoutParams mlp = new GridLayout.LayoutParams();
                mlp.columnSpec = GridLayout.spec(0, 4);
                grid.addView(more, mlp);
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderGrid[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        renderCats.run();
        renderGrid[0].run();
        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            int w = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - ColorUtil.dp(ctx, 24), Responsive.maxContentWidthPx(ctx));
            dialog.getWindow().setLayout(w > 0 ? w : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();
    }
}
