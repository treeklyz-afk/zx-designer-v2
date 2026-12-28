package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;


import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 2 — Welcome Screen with Login, Create Account, and Continue as Guest flows.
 */
public class WelcomeActivity extends BaseZxActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(UiKit.BG);

        View topGlow = new View(this);
        topGlow.setBackgroundResource(R.drawable.bg_neon_glow);
        FrameLayout.LayoutParams gLp = new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 360), ColorUtil.dp(this, 360), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        gLp.topMargin = -ColorUtil.dp(this, 100);
        frame.addView(topGlow, gLp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = ColorUtil.dp(this, 24);
        content.setPadding(pad, ColorUtil.dp(this, 64), pad, ColorUtil.dp(this, 36));

        FrameLayout logoWrap = new FrameLayout(this);
        logoWrap.setBackground(ColorUtil.roundRect(Color.parseColor("#0C1E15"),
                ColorUtil.dp(this, 24), ColorUtil.dp(this, 1), Color.parseColor("#7700FF87")));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_zx_launcher);
        logoWrap.addView(logo, new FrameLayout.LayoutParams(ColorUtil.dp(this, 64), ColorUtil.dp(this, 64), Gravity.CENTER));
        content.addView(logoWrap, new LinearLayout.LayoutParams(ColorUtil.dp(this, 92), ColorUtil.dp(this, 92)));

        TextView pill = UiKit.badge(this, "✦ NO-CODE ANDROID STUDIO", UiKit.NEON);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.topMargin = ColorUtil.dp(this, 18);
        content.addView(pill, pillLp);

        TextView title = new TextView(this);
        title.setText("Welcome to\nZX Designer");
        title.setGravity(Gravity.CENTER);
        title.setTextColor(Color.WHITE);
        title.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 31f));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 8));
        content.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Create stunning apps without coding.\nVisual canvas, logic blocks, backends & real APK builds.");
        sub.setGravity(Gravity.CENTER);
        sub.setTextColor(UiKit.TEXT_SECONDARY);
        sub.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 14f));
        sub.setLineSpacing(ColorUtil.dp(this, 4), 1f);
        content.addView(sub);

        // Animated neon energy wave GIF
        View heroGif = com.zxdesigner.util.GifView.create(this, "anim/zx_welcome_hero.gif", ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams hgLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 96));
        hgLp.topMargin = ColorUtil.dp(this, 18);
        hgLp.bottomMargin = ColorUtil.dp(this, 8);
        content.addView(heroGif, hgLp);

        View spacer = new View(this);
        content.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        // 1. Login
        content.addView(UiKit.primaryButton(this, "Login", v -> {
            Intent i = new Intent(this, AuthActivity.class);
            i.putExtra("mode", "login");
            startActivity(i);
        }));

        // 2. Create Account
        content.addView(UiKit.secondaryButton(this, "Create Account", v -> {
            Intent i = new Intent(this, AuthActivity.class);
            i.putExtra("mode", "register");
            startActivity(i);
        }));

        // 3. Continue as Guest
        TextView guest = new TextView(this);
        guest.setText("Continue as Guest  →");
        guest.setTextColor(UiKit.NEON);
        guest.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 15f));
        guest.setTypeface(Typeface.DEFAULT_BOLD);
        guest.setGravity(Gravity.CENTER);
        guest.setMinHeight(ColorUtil.dp(this, 48));
        guest.setPadding(0, ColorUtil.dp(this, 14), 0, ColorUtil.dp(this, 6));
        guest.setOnClickListener(v -> {
            ZxApplication.get().auth().continueAsGuest();
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });
        content.addView(guest);

        TextView offlineNote = new TextView(this);
        offlineNote.setText("Offline-first • 10 ready templates • Auto-Fixer built in");
        offlineNote.setTextColor(UiKit.TEXT_MUTED);
        offlineNote.setTextSize(com.zxdesigner.util.Responsive.safeSp(this, 12f));
        offlineNote.setGravity(Gravity.CENTER);
        offlineNote.setPadding(0, ColorUtil.dp(this, 10), 0, 0);
        content.addView(offlineNote);

        frame.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(frame);
    }
}
