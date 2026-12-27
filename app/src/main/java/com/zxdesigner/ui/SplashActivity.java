package com.zxdesigner.ui;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;


import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 1 — Splash Screen with ZX logo, neon glow animation, and smooth loader.
 */
public class SplashActivity extends BaseZxActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#020406"));

        // Radial neon glow aura
        View glow = new View(this);
        glow.setBackgroundResource(R.drawable.bg_neon_glow);
        FrameLayout.LayoutParams glowLp = new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 320), ColorUtil.dp(this, 320), Gravity.CENTER);
        root.addView(glow, glowLp);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_zx_launcher);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(
                ColorUtil.dp(this, 108), ColorUtil.dp(this, 108));
        center.addView(logo, logoLp);

        TextView brand = new TextView(this);
        brand.setText("ZX DESIGNER");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 30f));
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(0.14f);
        brand.setPadding(0, ColorUtil.dp(this, 22), 0, ColorUtil.dp(this, 6));
        center.addView(brand);

        TextView sub = new TextView(this);
        sub.setText("ANDROID NO-CODE STUDIO • V2.4");
        sub.setTextColor(UiKit.NEON);
        sub.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 12f));
        sub.setTypeface(Typeface.DEFAULT_BOLD);
        sub.setLetterSpacing(0.16f);
        center.addView(sub);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.getProgressDrawable().setColorFilter(UiKit.NEON, android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ColorUtil.dp(this, 200), ColorUtil.dp(this, 8));
        pbLp.topMargin = ColorUtil.dp(this, 36);
        center.addView(progress, pbLp);

        TextView status = new TextView(this);
        status.setText("Initializing designer & build engines...");
        status.setTextColor(UiKit.TEXT_MUTED);
        status.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 12.5f));
        status.setPadding(0, ColorUtil.dp(this, 12), 0, 0);
        center.addView(status);

        root.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);

        // Smooth entrance animations
        logo.setScaleX(0.6f);
        logo.setScaleY(0.6f);
        logo.setAlpha(0f);
        brand.setAlpha(0f);
        brand.setTranslationY(24f);

        AnimatorSet set = new AnimatorSet();
        set.playTogether(
                ObjectAnimator.ofFloat(logo, "scaleX", 0.6f, 1f),
                ObjectAnimator.ofFloat(logo, "scaleY", 0.6f, 1f),
                ObjectAnimator.ofFloat(logo, "alpha", 0f, 1f),
                ObjectAnimator.ofFloat(brand, "alpha", 0f, 1f),
                ObjectAnimator.ofFloat(brand, "translationY", 24f, 0f)
        );
        set.setDuration(700);
        set.setInterpolator(new DecelerateInterpolator());
        set.start();

        ObjectAnimator glowPulse = ObjectAnimator.ofFloat(glow, "alpha", 0.5f, 1f, 0.55f);
        glowPulse.setDuration(1400);
        glowPulse.start();

        ObjectAnimator barAnim = ObjectAnimator.ofInt(progress, "progress", 0, 100);
        barAnim.setDuration(1450);
        barAnim.start();

        handler.postDelayed(() -> {
            Class<?> next = ZxApplication.get().auth().isSignedIn()
                    ? HomeActivity.class : WelcomeActivity.class;
            startActivity(new Intent(this, next));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }, 1600);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}
