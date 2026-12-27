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
 * Shared dark-neon Material 3 UI building blocks engineered for full mobile friendliness:
 * - >= 48dp touch targets
 * - wrap_content / minHeight so text never clips at large system font scales
 * - high-contrast accessible palette
 * - responsive horizontal-to-vertical stacking on compact phones / large fonts
 */
public final class UiKit {
    private UiKit() {}

    public static final int BG = Color.parseColor("#050709");
    public static final int SURFACE = Color.parseColor("#0D1015");
    public static final int CARD = Color.parseColor("#12161D");
    public static final int CARD_ALT = Color.parseColor("#171C25");
    public static final int STROKE = Color.parseColor("#273140");
    public static final int NEON = Color.parseColor("#00FF87");
    public static final int NEON_SOFT = Color.parseColor("#143123");
    public static final int NEON_DARK = Color.parseColor("#04140B");
    public static final int CYAN = Color.parseColor("#00E5FF");
    public static final int PURPLE = Color.parseColor("#9C7BFF");
    public static final int ORANGE = Color.parseColor("#FFAB40");
    public static final int RED = Color.parseColor("#FF6B6B");
    public static final int AMBER = Color.parseColor("#FFD740");
    public static final int TEXT_PRIMARY = Color.parseColor("#F5F7FA");
    public static final int TEXT_SECONDARY = Color.parseColor("#AAB5C4");
    public static final int TEXT_MUTED = Color.parseColor("#8390A2");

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
        bar.setBackgroundColor(Color.parseColor("#080B0F"));
        int padH = ColorUtil.dp(act, 8);
        int padV = ColorUtil.dp(act, 10);
        bar.setPadding(padH, padV, ColorUtil.dp(act, 12), padV);
        bar.setMinimumHeight(ColorUtil.dp(act, 56));

        ImageButton back = new ImageButton(act);
        back.setImageResource(R.drawable.ic_back);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setContentDescription("Back");
        back.setOnClickListener(v -> act.finish());
        int touch = Responsive.touchTargetPx(act);
        bar.addView(back, new LinearLayout.LayoutParams(touch, touch));

        LinearLayout titles = new LinearLayout(act);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(ColorUtil.dp(act, 6), 0, ColorUtil.dp(act, 8), 0);

        TextView tvTitle = new TextView(act);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(Responsive.safeSp(act, 16f));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(act);
            tvSub.setText(subtitle);
            tvSub.setTextColor(TEXT_SECONDARY);
            tvSub.setTextSize(Responsive.safeSp(act, 11.5f));
            tvSub.setMaxLines(1);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            titles.addView(tvSub);
        }
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (actionText != null && actionClick != null) {
            TextView btn = new TextView(act);
            btn.setText(actionText);
            btn.setTextColor(NEON_DARK);
            btn.setTextSize(Responsive.safeSp(act, 12f));
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setMinHeight(ColorUtil.dp(act, 36));
            btn.setMaxLines(1);
            btn.setBackground(ColorUtil.roundRect(NEON, ColorUtil.dp(act, 10), 0, 0));
            btn.setPadding(ColorUtil.dp(act, 12), ColorUtil.dp(act, 7), ColorUtil.dp(act, 12), ColorUtil.dp(act, 7));
            btn.setOnClickListener(actionClick);
            bar.addView(btn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return bar;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(STROKE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(ctx, 1)));
        return v;
    }

    public static LinearLayout makeCard(Context ctx, boolean highlight) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Responsive.isCompactPhone(ctx) ? ColorUtil.dp(ctx, 12) : ColorUtil.dp(ctx, 14);
        card.setPadding(pad, pad, pad, pad);
        if (highlight) {
            card.setBackground(ColorUtil.gradientRect(Color.parseColor("#0E291C"), Color.parseColor("#0B1115"),
                    ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 1), Color.parseColor("#6600FF87")));
        } else {
            card.setBackground(ColorUtil.roundRect(CARD, ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 1), STROKE));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 10);
        card.setLayoutParams(lp);
        return card;
    }

    public static TextView sectionLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text.toUpperCase());
        tv.setTextColor(TEXT_MUTED);
        tv.setTextSize(Responsive.safeSp(ctx, 10.5f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ColorUtil.dp(ctx, 10);
        lp.bottomMargin = ColorUtil.dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static TextView primaryButton(Context ctx, String text, View.OnClickListener click) {
        TextView b = new TextView(ctx);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(Responsive.safeSp(ctx, 13.5f));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(NEON_DARK);
        b.setBackground(ColorUtil.roundRect(NEON, ColorUtil.dp(ctx, 12), 0, 0));
        b.setMinHeight(ColorUtil.dp(ctx, 44));
        b.setPadding(ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 10), ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 10));
        b.setClickable(true);
        b.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 8);
        b.setLayoutParams(lp);
        b.setOnClickListener(click);
        return b;
    }

    public static TextView secondaryButton(Context ctx, String text, View.OnClickListener click) {
        TextView b = new TextView(ctx);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(Responsive.safeSp(ctx, 13f));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(TEXT_PRIMARY);
        b.setBackground(ColorUtil.roundRect(CARD_ALT, ColorUtil.dp(ctx, 12), ColorUtil.dp(ctx, 1), Color.parseColor("#384558")));
        b.setMinHeight(ColorUtil.dp(ctx, 44));
        b.setPadding(ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 10), ColorUtil.dp(ctx, 14), ColorUtil.dp(ctx, 10));
        b.setClickable(true);
        b.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 8);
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
        tv.setTextSize(Responsive.safeSp(ctx, 10.5f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(ColorUtil.dp(ctx, 26));
        tv.setBackground(ColorUtil.roundRect(Color.argb(42, Color.red(color), Color.green(color), Color.blue(color)),
                ColorUtil.dp(ctx, 8), ColorUtil.dp(ctx, 1), Color.argb(128, Color.red(color), Color.green(color), Color.blue(color))));
        tv.setPadding(ColorUtil.dp(ctx, 9), ColorUtil.dp(ctx, 4), ColorUtil.dp(ctx, 9), ColorUtil.dp(ctx, 4));
        return tv;
    }

    public static EditText makeInput(Context ctx, String hint, String initialValue, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        if (initialValue != null) et.setText(initialValue);
        et.setHintTextColor(TEXT_MUTED);
        et.setTextColor(TEXT_PRIMARY);
        et.setTextSize(Responsive.safeSp(ctx, 13.5f));
        et.setMinHeight(ColorUtil.dp(ctx, 46));
        et.setInputType(inputType == 0 ? InputType.TYPE_CLASS_TEXT : inputType);
        et.setBackground(ColorUtil.roundRect(Color.parseColor("#0B0E13"), ColorUtil.dp(ctx, 12), ColorUtil.dp(ctx, 1), STROKE));
        int p = ColorUtil.dp(ctx, 12);
        et.setPadding(p, ColorUtil.dp(ctx, 10), p, ColorUtil.dp(ctx, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ColorUtil.dp(ctx, 8);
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
