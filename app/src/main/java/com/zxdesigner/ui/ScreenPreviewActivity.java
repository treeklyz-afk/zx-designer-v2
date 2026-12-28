package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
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
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.logic.BlockRuntimeEngine;
import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxdesigner.widget.WidgetViewFactory;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Screen 14 — REAL-TIME Live Preview with Sketchware Block Execution Engine!
 * Runs onCreate, onResume, onClick:<widgetId>, and onSwitch:<widgetId> logic blocks live,
 * with a toggleable Runtime Console overlay showing every block firing in real time.
 */
public class ScreenPreviewActivity extends BaseZxActivity {
    private static final float VIRTUAL_W = 360f;
    private static final float VIRTUAL_H = 720f;

    private ZxProject project;
    private ZxActivitySpec current;
    private BlockRuntimeEngine runtime;
    private final Deque<String> backStack = new ArrayDeque<>();
    private final StringBuilder consoleBuf = new StringBuilder();
    private boolean showConsole = false;
    private boolean drawerOpen = false;
    private View drawerPanelView = null;

    private FrameLayout stage;
    private LinearLayout screenStrip;
    private TextView consoleTv;
    private ScrollView consoleScroll;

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

        runtime = new BlockRuntimeEngine(this, project, new BlockRuntimeEngine.RuntimeHost() {
            @Override public void navigateToActivity(String target) {
                ZxActivitySpec found = project.findActivityById(target);
                if (found == null) {
                    for (ZxActivitySpec a : project.activities) {
                        if (a.name.equalsIgnoreCase(target) || a.displayTitle.equalsIgnoreCase(target)) {
                            found = a; break;
                        }
                    }
                }
                if (found != null && found.enabled) {
                    backStack.push(current.id);
                    current = found;
                    renderPreview(true);
                } else {
                    appendLog("Screen not found: " + target, true);
                }
            }
            @Override public void goBack() {
                if (!backStack.isEmpty()) {
                    ZxActivitySpec prev = project.findActivityById(backStack.pop());
                    if (prev != null) { current = prev; renderPreview(false); return; }
                }
                Toast.makeText(ScreenPreviewActivity.this, "Back pressed at root screen", Toast.LENGTH_SHORT).show();
            }
            @Override public void logConsole(String message, boolean isError) {
                appendLog(message, isError);
            }
        });

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Live Preview",
                project.appName + " • Real-Time Blocks",
                "Logs", v -> {
                    showConsole = !showConsole;
                    consoleScroll.setVisibility(showConsole ? View.VISIBLE : View.GONE);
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
                v.post(() -> renderPreview(false));
            }
        });
        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Collapsible Real-Time Block Console
        consoleScroll = new ScrollView(this);
        consoleScroll.setBackgroundColor(Color.parseColor("#070A0F"));
        consoleScroll.setVisibility(View.GONE);
        consoleTv = new TextView(this);
        consoleTv.setTypeface(Typeface.MONOSPACE);
        consoleTv.setTextSize(Responsive.safeSp(this, 10f));
        consoleTv.setTextColor(UiKit.NEON);
        int cp = ColorUtil.dp(this, 10);
        consoleTv.setPadding(cp, cp, cp, cp);
        consoleTv.setText("Real-time block console ready.\n");
        consoleScroll.addView(consoleTv);
        root.addView(consoleScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 130)));

        setContentView(root);
        renderPreview(true);
    }

    private void appendLog(String msg, boolean err) {
        runOnUiThread(() -> {
            consoleBuf.append(err ? "✕ " : "").append(msg).append('\n');
            if (consoleTv != null) {
                consoleTv.setText(consoleBuf.toString());
                consoleScroll.post(() -> consoleScroll.fullScroll(View.FOCUS_DOWN));
            }
        });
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
                    renderPreview(true);
                }
            });
            screenStrip.addView(tv, lp);
        }
    }

    private void renderPreview(boolean runOnCreate) {
        renderStrip();
        stage.removeAllViews();
        runtime.resetViews();
        ZxThemeSpec theme = current.useCustomTheme ? current.themeOverride : project.globalTheme;

        int aw = stage.getWidth() > 0 ? stage.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int ah = stage.getHeight() > 0 ? stage.getHeight() : (getResources().getDisplayMetrics().heightPixels * 3 / 4);
        int[] fit = Responsive.fitPhoneFrame(aw, ah);
        int fw = fit[0], fh = fit[1];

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
        drawerOpen = false;
        drawerPanelView = null;
        for (ZxWidgetSpec w : sorted) {
            if (!w.visible) continue;
            View v = WidgetViewFactory.build(this, w, theme, true);
            runtime.bindView(w, v);

            if ("MENU_DRAWER".equals(w.type)) {
                drawerPanelView = v;
                v.setVisibility(View.GONE);
                v.setOnClickListener(clicked -> {
                    int fired = runtime.executeEvent(current, "onClick:" + w.id);
                    if (fired == 0 && w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                        handleAction(w.action);
                    }
                });
            } else if (v instanceof Switch) {
                ((Switch) v).setOnCheckedChangeListener((btn, checked) -> {
                    runtime.executeEvent(current, "onSwitch:" + w.id);
                    runtime.executeEvent(current, "onClick:" + w.id);
                });
            } else {
                v.setOnClickListener(clicked -> {
                    int fired = runtime.executeEvent(current, "onClick:" + w.id);
                    if (fired == 0 && w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                        handleAction(w.action);
                    }
                });
            }

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Math.max(24, Math.round(w.width * sx)),
                    Math.max(16, Math.round(w.height * sy)));
            lp.leftMargin = Math.round(w.x * sx);
            lp.topMargin = Math.round(w.y * sy);
            if ("MENU_DRAWER".equals(w.type)) {
                lp.width = Math.round(300 * sx);
                lp.height = Math.max(16, Math.round(w.height * sy));
                lp.leftMargin = 0;
                lp.topMargin = 0;
            }
            phone.addView(v, lp);
        }

        stage.addView(phone, new FrameLayout.LayoutParams(fw, fh, Gravity.CENTER));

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

        if (runOnCreate) {
            runtime.executeEvent(current, "onCreate");
        }
    }

    private void handleAction(ZxActionSpec a) {
        if (ZxActionSpec.TOGGLE_DRAWER.equals(a.type)) {
            toggleDrawerPreview();
            return;
        }
        if (ZxActionSpec.OPEN_ACTIVITY.equals(a.type)) {
            ZxActivitySpec target = project.findActivityById(a.target);
            if (target != null && target.enabled) {
                backStack.push(current.id);
                current = target;
                renderPreview(true);
            } else {
                Toast.makeText(this, "Target activity is disabled or missing.", Toast.LENGTH_SHORT).show();
            }
        } else if (ZxActionSpec.GO_BACK.equals(a.type)) {
            if (!backStack.isEmpty()) {
                ZxActivitySpec prev = project.findActivityById(backStack.pop());
                if (prev != null) { current = prev; renderPreview(false); }
            } else {
                Toast.makeText(this, "Back pressed (at root preview screen).", Toast.LENGTH_SHORT).show();
            }
        } else if (ZxActionSpec.OPEN_URL.equals(a.type) && !a.target.isEmpty()) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(a.target))); }
            catch (Exception e) { Toast.makeText(this, "Cannot open URL: " + a.target, Toast.LENGTH_SHORT).show(); }
        } else {
            Toast.makeText(this, "Action: " + a.summary(), Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleDrawerPreview() {
        if (drawerPanelView == null) {
            Toast.makeText(this, "No Side Menu on this screen — add one from the PREMIUM palette.", Toast.LENGTH_SHORT).show();
            return;
        }
        drawerOpen = !drawerOpen;
        drawerPanelView.setVisibility(drawerOpen ? View.VISIBLE : View.GONE);
        drawerPanelView.bringToFront();
        if (drawerOpen) {
            appendLog("☰ Drawer opened (Side Menu)", false);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (runtime != null) runtime.cleanup();
    }
}
