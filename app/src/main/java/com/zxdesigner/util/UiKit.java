package com.zxdesigner.util;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.zxdesigner.R;

import java.io.File;

/**
 * Bold, modern dark-neon Material 3 UI toolkit for ZX Designer V2.4:
 * - Bigger, confident touch targets (48–54dp buttons, 50dp inputs, 18dp rounded cards)
 * - Crisp contrast, generous padding & clean typography hierarchy
 * - Safe Responsive.safeSp scaling so text looks bold without clipping on any phone/tablet
 */
public final class UiKit {
    private UiKit() {}

    public static final int BG = Color.parseColor("#040608");
    public static final int SURFACE = Color.parseColor("#0C1016");
    public static final int CARD = Color.parseColor("#111720");
    public static final int CARD_ALT = Color.parseColor("#18202C");
    public static final int STROKE = Color.parseColor("#2A3648");
    public static final int NEON = Color.parseColor("#00FF87");
    public static final int NEON_SOFT = Color.parseColor("#103324");
    public static final int NEON_DARK = Color.parseColor("#03150C");
    public static final int CYAN = Color.parseColor("#00E5FF");
    public static final int PURPLE = Color.parseColor("#A485FF");
    public static final int ORANGE = Color.parseColor("#FFAE42");
    public static final int RED = Color.parseColor("#FF636B");
    public static final int AMBER = Color.parseColor("#FFD740");
    public static final int TEXT_PRIMARY = Color.parseColor("#F7F9FC");
    public static final int TEXT_SECONDARY = Color.parseColor("#B0BCCC");
    public static final int TEXT_MUTED = Color.parseColor("#8695A8");

    public static LinearLayout makeRootVertical(Context ctx) {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        return root;
    }

    public static LinearLayout makeTopBar(Activity act, String title, String subtitle, String actionText, View.OnClickListener actionClick) {
        LinearLayout bar = new LinearLayout(act);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#070A0F"));
        int padH = ColorUtil.dp(act, 8);
        int padV = ColorUtil.dp(act, 10);
        bar.setPadding(padH, padV, ColorUtil.dp(act, 14), padV);
        bar.setMinimumHeight(ColorUtil.dp(act, 62));

        ImageButton back = new ImageButton(act);
        back.setImageResource(R.drawable.ic_back);
        back.setBackground(ColorUtil.roundRect(CARD, ColorUtil.dp(act, 12), ColorUtil.dp(act, 1), STROKE));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> act.finish());
        int touch = ColorUtil.dp(act, 44);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(touch, touch);
        bLp.leftMargin = ColorUtil.dp(act, 4);
        bar.addView(back, bLp);

        LinearLayout titles = new LinearLayout(act);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(ColorUtil.dp(act, 12), 0, ColorUtil.dp(act, 10), 0);

        TextView tvTitle = new TextView(act);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(Responsive.safeSp(act, 17.5f));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(act);
            tvSub.setText(subtitle);
            tvSub.setTextColor(TEXT_SECONDARY);
            tvSub.setTextSize(Responsive.safeSp(act, 12f));
            tvSub.setMaxLines(1);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            titles.addView(tvSub);
        }
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (actionText != null && actionClick != null) {
            TextView btn = new TextView(act);
            btn.setText(actionText);
            btn.setTextColor(NEON_DARK);
            btn.setTextSize(Responsive.safeSp(act, 12.5f));
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setMinHeight(ColorUtil.dp(act, 40));
            btn.setMaxLines(1);
            btn.setBackground(ColorUtil.roundRect(NEON, ColorUtil.dp(act, 12), 0, 0));
            btn.setPadding(ColorUtil.dp(act, 14), ColorUtil.dp(act, 8), ColorUtil.dp(act, 14), ColorUtil.dp(act, 8));
            btn.setOnClickListener(actionClick);
            bar.addView(btn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return bar;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(Color.parseColor("#1D2633"));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(ctx, 1)));
        return v;
    }

    public static LinearLayout makeCard(Context ctx, boolean highlight) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Responsive.isCompactPhone(ctx) ? ColorUtil.dp(ctx, 14) : ColorUtil.dp(ctx, 16);
        card.setPadding(pad, pad, pad, pad);
        if (highlight) {
            card.setBackground(ColorUtil.gradientRect(Color.parseColor("#0D2F20"), Color.parseColor("#0C1318"),
                    ColorUtil.dp(ctx, 18), ColorUtil.dp(ctx, 1), Color.parseColor("#7700FF87")));
        } else {
            card.setBackground(ColorUtil.roundRect(CARD, ColorUtil.dp(ctx, 18), ColorUtil.dp(ctx, 1), STROKE));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 12);
        card.setLayoutParams(lp);
        return card;
    }

    public static TextView iconBadge(Context ctx, String glyph, int color, int sizeDp) {
        TextView g = new TextView(ctx);
        g.setText(glyph);
        g.setGravity(Gravity.CENTER);
        g.setTextSize(Responsive.safeSp(ctx, sizeDp >= 46 ? 19f : 16f));
        g.setTypeface(Typeface.DEFAULT_BOLD);
        g.setTextColor(color);
        g.setBackground(ColorUtil.roundRect(
                Color.argb(42, Color.red(color), Color.green(color), Color.blue(color)),
                ColorUtil.dp(ctx, 14),
                ColorUtil.dp(ctx, 1),
                Color.argb(95, Color.red(color), Color.green(color), Color.blue(color))));
        g.setLayoutParams(new LinearLayout.LayoutParams(ColorUtil.dp(ctx, sizeDp), ColorUtil.dp(ctx, sizeDp)));
        return g;
    }

    public static TextView sectionLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text.toUpperCase());
        tv.setTextColor(TEXT_MUTED);
        tv.setTextSize(Responsive.safeSp(ctx, 11.5f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ColorUtil.dp(ctx, 14);
        lp.bottomMargin = ColorUtil.dp(ctx, 8);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static TextView primaryButton(Context ctx, String text, View.OnClickListener click) {
        TextView b = new TextView(ctx);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(Responsive.safeSp(ctx, 15f));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(NEON_DARK);
        b.setBackground(ColorUtil.gradientRect(Color.parseColor("#00FF87"), Color.parseColor("#00DC7A"),
                ColorUtil.dp(ctx, 14), 0, 0));
        b.setMinHeight(ColorUtil.dp(ctx, 52));
        b.setPadding(ColorUtil.dp(ctx, 18), ColorUtil.dp(ctx, 12), ColorUtil.dp(ctx, 18), ColorUtil.dp(ctx, 12));
        b.setClickable(true);
        b.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 10);
        b.setLayoutParams(lp);
        b.setOnClickListener(click);
        return b;
    }

    public static TextView secondaryButton(Context ctx, String text, View.OnClickListener click) {
        TextView b = new TextView(ctx);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(Responsive.safeSp(ctx, 14.5f));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(TEXT_PRIMARY);
        b.setBackground(ColorUtil.roundRect(CARD_ALT, ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 1), Color.parseColor("#3B4A60")));
        b.setMinHeight(ColorUtil.dp(ctx, 50));
        b.setPadding(ColorUtil.dp(ctx, 16), ColorUtil.dp(ctx, 12), ColorUtil.dp(ctx, 16), ColorUtil.dp(ctx, 12));
        b.setClickable(true);
        b.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 10);
        b.setLayoutParams(lp);
        b.setOnClickListener(click);
        return b;
    }

    /** Creates a 2-item row that automatically stacks vertically on narrow phones or large fonts. */
    public static LinearLayout makeResponsivePair(Context ctx, View left, View right, float leftWeight, float rightWeight) {
        LinearLayout row = new LinearLayout(ctx);
        boolean stack = Responsive.shouldStackButtons(ctx);
        row.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (stack) {
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp1.bottomMargin = ColorUtil.dp(ctx, 8);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            row.addView(left, lp1);
            row.addView(right, lp2);
        } else {
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, leftWeight);
            lp1.rightMargin = ColorUtil.dp(ctx, 8);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, rightWeight);
            row.addView(left, lp1);
            row.addView(right, lp2);
        }
        return row;
    }

    public static TextView badge(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(Responsive.safeSp(ctx, 11f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(ColorUtil.dp(ctx, 28));
        tv.setBackground(ColorUtil.roundRect(Color.argb(46, Color.red(color), Color.green(color), Color.blue(color)),
                ColorUtil.dp(ctx, 10), ColorUtil.dp(ctx, 1), Color.argb(140, Color.red(color), Color.green(color), Color.blue(color))));
        tv.setPadding(ColorUtil.dp(ctx, 11), ColorUtil.dp(ctx, 5), ColorUtil.dp(ctx, 11), ColorUtil.dp(ctx, 5));
        return tv;
    }

    public static EditText makeInput(Context ctx, String hint, String initialValue, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        if (initialValue != null) et.setText(initialValue);
        et.setHintTextColor(TEXT_MUTED);
        et.setTextColor(TEXT_PRIMARY);
        et.setTextSize(Responsive.safeSp(ctx, 14.5f));
        et.setMinHeight(ColorUtil.dp(ctx, 52));
        et.setInputType(inputType == 0 ? InputType.TYPE_CLASS_TEXT : inputType);
        et.setBackground(ColorUtil.roundRect(Color.parseColor("#0A0F15"), ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 1), STROKE));
        int p = ColorUtil.dp(ctx, 14);
        et.setPadding(p, ColorUtil.dp(ctx, 12), p, ColorUtil.dp(ctx, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 10);
        et.setLayoutParams(lp);
        return et;
    }

    public static TextView label(Context ctx, String text, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(Responsive.safeSp(ctx, sizeSp));
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    public static void copyToClipboard(Context ctx, String label, String text) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            Toast.makeText(ctx, label + " copied!", Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareFile(Context ctx, File file, String mime, String chooserTitle) {
        try {
            Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(mime);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(i, chooserTitle));
        } catch (Exception e) {
            Toast.makeText(ctx, "Share failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public static void installApk(Context ctx, File apkFile) {
        try {
            Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", apkFile);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(ctx, "Install prompt failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
