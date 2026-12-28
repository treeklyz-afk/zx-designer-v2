package com.zxdesigner.ui;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.zxdesigner.BuildConfig;
import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxdesigner.util.ZxPrefs;

/**
 * Screen 1 — Premium Splash Screen (v2.9).
 * Pure-black studio backdrop with layered neon-green aura rings, glowing glass logo frame,
 * animated progress bar, cycling engine status pills, and smooth entrance motion.
 */
public class SplashActivity extends BaseZxActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ProgressBar progress;
    private TextView statusTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean animate = ZxPrefs.smoothAnimations(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#020406"));

        // Layered neon radial glow aura
        View glow = new View(this);
        glow.setBackgroundResource(R.drawable.bg_neon_glow);
        root.addView(glow, new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 360), ColorUtil.dp(this, 360), Gravity.CENTER));

        // Subtle outer neon ring
        View outerRing = new View(this);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(Color.TRANSPARENT);
        ringBg.setStroke(ColorUtil.dp(this, 1), Color.parseColor("#3300FF87"));
        outerRing.setBackground(ringBg);
        root.addView(outerRing, new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 250), ColorUtil.dp(this, 250), Gravity.CENTER));

        // Subtle inner dashed-feel ring
        View innerRing = new View(this);
        GradientDrawable innerBg = new GradientDrawable();
        innerBg.setShape(GradientDrawable.OVAL);
        innerBg.setColor(Color.parseColor("#0800FF87"));
        innerBg.setStroke(ColorUtil.dp(this, 1), Color.parseColor("#5500FF87"));
        innerRing.setBackground(innerBg);
        root.addView(innerRing, new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 174), ColorUtil.dp(this, 174), Gravity.CENTER));

        // Center Hero Stack
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        int ph = Responsive.padH(this);
        center.setPadding(ph, 0, ph, 0);

        // Animated GIF orbital loader framing the glass ZX logo container
        FrameLayout logoOrbit = new FrameLayout(this);
        View gifLoader = com.zxdesigner.util.GifView.create(this, "anim/zx_splash_loader.gif", ImageView.ScaleType.FIT_CENTER);
        logoOrbit.addView(gifLoader, new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 210), ColorUtil.dp(this, 210), Gravity.CENTER));

        // Glass rounded neon logo container
        FrameLayout logoFrame = new FrameLayout(this);
        GradientDrawable lfBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#11291D"), Color.parseColor("#08110D")});
        lfBg.setCornerRadius(ColorUtil.dp(this, 28));
        lfBg.setStroke(ColorUtil.dp(this, 2), Color.parseColor("#AA00FF87"));
        logoFrame.setBackground(lfBg);
        logoFrame.setElevation(ColorUtil.dp(this, 12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_zx_launcher);
        int logoSize = ColorUtil.dp(this, 68);
        logoFrame.addView(logo, new FrameLayout.LayoutParams(logoSize, logoSize, Gravity.CENTER));
        logoOrbit.addView(logoFrame, new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 96), ColorUtil.dp(this, 96), Gravity.CENTER));
        center.addView(logoOrbit, new LinearLayout.LayoutParams(ColorUtil.dp(this, 210), ColorUtil.dp(this, 210)));

        // Version pill
        TextView verPill = new TextView(this);
        verPill.setText("●  STUDIO V" + BuildConfig.VERSION_NAME);
        verPill.setTextColor(UiKit.NEON);
        verPill.setTextSize(Responsive.safeSp(this, 10.5f));
        verPill.setTypeface(Typeface.DEFAULT_BOLD);
        verPill.setLetterSpacing(0.14f);
        verPill.setPadding(ColorUtil.dp(this, 14), ColorUtil.dp(this, 5), ColorUtil.dp(this, 14), ColorUtil.dp(this, 5));
        verPill.setBackground(ColorUtil.roundRect(Color.parseColor("#0E291C"), ColorUtil.dp(this, 20),
                ColorUtil.dp(this, 1), Color.parseColor("#5500FF87")));
        LinearLayout.LayoutParams vpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vpLp.topMargin = ColorUtil.dp(this, 24);
        center.addView(verPill, vpLp);

        // Brand title
        TextView brand = new TextView(this);
        brand.setText("ZX DESIGNER");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(Responsive.safeSp(this, 31f));
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(0.14f);
        brand.setPadding(0, ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 4));
        center.addView(brand);

        TextView sub = new TextView(this);
        sub.setText("Visual No-Code Android App Builder");
        sub.setTextColor(UiKit.TEXT_SECONDARY);
        sub.setTextSize(Responsive.safeSp(this, 13f));
        center.addView(sub);

        // Feature micro-chips row
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chLp.topMargin = ColorUtil.dp(this, 14);
        addMiniChip(chips, "CANVAS", UiKit.NEON);
        addMiniChip(chips, "ECJ 4.6.1", UiKit.CYAN);
        addMiniChip(chips, "FIREBASE", UiKit.ORANGE);
        center.addView(chips, chLp);

        // Rounded sleek neon progress bar
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.getProgressDrawable().setColorFilter(UiKit.NEON, android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ColorUtil.dp(this, 224), ColorUtil.dp(this, 7));
        pbLp.topMargin = ColorUtil.dp(this, 36);
        center.addView(progress, pbLp);

        statusTv = new TextView(this);
        statusTv.setText("Booting ZX Canvas & Widget Engine...");
        statusTv.setTextColor(UiKit.TEXT_MUTED);
        statusTv.setTextSize(Responsive.safeSp(this, 11.5f));
        statusTv.setPadding(0, ColorUtil.dp(this, 12), 0, 0);
        center.addView(statusTv);

        root.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // Bottom powered-by footer
        TextView footer = new TextView(this);
        footer.setText("Offline Toolchain • Auto-Backend • Material 3");
        footer.setTextColor(Color.parseColor("#546275"));
        footer.setTextSize(Responsive.safeSp(this, 11f));
        footer.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams fLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        fLp.bottomMargin = ColorUtil.dp(this, 28);
        root.addView(footer, fLp);

        setContentView(root);

        if (animate) {
            logoFrame.setScaleX(0.55f);
            logoFrame.setScaleY(0.55f);
            logoFrame.setAlpha(0f);
            brand.setAlpha(0f);
            brand.setTranslationY(26f);
            sub.setAlpha(0f);
            outerRing.setScaleX(0.7f);
            outerRing.setScaleY(0.7f);
            innerRing.setScaleX(0.7f);
            innerRing.setScaleY(0.7f);

            AnimatorSet enter = new AnimatorSet();
            enter.playTogether(
                    ObjectAnimator.ofFloat(logoFrame, "scaleX", 0.55f, 1f),
                    ObjectAnimator.ofFloat(logoFrame, "scaleY", 0.55f, 1f),
                    ObjectAnimator.ofFloat(logoFrame, "alpha", 0f, 1f),
                    ObjectAnimator.ofFloat(brand, "alpha", 0f, 1f),
                    ObjectAnimator.ofFloat(brand, "translationY", 26f, 0f),
                    ObjectAnimator.ofFloat(sub, "alpha", 0f, 1f)
            );
            enter.setDuration(750);
            enter.setInterpolator(new OvershootInterpolator(1.1f));
            enter.start();

            AnimatorSet rings = new AnimatorSet();
            rings.playTogether(
                    ObjectAnimator.ofFloat(outerRing, "scaleX", 0.7f, 1.08f),
                    ObjectAnimator.ofFloat(outerRing, "scaleY", 0.7f, 1.08f),
                    ObjectAnimator.ofFloat(innerRing, "scaleX", 0.7f, 1.03f),
                    ObjectAnimator.ofFloat(innerRing, "scaleY", 0.7f, 1.03f)
            );
            rings.setDuration(1500);
            rings.setInterpolator(new DecelerateInterpolator());
            rings.start();

            ObjectAnimator pulse = ObjectAnimator.ofFloat(glow, "alpha", 0.45f, 1f, 0.5f);
            pulse.setDuration(1400);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.start();
        }

        ObjectAnimator barAnim = ObjectAnimator.ofInt(progress, "progress", 0, 100);
        barAnim.setDuration(1600);
        barAnim.setInterpolator(new DecelerateInterpolator());
        barAnim.start();

        handler.postDelayed(() -> statusTv.setText("Loading zx.jar SDK & 96 Permissions..."), 520);
        handler.postDelayed(() -> statusTv.setText("Connecting Offline ECJ / D8 Toolchain..."), 1050);
        handler.postDelayed(() -> statusTv.setText("Ready! Opening Studio..."), 1480);

        handler.postDelayed(() -> {
            Class<?> next = ZxApplication.get().auth().isSignedIn()
                    ? HomeActivity.class : WelcomeActivity.class;
            startActivity(new Intent(this, next));
            if (animate) overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }, animate ? 1750 : 900);
    }

    private void addMiniChip(LinearLayout parent, String label, int color) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(color);
        tv.setTextSize(Responsive.safeSp(this, 9.5f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(ColorUtil.dp(this, 9), ColorUtil.dp(this, 3), ColorUtil.dp(this, 9), ColorUtil.dp(this, 3));
        tv.setBackground(ColorUtil.roundRect(
                Color.argb(32, Color.red(color), Color.green(color), Color.blue(color)),
                ColorUtil.dp(this, 10), ColorUtil.dp(this, 1),
                Color.argb(90, Color.red(color), Color.green(color), Color.blue(color))));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = ColorUtil.dp(this, 4);
        lp.rightMargin = ColorUtil.dp(this, 4);
        parent.addView(tv, lp);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}
