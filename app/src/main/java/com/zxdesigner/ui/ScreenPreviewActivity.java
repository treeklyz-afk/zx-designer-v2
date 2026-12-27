package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.ScaleAnimation;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;


import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;
import com.zxdesigner.widget.WidgetViewFactory;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Screen 14 — Live Interactive Screen Preview.
 * Renders the actual project JSON schema with working button actions,
 * screen-to-screen navigation, animations, inputs, cards, and theme.
 */
public class ScreenPreviewActivity extends BaseZxActivity {
    private static final float VIRTUAL_W = 360f;
    private static final float VIRTUAL_H = 720f;

    private ZxProject project;
    private ZxActivitySpec current;
    private final Deque<String> backStack = new ArrayDeque<>();
    private FrameLayout stage;
    private LinearLayout screenStrip;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        String aid = getIntent().getStringExtra("activity_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        current = project.findActivityById(aid);
        if (current == null) current = project.findStartActivity();
        if (current == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Live Preview", project.appName + " • Interactive", "Back", v -> {
            if (!backStack.isEmpty()) {
                ZxActivitySpec prev = project.findActivityById(backStack.pop());
                if (prev != null) { current = prev; renderPreview(); return; }
            }
            finish();
        }));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#0B0E13"));
        hsv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 6), ColorUtil.dp(this, 10), ColorUtil.dp(this, 6));
        screenStrip = new LinearLayout(this);
        screenStrip.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(screenStrip);
        root.addView(hsv);

        stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.parseColor("#030507"));
        stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if ((r - l) != (or - ol) || (b - t) != (ob - ot)) {
                v.post(this::renderPreview);
            }
        });
        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderPreview();
    }

    private void renderStrip() {
        screenStrip.removeAllViews();
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled) continue;
            boolean sel = a.id.equals(current.id);
            TextView tv = UiKit.badge(this, a.displayTitle, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            tv.setOnClickListener(v -> {
                if (!a.id.equals(current.id)) {
                    backStack.push(current.id);
                    current = a;
                    renderPreview();
                }
            });
            screenStrip.addView(tv, lp);
        }
    }

    private void renderPreview() {
        renderStrip();
        stage.removeAllViews();
        ZxThemeSpec theme = current.useCustomTheme ? current.themeOverride : project.globalTheme;

        int aw = stage.getWidth() > 0 ? stage.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int ah = stage.getHeight() > 0 ? stage.getHeight() : (getResources().getDisplayMetrics().heightPixels * 3 / 4);
        int[] fit = com.zxdesigner.util.Responsive.fitPhoneFrame(aw, ah);
        int fw = fit[0];
        int fh = fit[1];
        FrameLayout phone = new FrameLayout(this);
        if ("GRADIENT".equals(theme.backgroundType)) {
            phone.setBackground(ColorUtil.gradientRect(
                    ColorUtil.parseSafe(theme.gradientStart, UiKit.BG),
                    ColorUtil.parseSafe(theme.gradientEnd, Color.parseColor("#0D2B1D")),
                    ColorUtil.dp(this, 24), ColorUtil.dp(this, 3), Color.parseColor("#2E3847")));
        } else {
            phone.setBackground(ColorUtil.roundRect(
                    ColorUtil.parseSafe(theme.backgroundColor, UiKit.BG),
                    ColorUtil.dp(this, 24), ColorUtil.dp(this, 3), Color.parseColor("#2E3847")));
        }
        phone.setClipToOutline(true);

        if ("IMAGE".equals(theme.backgroundType) && !theme.backgroundImagePath.isEmpty()
                && new File(theme.backgroundImagePath).exists()) {
            ImageView iv = new ImageView(this);
            Bitmap bm = BitmapFactory.decodeFile(theme.backgroundImagePath);
            if (bm != null) iv.setImageBitmap(bm);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setAlpha(theme.backgroundOpacity);
            phone.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        float sx = fw / VIRTUAL_W;
        float sy = fh / VIRTUAL_H;

        List<ZxWidgetSpec> sorted = new ArrayList<>(current.widgets);
        Collections.sort(sorted, (a, b) -> Integer.compare(a.zIndex, b.zIndex));
        for (ZxWidgetSpec w : sorted) {
            if (!w.visible) continue;
            View v = WidgetViewFactory.build(this, w, theme, true);
            if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                v.setOnClickListener(clicked -> handleAction(w.action));
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Math.max(24, Math.round(w.width * sx)),
                    Math.max(16, Math.round(w.height * sy)));
            lp.leftMargin = Math.round(w.x * sx);
            lp.topMargin = Math.round(w.y * sy);
            phone.addView(v, lp);
        }

        stage.addView(phone, new FrameLayout.LayoutParams(fw, fh, Gravity.CENTER));

        // Play configured screen transition animation
        if ("SCALE".equals(theme.transitionAnimation) || "ZOOM".equals(theme.transitionAnimation)) {
            ScaleAnimation sa = new ScaleAnimation(0.92f, 1f, 0.92f, 1f,
                    ScaleAnimation.RELATIVE_TO_SELF, 0.5f, ScaleAnimation.RELATIVE_TO_SELF, 0.5f);
            sa.setDuration(Math.max(150, theme.animationDurationMs));
            phone.startAnimation(sa);
        } else if ("FADE".equals(theme.transitionAnimation)) {
            AlphaAnimation aa = new AlphaAnimation(0.2f, 1f);
            aa.setDuration(Math.max(150, theme.animationDurationMs));
            phone.startAnimation(aa);
        }
    }

    private void handleAction(ZxActionSpec a) {
        if (ZxActionSpec.OPEN_ACTIVITY.equals(a.type)) {
            ZxActivitySpec target = project.findActivityById(a.target);
            if (target != null && target.enabled) {
                backStack.push(current.id);
                current = target;
                renderPreview();
            } else {
                Toast.makeText(this, "Target activity is disabled or missing.", Toast.LENGTH_SHORT).show();
            }
        } else if (ZxActionSpec.GO_BACK.equals(a.type)) {
            if (!backStack.isEmpty()) {
                ZxActivitySpec prev = project.findActivityById(backStack.pop());
                if (prev != null) { current = prev; renderPreview(); }
            } else {
                Toast.makeText(this, "Back pressed (at root preview screen).", Toast.LENGTH_SHORT).show();
            }
        } else if (ZxActionSpec.OPEN_URL.equals(a.type) && !a.target.isEmpty()) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(a.target))); }
            catch (Exception e) { Toast.makeText(this, "Cannot open URL: " + a.target, Toast.LENGTH_SHORT).show(); }
        } else {
            Toast.makeText(this, "Preview action: " + a.summary(), Toast.LENGTH_SHORT).show();
        }
    }
}
