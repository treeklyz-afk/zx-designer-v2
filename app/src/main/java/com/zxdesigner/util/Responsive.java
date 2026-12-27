package com.zxdesigner.util;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Responsive sizing, typography guard, tablet centering, and safe system-bar / IME insets
 * so every screen remains legible and usable across all Android display and font sizes.
 */
public final class Responsive {
    private Responsive() {}

    public static int screenWidthDp(Context ctx) {
        Configuration cfg = ctx.getResources().getConfiguration();
        return cfg.screenWidthDp > 0 ? cfg.screenWidthDp : 360;
    }

    public static int screenHeightDp(Context ctx) {
        Configuration cfg = ctx.getResources().getConfiguration();
        return cfg.screenHeightDp > 0 ? cfg.screenHeightDp : 640;
    }

    public static float fontScale(Context ctx) {
        float fs = ctx.getResources().getConfiguration().fontScale;
        return fs > 0f ? fs : 1f;
    }

    /** Clamps extreme system font scaling so Material 3 UI chrome never overflows or looks gigantic. */
    public static float safeSp(Context ctx, float targetSp) {
        float fs = fontScale(ctx);
        if (fs > 1.12f) {
            return targetSp * (1.12f / fs);
        }
        if (fs < 0.85f) {
            return targetSp * (0.85f / fs);
        }
        return targetSp;
    }

    public static boolean isCompactPhone(Context ctx) {
        return screenWidthDp(ctx) < 350;
    }

    public static boolean isTablet(Context ctx) {
        return screenWidthDp(ctx) >= 600;
    }

    public static boolean isLargeFont(Context ctx) {
        return fontScale(ctx) >= 1.3f;
    }

    /** Stack 2-column button rows vertically on very narrow screens or large accessibility fonts. */
    public static boolean shouldStackButtons(Context ctx) {
        return isCompactPhone(ctx) || fontScale(ctx) >= 1.45f;
    }

    public static int padH(Context ctx) {
        int w = screenWidthDp(ctx);
        if (w >= 720) return ColorUtil.dp(ctx, 28);
        if (w >= 600) return ColorUtil.dp(ctx, 22);
        if (w < 350) return ColorUtil.dp(ctx, 12);
        return ColorUtil.dp(ctx, 16);
    }

    public static int touchTargetPx(Context ctx) {
        return ColorUtil.dp(ctx, 48);
    }

    public static int maxContentWidthPx(Context ctx) {
        if (isTablet(ctx)) return ColorUtil.dp(ctx, 680);
        return ViewGroup.LayoutParams.MATCH_PARENT;
    }

    /** Applies status bar, navigation bar, display cutout, and keyboard IME safe padding. */
    public static void applySafeInsets(View root) {
        if (root == null) return;
        final int initL = root.getPaddingLeft();
        final int initT = root.getPaddingTop();
        final int initR = root.getPaddingRight();
        final int initB = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets sys = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(sys.bottom, ime.bottom);
            v.setPadding(initL + sys.left, initT + sys.top, initR + sys.right, initB + bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    /** Wraps a vertical body inside a ScrollView that centers cleanly on tablets and fills phones. */
    public static ScrollView wrapScrollable(Context ctx, LinearLayout body) {
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        if (isTablet(ctx)) {
            FrameLayout holder = new FrameLayout(ctx);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    maxContentWidthPx(ctx), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
            holder.addView(body, lp);
            scroll.addView(holder, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            scroll.addView(body, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return scroll;
    }

    /** Returns safe display metrics-aware canvas phone frame dimensions [widthPx, heightPx]. */
    public static int[] fitPhoneFrame(int availW, int availH) {
        int padW = Math.max(12, availW - 24);
        int padH = Math.max(24, availH - 20);
        // Target 1:2 portrait aspect ratio (360 x 720)
        int targetW = padW;
        int targetH = targetW * 2;
        if (targetH > padH) {
            targetH = padH;
            targetW = Math.max(120, targetH / 2);
        }
        return new int[]{Math.max(120, targetW), Math.max(240, targetH)};
    }
}
