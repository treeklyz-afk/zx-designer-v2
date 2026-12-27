package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.BuildConfig;
import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.firebase.ZxFirebaseManager;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.List;

/**
 * Screen 4 — Clean Responsive Home Dashboard showing ONLY:
 * Create New Design, My Projects, Templates, Recent Projects, Settings.
 * Checks Firebase RTDB silently for in-app updates.
 */
public class HomeActivity extends BaseZxActivity {
    private LinearLayout recentContainer;
    private boolean updateChecked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = UiKit.makeRootVertical(this);

        // Minimal clean top header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int ph = Responsive.padH(this);
        header.setPadding(ph, ColorUtil.dp(this, 16), ph, ColorUtil.dp(this, 12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_zx_launcher);
        header.addView(logo, new LinearLayout.LayoutParams(ColorUtil.dp(this, 38), ColorUtil.dp(this, 38)));

        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        brandCol.setPadding(ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 8), 0);
        brandCol.addView(UiKit.label(this, "ZX Designer", 19f, Color.WHITE, true));
        brandCol.addView(UiKit.label(this, "Hi, " + ZxApplication.get().auth().getDisplayName(), 12.5f, UiKit.TEXT_SECONDARY, false));
        header.addView(brandCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        header.addView(UiKit.badge(this, "v" + BuildConfig.VERSION_NAME, UiKit.NEON));
        root.addView(header);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ph, ColorUtil.dp(this, 6), ph, ColorUtil.dp(this, 24));

        // 1. Create New Design (primary hero card)
        LinearLayout createCard = UiKit.makeCard(this, true);
        createCard.setOnClickListener(v -> startActivity(new Intent(this, CreateAppDetailsActivity.class)));
        createCard.addView(UiKit.badge(this, "+ NEW PROJECT", UiKit.NEON));
        TextView cTitle = UiKit.label(this, "Create New Design", 22f, Color.WHITE, true);
        cTitle.setPadding(0, ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 4));
        createCard.addView(cTitle);
        createCard.addView(UiKit.label(this, "Native Java or Jetpack Compose • Wizard → Canvas → APK", 13f, UiKit.TEXT_SECONDARY, false));
        body.addView(createCard);

        // Row: 2. My Projects & 3. Templates (stacks vertically on narrow phones / huge font!)
        LinearLayout myProjCard = makeModuleTile("My Projects", "Open & manage apps", "▢", UiKit.CYAN,
                () -> startActivity(new Intent(this, MyProjectsActivity.class)));
        LinearLayout tplCard = makeModuleTile("Templates", "Starter app layouts", "✦", UiKit.PURPLE,
                () -> startActivity(new Intent(this, TemplatesActivity.class)));
        LinearLayout pair = UiKit.makeResponsivePair(this, myProjCard, tplCard, 1f, 1f);
        LinearLayout.LayoutParams pairLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pairLp.bottomMargin = ColorUtil.dp(this, 12);
        body.addView(pair, pairLp);

        // 4. Recent Projects
        body.addView(UiKit.sectionLabel(this, "Recent Projects"));
        recentContainer = new LinearLayout(this);
        recentContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(recentContainer);

        // 5. Settings
        LinearLayout settingsCard = UiKit.makeCard(this, false);
        settingsCard.setOrientation(LinearLayout.HORIZONTAL);
        settingsCard.setGravity(Gravity.CENTER_VERTICAL);
        settingsCard.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        TextView gear = UiKit.label(this, "⚙", 20f, UiKit.TEXT_PRIMARY, true);
        gear.setPadding(0, 0, ColorUtil.dp(this, 12), 0);
        settingsCard.addView(gear);
        LinearLayout scCol = new LinearLayout(this);
        scCol.setOrientation(LinearLayout.VERTICAL);
        scCol.addView(UiKit.label(this, "Settings", 15.5f, Color.WHITE, true));
        scCol.addView(UiKit.label(this, "Firebase, updates, bug report & toolchain", 12.5f, UiKit.TEXT_SECONDARY, false));
        settingsCard.addView(scCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        settingsCard.addView(UiKit.label(this, "›", 22f, UiKit.TEXT_MUTED, false));
        body.addView(settingsCard);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshRecent();
        if (!updateChecked) {
            updateChecked = true;
            ZxApplication.get().firebase().checkForUpdates((reachable, info, msg) -> {
                if (reachable && info != null && info.hasUpdate && !isFinishing()) {
                    runOnUiThread(() -> showUpdateDialog(info));
                }
            });
        }
    }

    private void showUpdateDialog(ZxFirebaseManager.UpdateInfo info) {
        new AlertDialog.Builder(this)
                .setTitle("Update Available: v" + info.latestVersionName)
                .setMessage(info.releaseNotes)
                .setCancelable(!info.forceUpdate)
                .setPositiveButton("Update Now", (d, w) -> {
                    if (info.downloadUrl != null && !info.downloadUrl.isEmpty()) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))); }
                        catch (Exception e) { Toast.makeText(this, "Cannot open URL", Toast.LENGTH_SHORT).show(); }
                    }
                })
                .setNegativeButton(info.forceUpdate ? null : "Later", null)
                .show();
    }

    private void refreshRecent() {
        recentContainer.removeAllViews();
        List<ZxProject> recent = ZxApplication.get().projects().listRecentProjects(4);
        if (recent.isEmpty()) {
            LinearLayout empty = UiKit.makeCard(this, false);
            empty.addView(UiKit.label(this, "No projects yet", 15f, Color.WHITE, true));
            TextView hint = UiKit.label(this, "Tap 'Create New Design' or pick a starter from Templates.", 12.5f, UiKit.TEXT_SECONDARY, false);
            hint.setPadding(0, ColorUtil.dp(this, 4), 0, 0);
            empty.addView(hint);
            recentContainer.addView(empty);
            return;
        }
        for (ZxProject p : recent) {
            LinearLayout c = UiKit.makeCard(this, false);
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.setOnClickListener(v -> {
                Intent i = new Intent(this, ProjectHubActivity.class);
                i.putExtra("project_id", p.id);
                startActivity(i);
            });
            TextView icon = new TextView(this);
            icon.setText(p.appName.isEmpty() ? "Z" : p.appName.substring(0, 1).toUpperCase());
            icon.setGravity(Gravity.CENTER);
            icon.setTextColor(UiKit.NEON_DARK);
            icon.setTextSize(17f);
            icon.setTypeface(Typeface.DEFAULT_BOLD);
            icon.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(p.globalTheme.primaryColor, UiKit.NEON), ColorUtil.dp(this, 11), 0, 0));
            c.addView(icon, new LinearLayout.LayoutParams(ColorUtil.dp(this, 44), ColorUtil.dp(this, 44)));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(ColorUtil.dp(this, 12), 0, 0, 0);
            col.addView(UiKit.label(this, p.appName, 15f, Color.WHITE, true));
            col.addView(UiKit.label(this, p.packageName + " • " + p.activities.size() + " screens", 12f, UiKit.TEXT_SECONDARY, false));
            c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            c.addView(UiKit.label(this, "›", 22f, UiKit.TEXT_MUTED, false));
            recentContainer.addView(c);
        }
    }

    private LinearLayout makeModuleTile(String title, String sub, String glyph, int color, Runnable onClick) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        c.setPadding(p, p, p, p);
        c.setMinimumHeight(ColorUtil.dp(this, 96));
        c.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.STROKE));
        c.setOnClickListener(v -> onClick.run());
        c.addView(UiKit.label(this, glyph, 22f, color, true));
        TextView t = UiKit.label(this, title, 15.5f, Color.WHITE, true);
        t.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 2));
        c.addView(t);
        c.addView(UiKit.label(this, sub, 12.5f, UiKit.TEXT_SECONDARY, false));
        return c;
    }
}
