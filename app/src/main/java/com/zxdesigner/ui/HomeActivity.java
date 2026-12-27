package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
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
import com.zxtemplates.ZxTemplateCatalog;

import java.util.List;

/**
 * Screen 4 — Smart Material 3 Home Dashboard:
 * - Compact Header
 * - Single clean Create New Project hero card
 * - Compact Recent Projects list (with Sketchware #600+ numeric IDs)
 * - Clean Material 3 Bottom Navigation Bar (Home | Templates | Projects | Settings)
 */
public class HomeActivity extends BaseZxActivity {
    private LinearLayout recentContainer;
    private boolean updateChecked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = UiKit.makeRootVertical(this);
        int ph = Responsive.padH(this);

        // Compact Material 3 Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(ph, ColorUtil.dp(this, 12), ph, ColorUtil.dp(this, 10));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_zx_launcher);
        header.addView(logo, new LinearLayout.LayoutParams(ColorUtil.dp(this, 34), ColorUtil.dp(this, 34)));

        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        brandCol.setPadding(ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 8), 0);
        TextView bt = UiKit.label(this, "ZX Designer", Responsive.safeSp(this, 17f), Color.WHITE, true);
        brandCol.addView(bt);
        TextView sub = UiKit.label(this, "Hi, " + ZxApplication.get().auth().getDisplayName(), Responsive.safeSp(this, 11.5f), UiKit.TEXT_SECONDARY, false);
        brandCol.addView(sub);
        header.addView(brandCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView verBadge = UiKit.badge(this, "v" + BuildConfig.VERSION_NAME, UiKit.NEON);
        verBadge.setTextSize(Responsive.safeSp(this, 10.5f));
        header.addView(verBadge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header);

        // Main Scrollable Body (Create Project + Recent Projects ONLY!)
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ph, ColorUtil.dp(this, 4), ph, ColorUtil.dp(this, 16));

        // Hero Create New Project Card
        LinearLayout createCard = new LinearLayout(this);
        createCard.setOrientation(LinearLayout.VERTICAL);
        int cp = ColorUtil.dp(this, 16);
        createCard.setPadding(cp, cp, cp, cp);
        createCard.setBackground(ColorUtil.gradientRect(
                Color.parseColor("#0D2B1E"), Color.parseColor("#0B1117"),
                ColorUtil.dp(this, 18), ColorUtil.dp(this, 1), Color.parseColor("#5500FF87")));
        createCard.setOnClickListener(v -> startActivity(new Intent(this, CreateAppDetailsActivity.class)));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView pill = UiKit.badge(this, "+ NEW PROJECT", UiKit.NEON);
        pill.setTextSize(Responsive.safeSp(this, 10f));
        heroTop.addView(pill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View sp = new View(this);
        heroTop.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView tplCount = UiKit.label(this, ZxTemplateCatalog.all().size() + " templates", Responsive.safeSp(this, 10.5f), UiKit.CYAN, false);
        heroTop.addView(tplCount);
        createCard.addView(heroTop);

        TextView cTitle = UiKit.label(this, "Create New Project", Responsive.safeSp(this, 19f), Color.WHITE, true);
        cTitle.setPadding(0, ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 3));
        createCard.addView(cTitle);
        createCard.addView(UiKit.label(this, "Visual Canvas • Logic Blocks • Native Java & Compose", Responsive.safeSp(this, 12f), UiKit.TEXT_SECONDARY, false));

        LinearLayout ctaRow = new LinearLayout(this);
        ctaRow.setOrientation(LinearLayout.HORIZONTAL);
        ctaRow.setPadding(0, ColorUtil.dp(this, 12), 0, 0);
        TextView startBtn = UiKit.label(this, "+ Create App", Responsive.safeSp(this, 12.5f), UiKit.NEON_DARK, true);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setBackground(ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 10), 0, 0));
        startBtn.setPadding(ColorUtil.dp(this, 16), ColorUtil.dp(this, 9), ColorUtil.dp(this, 16), ColorUtil.dp(this, 9));
        ctaRow.addView(startBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        createCard.addView(ctaRow);

        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccLp.bottomMargin = ColorUtil.dp(this, 14);
        body.addView(createCard, ccLp);

        // Recent Projects Header Row
        LinearLayout recHead = new LinearLayout(this);
        recHead.setOrientation(LinearLayout.HORIZONTAL);
        recHead.setGravity(Gravity.CENTER_VERTICAL);
        recHead.setPadding(0, ColorUtil.dp(this, 2), 0, ColorUtil.dp(this, 8));
        TextView rl = UiKit.label(this, "RECENT PROJECTS", Responsive.safeSp(this, 11f), UiKit.TEXT_MUTED, true);
        rl.setLetterSpacing(0.06f);
        recHead.addView(rl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView seeAll = UiKit.label(this, "See all ›", Responsive.safeSp(this, 11.5f), UiKit.NEON, true);
        seeAll.setOnClickListener(v -> startActivity(new Intent(this, MyProjectsActivity.class)));
        recHead.addView(seeAll);
        body.addView(recHead);

        recentContainer = new LinearLayout(this);
        recentContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(recentContainer);

        // Compact storage status / 1-tap permission prompt
        boolean hasStorage = com.zxdesigner.util.StoragePermissionHelper.hasStorageAccess(this);
        TextView storageHint = UiKit.label(this,
                hasStorage
                        ? "✓ Saving in /storage/emulated/0/ZX Designer/600+"
                        : "📁 Tap to allow storage permission for visible ZX Designer/600+ folder",
                Responsive.safeSp(this, 10.5f), hasStorage ? UiKit.NEON : UiKit.AMBER, !hasStorage);
        storageHint.setPadding(ColorUtil.dp(this, 4), ColorUtil.dp(this, 8), ColorUtil.dp(this, 4), ColorUtil.dp(this, 8));
        if (!hasStorage) {
            storageHint.setOnClickListener(v -> com.zxdesigner.util.StoragePermissionHelper.requestStorageAccess(this));
        }
        body.addView(storageHint);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Material 3 Bottom Navigation Bar (Home | Templates | Projects | Settings)
        root.addView(UiKit.divider(this));
        root.addView(buildBottomNav());
        setContentView(root);
    }

    private LinearLayout buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(Color.parseColor("#080B10"));
        nav.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 6), ColorUtil.dp(this, 8), ColorUtil.dp(this, 8));

        nav.addView(navItem("⌂", "Home", true, () -> {}));
        nav.addView(navItem("✦", "Templates", false, () -> startActivity(new Intent(this, TemplatesActivity.class))));
        nav.addView(navItem("▢", "Projects", false, () -> startActivity(new Intent(this, MyProjectsActivity.class))));
        nav.addView(navItem("⚙", "Settings", false, () -> startActivity(new Intent(this, SettingsActivity.class))));
        return nav;
    }

    private LinearLayout navItem(String icon, String label, boolean active, Runnable onClick) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(ColorUtil.dp(this, 50));
        item.setOnClickListener(v -> onClick.run());

        TextView pill = new TextView(this);
        pill.setText(icon);
        pill.setGravity(Gravity.CENTER);
        pill.setTextSize(Responsive.safeSp(this, 16f));
        pill.setTextColor(active ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
        pill.setBackground(active ? ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 14), 0, 0) : null);
        pill.setPadding(ColorUtil.dp(this, 16), ColorUtil.dp(this, 2), ColorUtil.dp(this, 16), ColorUtil.dp(this, 2));
        item.addView(pill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextSize(Responsive.safeSp(this, 10.5f));
        lbl.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        lbl.setTextColor(active ? UiKit.NEON : UiKit.TEXT_SECONDARY);
        lbl.setPadding(0, ColorUtil.dp(this, 2), 0, 0);
        item.addView(lbl);

        item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return item;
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
        List<ZxProject> recent = ZxApplication.get().projects().listRecentProjects(5);
        if (recent.isEmpty()) {
            LinearLayout empty = UiKit.makeCard(this, false);
            empty.addView(UiKit.label(this, "No projects yet", Responsive.safeSp(this, 14f), Color.WHITE, true));
            TextView hint = UiKit.label(this, "Tap '+ Create App' or explore Templates below.", Responsive.safeSp(this, 12f), UiKit.TEXT_SECONDARY, false);
            hint.setPadding(0, ColorUtil.dp(this, 3), 0, 0);
            empty.addView(hint);
            recentContainer.addView(empty);
            return;
        }
        for (ZxProject p : recent) {
            LinearLayout c = UiKit.makeCard(this, false);
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            int pad = ColorUtil.dp(this, 12);
            c.setPadding(pad, pad, pad, pad);
            c.setOnClickListener(v -> {
                Intent i = new Intent(this, ProjectHubActivity.class);
                i.putExtra("project_id", p.id);
                startActivity(i);
            });

            TextView icon = new TextView(this);
            icon.setText(p.appName.isEmpty() ? "Z" : p.appName.substring(0, 1).toUpperCase());
            icon.setGravity(Gravity.CENTER);
            icon.setTextColor(UiKit.NEON_DARK);
            icon.setTextSize(Responsive.safeSp(this, 15f));
            icon.setTypeface(Typeface.DEFAULT_BOLD);
            icon.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(p.globalTheme.primaryColor, UiKit.NEON), ColorUtil.dp(this, 11), 0, 0));
            c.addView(icon, new LinearLayout.LayoutParams(ColorUtil.dp(this, 40), ColorUtil.dp(this, 40)));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(ColorUtil.dp(this, 11), 0, ColorUtil.dp(this, 6), 0);
            col.addView(UiKit.label(this, p.appName, Responsive.safeSp(this, 14f), Color.WHITE, true));
            String fw = ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(p.projectFramework) ? "Compose" : "Java";
            col.addView(UiKit.label(this, "#" + p.id + " • " + fw + " • " + p.activities.size() + " screens", Responsive.safeSp(this, 11f), UiKit.TEXT_SECONDARY, false));
            c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            c.addView(UiKit.label(this, "›", Responsive.safeSp(this, 18f), UiKit.TEXT_MUTED, false));
            recentContainer.addView(c);
        }
    }
}
