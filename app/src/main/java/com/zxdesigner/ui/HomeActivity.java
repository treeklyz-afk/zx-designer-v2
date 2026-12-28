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
import com.zxdesigner.util.StoragePermissionHelper;
import com.zxdesigner.util.UiKit;
import com.zxtemplates.ZxTemplateCatalog;

import java.util.List;

/**
 * Screen 4 — Bold Material 3 Home Dashboard:
 * - Clean header with rounded ZX logo & version pill
 * - Auto-prompts friendly storage permission on open (once per session)
 * - Hero Create New Project card + 10-templates badge
 * - Live Recent Projects list (Sketchware #600+ numeric IDs)
 * - Bold Material 3 Bottom Navigation Bar (Home | Templates | Projects | Settings)
 */
public class HomeActivity extends BaseZxActivity {
    private LinearLayout recentContainer;
    private TextView storageHint;
    private boolean updateChecked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = UiKit.makeRootVertical(this);
        int ph = Responsive.padH(this);

        // Bold Material 3 Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Color.parseColor("#070A0F"));
        header.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_zx_launcher);
        logo.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        int lpPad = ColorUtil.dp(this, 4);
        logo.setPadding(lpPad, lpPad, lpPad, lpPad);
        header.addView(logo, new LinearLayout.LayoutParams(ColorUtil.dp(this, 44), ColorUtil.dp(this, 44)));

        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        brandCol.setPadding(ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 8), 0);
        brandCol.addView(UiKit.label(this, "ZX Designer", 19.5f, Color.WHITE, true));
        brandCol.addView(UiKit.label(this, "Welcome, " + ZxApplication.get().auth().getDisplayName(), 12.5f, UiKit.TEXT_SECONDARY, false));
        header.addView(brandCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView verBadge = UiKit.badge(this, "✓ v" + BuildConfig.VERSION_NAME, UiKit.NEON);
        verBadge.setOnClickListener(v -> startActivity(new Intent(this, com.zxdesigner.diagnostics.DiagnosticsActivity.class)));
        header.addView(verBadge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header);
        root.addView(UiKit.divider(this));

        // Main Scrollable Body
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 20));

        // Bold Hero Create New Project Card
        LinearLayout createCard = new LinearLayout(this);
        createCard.setOrientation(LinearLayout.VERTICAL);
        int cp = ColorUtil.dp(this, 20);
        createCard.setPadding(cp, cp, cp, cp);
        createCard.setBackground(ColorUtil.gradientRect(
                Color.parseColor("#0F3624"), Color.parseColor("#0C131A"),
                ColorUtil.dp(this, 22), ColorUtil.dp(this, 1), Color.parseColor("#8800FF87")));
        createCard.setOnClickListener(v -> startActivity(new Intent(this, CreateAppDetailsActivity.class)));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        heroTop.addView(UiKit.badge(this, "✦ NO-CODE STUDIO", UiKit.NEON));
        View sp = new View(this);
        heroTop.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView tplCount = UiKit.label(this, ZxTemplateCatalog.all().size() + " Templates ›", 12f, UiKit.CYAN, true);
        tplCount.setOnClickListener(v -> startActivity(new Intent(this, TemplatesActivity.class)));
        heroTop.addView(tplCount);
        createCard.addView(heroTop);

        TextView cTitle = UiKit.label(this, "Create New Project", 24f, Color.WHITE, true);
        cTitle.setPadding(0, ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 2));
        createCard.addView(cTitle);
        TextView cSub = UiKit.label(this, "Visual Canvas • Logic Blocks • Auto-Fixer • Real APK Build", 13f, UiKit.TEXT_SECONDARY, false);
        createCard.addView(cSub);

        View heroWave = com.zxdesigner.util.GifView.create(this, "anim/zx_welcome_hero.gif", ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams hwLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ColorUtil.dp(this, 56));
        hwLp.topMargin = ColorUtil.dp(this, 6);
        hwLp.bottomMargin = ColorUtil.dp(this, 10);
        createCard.addView(heroWave, hwLp);

        createCard.addView(UiKit.makeResponsivePair(this,
                UiKit.primaryButton(this, "+ Create App", v -> startActivity(new Intent(this, CreateAppDetailsActivity.class))),
                UiKit.secondaryButton(this, "Templates (" + ZxTemplateCatalog.all().size() + ")", v -> startActivity(new Intent(this, TemplatesActivity.class))),
                1.2f, 1f));

        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccLp.bottomMargin = ColorUtil.dp(this, 14);
        body.addView(createCard, ccLp);

        // Live Storage Permission Status Card
        storageHint = new TextView(this);
        storageHint.setTextSize(Responsive.safeSp(this, 12.5f));
        storageHint.setTypeface(Typeface.DEFAULT_BOLD);
        int shPad = ColorUtil.dp(this, 14);
        storageHint.setPadding(shPad, ColorUtil.dp(this, 12), shPad, ColorUtil.dp(this, 12));
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shLp.bottomMargin = ColorUtil.dp(this, 8);
        storageHint.setLayoutParams(shLp);
        body.addView(storageHint);

        // Recent Projects Header Row
        LinearLayout recHead = new LinearLayout(this);
        recHead.setOrientation(LinearLayout.HORIZONTAL);
        recHead.setGravity(Gravity.CENTER_VERTICAL);
        recHead.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 10));
        TextView rl = UiKit.label(this, "RECENT PROJECTS", 11.5f, UiKit.TEXT_MUTED, true);
        rl.setLetterSpacing(0.08f);
        recHead.addView(rl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView seeAll = UiKit.label(this, "See all ›", 13f, UiKit.NEON, true);
        seeAll.setOnClickListener(v -> startActivity(new Intent(this, MyProjectsActivity.class)));
        recHead.addView(seeAll);
        body.addView(recHead);

        recentContainer = new LinearLayout(this);
        recentContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(recentContainer);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bold Material 3 Bottom Navigation Bar
        root.addView(UiKit.divider(this));
        root.addView(buildBottomNav());
        setContentView(root);

        // Friendly storage permission prompt right after app opens
        root.post(() -> StoragePermissionHelper.promptOnLaunchIfNeeded(this));
    }

    private LinearLayout buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(Color.parseColor("#070A0F"));
        nav.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 8), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10));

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
        item.setMinimumHeight(ColorUtil.dp(this, 56));
        item.setOnClickListener(v -> onClick.run());

        TextView pill = new TextView(this);
        pill.setText(icon);
        pill.setGravity(Gravity.CENTER);
        pill.setTextSize(Responsive.safeSp(this, 18f));
        pill.setTextColor(active ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
        pill.setBackground(active ? ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 16), 0, 0) : null);
        pill.setPadding(ColorUtil.dp(this, 18), ColorUtil.dp(this, 4), ColorUtil.dp(this, 18), ColorUtil.dp(this, 4));
        item.addView(pill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextSize(Responsive.safeSp(this, 11.5f));
        lbl.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        lbl.setTextColor(active ? UiKit.NEON : UiKit.TEXT_SECONDARY);
        lbl.setPadding(0, ColorUtil.dp(this, 3), 0, 0);
        item.addView(lbl);

        item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return item;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStorageBanner();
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

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        StoragePermissionHelper.handlePermissionResult(this, requestCode, grantResults, () -> {
            ZxApplication.get().projects().refreshStorageRoot();
            refreshStorageBanner();
            refreshRecent();
        });
    }

    private void refreshStorageBanner() {
        boolean hasStorage = StoragePermissionHelper.hasStorageAccess(this);
        if (hasStorage) {
            storageHint.setText("✓ Storage Ready: /storage/emulated/0/ZX Designer/600+");
            storageHint.setTextColor(UiKit.NEON);
            storageHint.setBackground(ColorUtil.roundRect(Color.parseColor("#0D261A"), ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), Color.parseColor("#4400FF87")));
            storageHint.setOnClickListener(null);
        } else {
            storageHint.setText("📁 Tap to grant Storage Permission (saves to ZX Designer/600+)");
            storageHint.setTextColor(UiKit.AMBER);
            storageHint.setBackground(ColorUtil.roundRect(Color.parseColor("#2A210D"), ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.AMBER));
            storageHint.setOnClickListener(v -> StoragePermissionHelper.requestStorageAccess(this));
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
        List<ZxProject> recent = ZxApplication.get().projects().listRecentProjects(6);
        if (recent.isEmpty()) {
            LinearLayout empty = UiKit.makeCard(this, false);
            empty.addView(UiKit.label(this, "No projects yet", 16f, Color.WHITE, true));
            TextView hint = UiKit.label(this, "Tap '+ Create App' or pick one of the 10 curated Templates above.", 13f, UiKit.TEXT_SECONDARY, false);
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
            icon.setTextSize(Responsive.safeSp(this, 18f));
            icon.setTypeface(Typeface.DEFAULT_BOLD);
            icon.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(p.globalTheme.primaryColor, UiKit.NEON), ColorUtil.dp(this, 14), 0, 0));
            c.addView(icon, new LinearLayout.LayoutParams(ColorUtil.dp(this, 48), ColorUtil.dp(this, 48)));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(ColorUtil.dp(this, 14), 0, ColorUtil.dp(this, 8), 0);
            col.addView(UiKit.label(this, p.appName, 16f, Color.WHITE, true));
            String fw = ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(p.projectFramework) ? "Compose" : "Java";
            col.addView(UiKit.label(this, "#" + p.id + " • " + fw + " • " + p.activities.size() + " screens • " + p.backend.displayLabel(),
                    12f, UiKit.TEXT_SECONDARY, false));
            c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            c.addView(UiKit.label(this, "›", 22f, UiKit.TEXT_MUTED, false));
            recentContainer.addView(c);
        }
    }
}
