package com.zxdesigner.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;

import java.io.File;

/**
 * Renders any ZxWidgetSpec into a real styled Android View for both
 * the Visual Canvas Designer and the interactive Live Screen Preview.
 */
public final class WidgetViewFactory {
    private WidgetViewFactory() {}

    public static View build(Context ctx, ZxWidgetSpec w, ZxThemeSpec theme, boolean interactive) {
        int primary = ColorUtil.parseSafe(theme.primaryColor, Color.parseColor("#00FF87"));
        int accent = ColorUtil.parseSafe(theme.accentColor, Color.parseColor("#00E5FF"));
        int textCol = ColorUtil.parseSafe(theme.textColor, Color.WHITE);
        int cardCol = ColorUtil.parseSafe(theme.cardColor, Color.parseColor("#14181F"));
        float radius = ColorUtil.dp(ctx, safeFloat(w.prop("radius", "14"), 14f));
        float shadow = safeFloat(w.prop("shadow", "2"), 2f);
        float borderDp = safeFloat(w.prop("borderWidth", "1"), 1f);
        int borderCol = ColorUtil.parseSafe(w.prop("borderColor", "#26303D"), Color.parseColor("#26303D"));

        View v;
        switch (w.type) {
            case "TEXT": {
                TextView tv = new TextView(ctx);
                tv.setText(w.prop("text", w.label));
                float sz = safeFloat(w.prop("fontSize", "16"), 16f) * theme.fontScale;
                tv.setTextSize(sz);
                tv.setTextColor(ColorUtil.parseSafe(w.prop("color", theme.textColor), textCol));
                String weight = w.prop("fontWeight", theme.fontWeight);
                Typeface tf = Typeface.create(w.prop("fontFamily", theme.fontFamily),
                        "BOLD".equalsIgnoreCase(weight) ? Typeface.BOLD : Typeface.NORMAL);
                tv.setTypeface(tf);
                String align = w.prop("align", "LEFT");
                if ("CENTER".equalsIgnoreCase(align)) tv.setGravity(Gravity.CENTER);
                else if ("RIGHT".equalsIgnoreCase(align)) tv.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                else tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                v = tv;
                break;
            }
            case "BUTTON": {
                TextView btn = new TextView(ctx);
                btn.setText(w.prop("text", "Button"));
                btn.setGravity(Gravity.CENTER);
                btn.setTextSize(14f * theme.fontScale);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                int bg = ColorUtil.parseSafe(w.prop("bgColor", theme.buttonColor), primary);
                int tc = ColorUtil.parseSafe(w.prop("textColor", "#04120A"), Color.parseColor("#04120A"));
                btn.setTextColor(tc);
                btn.setBackground(ColorUtil.roundRect(bg, radius, 0, 0));
                btn.setElevation(ColorUtil.dp(ctx, shadow));
                v = btn;
                break;
            }
            case "GRADIENT_BUTTON":
            case "ANIMATED_BUTTON": {
                TextView btn = new TextView(ctx);
                String txt = w.prop("text", w.label);
                String iconPrefix = w.prop("icon", "");
                btn.setText(iconPrefix.isEmpty() ? txt : iconPrefix + "  " + txt);
                btn.setGravity(Gravity.CENTER);
                btn.setTextSize(15f * theme.fontScale);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                int s = ColorUtil.parseSafe(w.prop("gradientStart", w.prop("bgColor", theme.primaryColor)), primary);
                int e = ColorUtil.parseSafe(w.prop("gradientEnd", w.type.equals("GRADIENT_BUTTON") ? theme.accentColor : w.prop("bgColor", theme.primaryColor)), accent);
                btn.setTextColor(ColorUtil.parseSafe(w.prop("textColor", "#04120A"), Color.parseColor("#04120A")));
                btn.setBackground(ColorUtil.gradientRect(s, e, radius, 0, 0));
                btn.setElevation(ColorUtil.dp(ctx, 4));
                v = btn;
                break;
            }
            case "FLOATING_BUTTON": {
                TextView fab = new TextView(ctx);
                fab.setText(w.prop("iconName", "+"));
                fab.setGravity(Gravity.CENTER);
                fab.setTextSize(24f);
                fab.setTypeface(Typeface.DEFAULT_BOLD);
                fab.setTextColor(ColorUtil.parseSafe(w.prop("textColor", "#04120A"), Color.parseColor("#04120A")));
                int bg = ColorUtil.parseSafe(w.prop("bgColor", theme.primaryColor), primary);
                fab.setBackground(ColorUtil.roundRect(bg, ColorUtil.dp(ctx, 40), 0, 0));
                fab.setElevation(ColorUtil.dp(ctx, 6));
                v = fab;
                break;
            }
            case "INPUT": {
                EditText et = new EditText(ctx);
                et.setHint(w.prop("hint", "Input field"));
                et.setHintTextColor(Color.parseColor("#7D8796"));
                et.setTextColor(textCol);
                et.setTextSize(14f * theme.fontScale);
                et.setSingleLine(true);
                int pad = ColorUtil.dp(ctx, 12);
                et.setPadding(pad, 0, pad, 0);
                String it = w.prop("inputType", "TEXT");
                if ("PASSWORD".equalsIgnoreCase(it)) {
                    et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                } else if ("EMAIL".equalsIgnoreCase(it)) {
                    et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
                } else if ("NUMBER".equalsIgnoreCase(it)) {
                    et.setInputType(InputType.TYPE_CLASS_NUMBER);
                }
                et.setBackground(ColorUtil.roundRect(Color.parseColor("#11151B"), radius, ColorUtil.dp(ctx, 1), Color.parseColor("#2A3340")));
                et.setFocusable(interactive);
                et.setFocusableInTouchMode(interactive);
                et.setClickable(interactive);
                v = et;
                break;
            }
            case "IMAGE": {
                FrameLayout frame = new FrameLayout(ctx);
                frame.setBackground(ColorUtil.roundRect(Color.parseColor("#171C24"), radius, ColorUtil.dp(ctx, 1), borderCol));
                ImageView iv = new ImageView(ctx);
                iv.setScaleType(parseScaleType(w.prop("scaleType", "CENTER_CROP")));
                String imgPath = w.prop("imagePath", "");
                if (!imgPath.isEmpty() && new File(imgPath).exists()) {
                    Bitmap bm = BitmapFactory.decodeFile(imgPath);
                    if (bm != null) iv.setImageBitmap(bm);
                } else {
                    TextView ph = new TextView(ctx);
                    ph.setText("🖼  Image");
                    ph.setTextColor(Color.parseColor("#8A94A6"));
                    ph.setGravity(Gravity.CENTER);
                    frame.addView(ph, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                }
                frame.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                frame.setClipToOutline(true);
                v = frame;
                break;
            }
            case "ICON": {
                String packFile = w.prop("iconPackFile", "");
                int iconTint = ColorUtil.parseSafe(w.prop("color", theme.primaryColor), primary);
                if (!packFile.isEmpty()) {
                    FrameLayout box = new FrameLayout(ctx);
                    box.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(w.prop("bgColor", "#14241C"), Color.parseColor("#14241C")), radius, ColorUtil.dp(ctx, 1), iconTint & 0x55FFFFFF));
                    ImageView iv = new ImageView(ctx);
                    iv.setImageBitmap(new com.zxdesigner.icons.IconPackManager(ctx).renderBitmap(packFile, ColorUtil.dp(ctx, 32), iconTint));
                    int pad = ColorUtil.dp(ctx, 10);
                    iv.setPadding(pad, pad, pad, pad);
                    box.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    v = box;
                } else {
                    TextView tv = new TextView(ctx);
                    String name = w.prop("iconName", "bolt");
                    String glyph = "⚡";
                    if ("star".equalsIgnoreCase(name)) glyph = "★";
                    else if ("heart".equalsIgnoreCase(name)) glyph = "♥";
                    else if ("home".equalsIgnoreCase(name)) glyph = "⌂";
                    else if ("user".equalsIgnoreCase(name)) glyph = "●";
                    tv.setText(glyph);
                    tv.setGravity(Gravity.CENTER);
                    tv.setTextSize(26f);
                    tv.setTextColor(iconTint);
                    tv.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(w.prop("bgColor", "#14241C"), Color.parseColor("#14241C")), radius, ColorUtil.dp(ctx, 1), iconTint & 0x44FFFFFF));
                    v = tv;
                }
                break;
            }
            case "DIVIDER": {
                LinearLayout ll = new LinearLayout(ctx);
                ll.setGravity(Gravity.CENTER_VERTICAL);
                View line = new View(ctx);
                line.setBackgroundColor(ColorUtil.parseSafe(w.prop("color", "#2B323E"), Color.parseColor("#2B323E")));
                ll.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(ctx, 1.5f)));
                v = ll;
                break;
            }
            case "PROGRESS": {
                ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
                pb.setMax(100);
                pb.setProgress((int) safeFloat(w.prop("progress", "65"), 65f));
                pb.getProgressDrawable().setColorFilter(
                        ColorUtil.parseSafe(w.prop("color", theme.primaryColor), primary),
                        android.graphics.PorterDuff.Mode.SRC_IN);
                v = pb;
                break;
            }
            case "SWITCH": {
                Switch sw = new Switch(ctx);
                sw.setText(w.prop("text", "Toggle Option"));
                sw.setTextColor(textCol);
                sw.setTextSize(14f * theme.fontScale);
                sw.setChecked("true".equalsIgnoreCase(w.prop("checked", "true")));
                sw.setClickable(interactive);
                sw.setEnabled(interactive);
                int pad = ColorUtil.dp(ctx, 8);
                sw.setPadding(pad, 0, pad, 0);
                sw.setBackground(ColorUtil.roundRect(Color.parseColor("#12161C"), ColorUtil.dp(ctx, 10), ColorUtil.dp(ctx, 1), Color.parseColor("#232A35")));
                v = sw;
                break;
            }
            case "CUSTOM_NAV": {
                LinearLayout nav = new LinearLayout(ctx);
                nav.setOrientation(LinearLayout.HORIZONTAL);
                nav.setGravity(Gravity.CENTER);
                int bg = ColorUtil.parseSafe(w.prop("bgColor", "#12151B"), Color.parseColor("#12151B"));
                int navAccent = ColorUtil.parseSafe(w.prop("accentColor", theme.primaryColor), primary);
                nav.setBackground(ColorUtil.roundRect(bg, radius, ColorUtil.dp(ctx, 1), Color.parseColor("#28303D")));
                String[] items = w.prop("items", "Home,Search,Saved,Profile").split(",");
                for (int i = 0; i < items.length; i++) {
                    TextView tab = new TextView(ctx);
                    tab.setText(items[i].trim());
                    tab.setGravity(Gravity.CENTER);
                    tab.setTextSize(11f);
                    tab.setTypeface(i == 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                    tab.setTextColor(i == 0 ? navAccent : Color.parseColor("#8A94A6"));
                    nav.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
                }
                v = nav;
                break;
            }
            case "BANNER_CARD":
            case "PREMIUM_BANNER":
            case "IMAGE_CARD": {
                FrameLayout fl = new FrameLayout(ctx);
                int bg = ColorUtil.parseSafe(w.prop("bgColor", "#10241A"), Color.parseColor("#10241A"));
                fl.setBackground(ColorUtil.gradientRect(bg, Color.parseColor("#0B0F14"), radius,
                        ColorUtil.dp(ctx, borderDp), borderCol));
                String imgPath = w.prop("imagePath", "");
                if (!imgPath.isEmpty() && new File(imgPath).exists()) {
                    ImageView iv = new ImageView(ctx);
                    Bitmap bm = BitmapFactory.decodeFile(imgPath);
                    if (bm != null) iv.setImageBitmap(bm);
                    iv.setScaleType(parseScaleType(w.prop("imageFit", "CENTER_CROP")));
                    fl.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    View scrim = new View(ctx);
                    GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                            new int[]{0x22000000, 0xCC06080A});
                    scrim.setBackground(sg);
                    fl.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                }
                LinearLayout content = new LinearLayout(ctx);
                content.setOrientation(LinearLayout.VERTICAL);
                content.setGravity(Gravity.BOTTOM);
                int pad = ColorUtil.dp(ctx, 14);
                content.setPadding(pad, pad, pad, pad);
                TextView badge = new TextView(ctx);
                badge.setText(w.type.equals("PREMIUM_BANNER") ? "PREMIUM" : "FEATURED");
                badge.setTextSize(9f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setTextColor(primary);
                content.addView(badge);

                TextView t = new TextView(ctx);
                t.setText(w.prop("title", w.label));
                t.setTextSize(17f * theme.fontScale);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextColor(Color.WHITE);
                content.addView(t);

                TextView sub = new TextView(ctx);
                sub.setText(w.prop("subtitle", "Customizable banner card"));
                sub.setTextSize(12f * theme.fontScale);
                sub.setTextColor(Color.parseColor("#C2CAD6"));
                content.addView(sub);

                fl.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                fl.setClipToOutline(true);
                v = fl;
                break;
            }
            case "PROFILE_CARD": {
                LinearLayout ll = new LinearLayout(ctx);
                ll.setOrientation(LinearLayout.HORIZONTAL);
                ll.setGravity(Gravity.CENTER_VERTICAL);
                int pad = ColorUtil.dp(ctx, 14);
                ll.setPadding(pad, pad, pad, pad);
                int bg = ColorUtil.parseSafe(w.prop("bgColor", theme.cardColor), cardCol);
                ll.setBackground(ColorUtil.roundRect(bg, radius, ColorUtil.dp(ctx, borderDp), borderCol));
                TextView av = new TextView(ctx);
                av.setText("A");
                av.setGravity(Gravity.CENTER);
                av.setTextSize(22f);
                av.setTypeface(Typeface.DEFAULT_BOLD);
                av.setTextColor(Color.parseColor("#04120A"));
                av.setBackground(ColorUtil.roundRect(primary, ColorUtil.dp(ctx, 28), 0, 0));
                ll.addView(av, new LinearLayout.LayoutParams(ColorUtil.dp(ctx, 56), ColorUtil.dp(ctx, 56)));
                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(ColorUtil.dp(ctx, 12), 0, 0, 0);
                TextView t = new TextView(ctx);
                t.setText(w.prop("title", "Alex Rivera"));
                t.setTextColor(Color.WHITE);
                t.setTextSize(16f);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                col.addView(t);
                TextView sub = new TextView(ctx);
                sub.setText(w.prop("subtitle", "App Creator"));
                sub.setTextColor(Color.parseColor("#9BA4B5"));
                sub.setTextSize(12f);
                col.addView(sub);
                ll.addView(col);
                v = ll;
                break;
            }
            case "GLASS_CARD": {
                LinearLayout ll = new LinearLayout(ctx);
                ll.setOrientation(LinearLayout.VERTICAL);
                ll.setGravity(Gravity.CENTER_VERTICAL);
                int pad = ColorUtil.dp(ctx, 14);
                ll.setPadding(pad, pad, pad, pad);
                ll.setBackground(ColorUtil.roundRect(Color.parseColor("#2AFFFFFF"), radius,
                        ColorUtil.dp(ctx, 1), Color.parseColor("#55FFFFFF")));
                TextView t = new TextView(ctx);
                t.setText(w.prop("title", w.label));
                t.setTextColor(Color.WHITE);
                t.setTextSize(15f);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                ll.addView(t);
                TextView sub = new TextView(ctx);
                sub.setText(w.prop("subtitle", "Frosted glass card"));
                sub.setTextColor(Color.parseColor("#D5DBE5"));
                sub.setTextSize(12f);
                ll.addView(sub);
                v = ll;
                break;
            }
            default: {
                // BASIC_CARD, FEATURE_CARD, PRODUCT_CARD, CATEGORY_CARD, BACKEND modules, LAYOUT containers
                LinearLayout ll = new LinearLayout(ctx);
                ll.setOrientation(LinearLayout.VERTICAL);
                ll.setGravity(Gravity.CENTER_VERTICAL);
                int pad = ColorUtil.dp(ctx, 12);
                ll.setPadding(pad, pad, pad, pad);
                int bg = ColorUtil.parseSafe(w.prop("bgColor", theme.cardColor), cardCol);
                if ("LAYOUT".equals(w.category)) {
                    ll.setBackground(ColorUtil.roundRect(Color.parseColor("#181C24"), radius,
                            ColorUtil.dp(ctx, 1), Color.parseColor("#3D4A5E")));
                } else {
                    int strokeCol = "BACKEND".equals(w.category) ? primary & 0x66FFFFFF : borderCol;
                    ll.setBackground(ColorUtil.roundRect(bg, radius, ColorUtil.dp(ctx, borderDp), strokeCol));
                }
                if ("BACKEND".equals(w.category)) {
                    TextView pill = new TextView(ctx);
                    pill.setText("BACKEND MODULE");
                    pill.setTextSize(9f);
                    pill.setTypeface(Typeface.DEFAULT_BOLD);
                    pill.setTextColor(primary);
                    ll.addView(pill);
                } else if ("LAYOUT".equals(w.category)) {
                    TextView pill = new TextView(ctx);
                    pill.setText("LAYOUT • " + w.type.replace("_LAYOUT", ""));
                    pill.setTextSize(9f);
                    pill.setTextColor(accent);
                    ll.addView(pill);
                }
                TextView t = new TextView(ctx);
                t.setText(w.prop("title", w.label));
                t.setTextColor(textCol);
                t.setTextSize(15f * theme.fontScale);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                ll.addView(t);
                String subTxt = w.prop("subtitle", "");
                if (!subTxt.isEmpty()) {
                    TextView sub = new TextView(ctx);
                    sub.setText(subTxt);
                    sub.setTextColor(Color.parseColor("#9AA4B2"));
                    sub.setTextSize(12f * theme.fontScale);
                    ll.addView(sub);
                }
                ll.setElevation(ColorUtil.dp(ctx, shadow));
                v = ll;
                break;
            }
        }
        return v;
    }

    private static ImageView.ScaleType parseScaleType(String s) {
        if ("FIT_CENTER".equalsIgnoreCase(s)) return ImageView.ScaleType.FIT_CENTER;
        if ("FIT_XY".equalsIgnoreCase(s)) return ImageView.ScaleType.FIT_XY;
        return ImageView.ScaleType.CENTER_CROP;
    }

    public static float safeFloat(String s, float fallback) {
        try {
            return Float.parseFloat(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
