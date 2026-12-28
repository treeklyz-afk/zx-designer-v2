package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.BuildConfig;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.builder.ToolchainManager;
import com.zxdesigner.firebase.ZxFirebaseManager;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxdesigner.util.ZxPrefs;
import com.zxruntime.ZxRuntimeInfo;

import java.io.File;

/**
 * Upgraded Settings Screen (v2.9) with 18 connected, working toggles across
 * Designer, Build Engine, Code Editor, Backend & Security, and Storage —
 * plus Account, Firebase Updates, Bug Report, Toolchain & zx.jar SDK info.
 */
public class SettingsActivity extends BaseZxActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Settings", "18 connected toggles • SDK • Cloud",
                "Reset", v -> new AlertDialog.Builder(this)
                        .setTitle("Reset all toggles?")
                        .setMessage("Restore all 18 Studio preferences to their recommended defaults.")
                        .setPositiveButton("Reset", (d, w) -> {
                            ZxPrefs.resetAll(this);
                            Toast.makeText(this, "Settings restored!", Toast.LENGTH_SHORT).show();
                            recreate();
                        }).setNegativeButton("Cancel", null).show()));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 28));

        // 1. Account Card
        body.addView(UiKit.sectionLabel(this, "Account"));
        LinearLayout acc = UiKit.makeCard(this, false);
        acc.addView(UiKit.label(this, ZxApplication.get().auth().getDisplayName(), 16f, Color.WHITE, true));
        TextView em = UiKit.label(this, ZxApplication.get().auth().getEmail() +
                (ZxApplication.get().auth().isGuest() ? " (Guest Mode)" : " (Signed In)"), 12.5f, UiKit.TEXT_SECONDARY, false);
        em.setPadding(0, ColorUtil.dp(this, 2), 0, ColorUtil.dp(this, 12));
        acc.addView(em);
        acc.addView(UiKit.secondaryButton(this, "Sign Out / Switch Account", v -> {
            ZxApplication.get().firebase().signOut();
            ZxApplication.get().auth().signOut();
            Intent i = new Intent(this, WelcomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            finish();
        }));
        body.addView(acc);

        // 2. Canvas & UI Designer Toggles (6 toggles)
        body.addView(UiKit.sectionLabel(this, "Canvas & UI Designer"));
        LinearLayout uiCard = UiKit.makeCard(this, false);
        addToggle(uiCard, "📐", "Show Grid Guides", "Display alignment grid inside Visual Canvas", ZxPrefs.SHOW_GRID, true, UiKit.NEON);
        addToggle(uiCard, "🧲", "Snap Widgets to Grid", "Auto-align dragged widgets to 8dp grid", ZxPrefs.SNAP_TO_GRID, true, UiKit.NEON);
        addToggle(uiCard, "💾", "Auto-Save on Edit", "Automatically persist Canvas & Logic changes", ZxPrefs.AUTO_SAVE, true, UiKit.CYAN);
        addToggle(uiCard, "📳", "Haptic Feedback", "Subtle vibration when adding/moving widgets", ZxPrefs.HAPTIC_FEEDBACK, true, UiKit.PURPLE);
        addToggle(uiCard, "✨", "Smooth Animations", "Enable Splash & transition animations", ZxPrefs.SMOOTH_ANIMATIONS, true, UiKit.CYAN);
        addToggle(uiCard, "🌑", "Dark-Neon Dialog Style", "Use modern Material dark-neon popups", ZxPrefs.DARK_NEON_DIALOGS, true, UiKit.NEON);
        body.addView(uiCard);

        // 3. Build Engine & Error Log Toggles (4 toggles)
        body.addView(UiKit.sectionLabel(this, "Build Engine & Compiler"));
        LinearLayout buildCard = UiKit.makeCard(this, true);
        addToggle(buildCard, "✦", "Auto-Fixer Before Build", "Auto-repair package, start screen & DEX perms", ZxPrefs.AUTO_FIX_BEFORE_BUILD, true, UiKit.NEON);
        addToggle(buildCard, "🚨", "Auto-Open Error Log on Fail", "Launch selectable Error Log screen if build fails", ZxPrefs.AUTO_OPEN_ERROR_LOG, true, UiKit.RED);
        addToggle(buildCard, "🗜", "Enable R8 Optimization", "Shrink bytecode for smaller release APKs", ZxPrefs.ENABLE_R8, false, UiKit.AMBER);
        addToggle(buildCard, "📜", "Verbose Build Logs", "Show detailed ECJ/D8 timing & classpath logs", ZxPrefs.VERBOSE_BUILD_LOGS, true, UiKit.CYAN);
        body.addView(buildCard);

        // 4. Backend & Security Toggles (2 toggles)
        body.addView(UiKit.sectionLabel(this, "Backend & Security"));
        LinearLayout secCard = UiKit.makeCard(this, false);
        addToggle(secCard, "⚡", "Auto-Generate Backend Helpers", "Auto-create Firebase/Supabase/REST Java helpers", ZxPrefs.AUTO_BACKEND_HELPERS, true, UiKit.ORANGE);
        addToggle(secCard, "🛡", "Strict Security Key Guard", "Block private keys & Supabase service_role keys", ZxPrefs.STRICT_KEY_GUARD, true, UiKit.AMBER);
        body.addView(secCard);

        // 5. Code Editor & Live Preview Toggles (4 toggles)
        body.addView(UiKit.sectionLabel(this, "Code Editor & Live Preview"));
        LinearLayout edCard = UiKit.makeCard(this, false);
        addToggle(edCard, "🔢", "Show Line Numbers", "Display line-number gutter in Code Editor", ZxPrefs.EDITOR_LINE_NUMBERS, true, UiKit.CYAN);
        addToggle(edCard, "↩", "Word Wrap in Editor", "Wrap long Java/XML lines to fit phone width", ZxPrefs.EDITOR_WORD_WRAP, false, UiKit.PURPLE);
        addToggle(edCard, "🖥", "Live Console in Preview", "Show real-time block execution logs in Preview", ZxPrefs.LIVE_PREVIEW_CONSOLE, true, UiKit.NEON);
        addToggle(edCard, "⚠", "Confirm Before Delete", "Ask confirmation before deleting screens/widgets", ZxPrefs.CONFIRM_DELETE, true, UiKit.AMBER);
        body.addView(edCard);

        // 6. Storage & SDK Pack Toggles (2 toggles = 18 total!)
        body.addView(UiKit.sectionLabel(this, "Storage & ZX Runtime SDK"));
        LinearLayout stTog = UiKit.makeCard(this, false);
        addToggle(stTog, "📁", "Auto-Sync Sketchware Folder", "Mirror project files to ZX Designer/600/", ZxPrefs.AUTO_SYNC_STORAGE, true, UiKit.NEON);
        addToggle(stTog, "📦", "Include zx.jar / zx.aar Pack", "Bundle ZX Runtime catalog & helpers in exports", ZxPrefs.INCLUDE_ZX_RUNTIME, true, UiKit.CYAN);
        body.addView(stTog);

        // ZX Runtime SDK Info Card
        LinearLayout sdkCard = UiKit.makeCard(this, false);
        sdkCard.addView(UiKit.label(this, "ZX Runtime SDK v" + ZxRuntimeInfo.VERSION + " (zx.jar / zx.aar)", 15f, Color.WHITE, true));
        sdkCard.addView(UiKit.label(this,
                "Loaded directly from zx.jar: " + ZxRuntimeInfo.TOTAL_PERMISSIONS + " Android Permissions • "
                        + ZxRuntimeInfo.TOTAL_SNIPPETS + " Snippets & Imports • 44 Curated Blocks • 1,056 Widgets",
                12f, UiKit.NEON, false));
        TextView clearCacheBtn = UiKit.secondaryButton(this, "🧹 Clear Temporary Build Cache", v -> {
            clearDir(new File(getCodeCacheDir(), "zx_dex_opt"));
            clearDir(new File(getCacheDir(), "zx_tmp"));
            Toast.makeText(this, "Build cache cleared!", Toast.LENGTH_SHORT).show();
        });
        ((LinearLayout.LayoutParams) clearCacheBtn.getLayoutParams()).topMargin = ColorUtil.dp(this, 10);
        sdkCard.addView(clearCacheBtn);
        body.addView(sdkCard);

        // Firebase + Updates + Bug Report Card
        ZxFirebaseManager fb = ZxApplication.get().firebase();
        body.addView(UiKit.sectionLabel(this, "Firebase Cloud & Support"));
        LinearLayout fbCard = UiKit.makeCard(this, fb.isReady());
        fbCard.addView(UiKit.label(this, fb.isReady() ? "Firebase Connected ✓" : "Firebase Offline", 15.5f, Color.WHITE, true));
        TextView fbInfo = UiKit.label(this,
                "Project: " + (fb.getProjectId().isEmpty() ? "N/A" : fb.getProjectId())
                        + "\nStatus: " + fb.getInitStatus()
                        + (fb.getRegisteredPackages().isEmpty() ? "" : "\nRegistered pkgs: " + fb.getRegisteredPackages()),
                12f, UiKit.TEXT_SECONDARY, false);
        fbInfo.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 12));
        fbCard.addView(fbInfo);

        fbCard.addView(UiKit.primaryButton(this, "Check for App Updates", v -> {
            Toast.makeText(this, "Checking Firebase for updates...", Toast.LENGTH_SHORT).show();
            fb.checkForUpdates((ok, info, msg) -> runOnUiThread(() -> {
                if (ok && info != null && info.hasUpdate) {
                    new AlertDialog.Builder(this)
                            .setTitle("Update v" + info.latestVersionName)
                            .setMessage(info.releaseNotes)
                            .setPositiveButton("Download", (d, w) -> {
                                if (!info.downloadUrl.isEmpty()) {
                                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)));
                                }
                            })
                            .setNegativeButton("Later", null)
                            .show();
                } else {
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                }
            }));
        }));
        fbCard.addView(UiKit.secondaryButton(this, "Report a Bug / Feedback", v ->
                startActivity(new Intent(this, BugReportActivity.class))));
        body.addView(fbCard);

        // Sketchware-style Storage Permission Card
        body.addView(UiKit.sectionLabel(this, "Project Folder Storage"));
        LinearLayout stCard = UiKit.makeCard(this, com.zxdesigner.util.StoragePermissionHelper.hasStorageAccess(this));
        boolean hasSt = com.zxdesigner.util.StoragePermissionHelper.hasStorageAccess(this);
        stCard.addView(UiKit.label(this, hasSt ? "Public Storage Active ✓" : "Grant Storage Permission", 15f, Color.WHITE, true));
        TextView stDesc = UiKit.label(this,
                "Active folder: " + com.zxdesigner.util.StoragePermissionHelper.describeActiveLocation(this)
                        + "\nStores projects as 600, 601, 602... with project.json, logic.json, assets/ & src/.",
                12f, UiKit.TEXT_SECONDARY, false);
        stDesc.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 10));
        stCard.addView(stDesc);
        if (!hasSt) {
            stCard.addView(UiKit.primaryButton(this, "Grant Storage Access (All Files)", v ->
                    com.zxdesigner.util.StoragePermissionHelper.requestStorageAccess(this)));
        }
        body.addView(stCard);

        // Bundled Toolchain Inspector
        body.addView(UiKit.sectionLabel(this, "Bundled Offline APK Toolchain"));
        ToolchainManager tc = ZxApplication.get().toolchain();
        ToolchainManager.ToolchainManifest tm = tc.loadManifest();
        LinearLayout tcCard = UiKit.makeCard(this, false);
        tcCard.addView(UiKit.label(this, "Bundle v" + tm.bundleVersion + " • Compile SDK " + tm.compileSdk, 15f, Color.WHITE, true));
        tcCard.addView(UiKit.label(this, "Device ABIs: " + tc.getDeviceAbis(), 12f, UiKit.CYAN, false));
        TextView note = UiKit.label(this, tm.notes != null ? tm.notes : "Ready", 12f, UiKit.TEXT_SECONDARY, false);
        note.setPadding(0, ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 10));
        tcCard.addView(note);

        for (ToolchainManager.ToolEntry t : tm.tools) {
            boolean ok = tc.assetExists(t.path);
            TextView line = UiKit.label(this,
                    (ok ? "✓ " : "✕ ") + t.name + " v" + t.version + " (" + ColorUtil.formatBytes(t.sizeBytes) + ")",
                    12f, ok ? UiKit.TEXT_PRIMARY : UiKit.RED, false);
            line.setPadding(0, ColorUtil.dp(this, 3), 0, ColorUtil.dp(this, 3));
            tcCard.addView(line);
        }
        tcCard.addView(UiKit.primaryButton(this, "Extract & Verify Toolchain", v -> new Thread(() -> {
            try {
                tc.extractAll(null);
                runOnUiThread(() -> Toast.makeText(this, "All toolchain files extracted & verified!", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start()));
        body.addView(tcCard);

        // About
        body.addView(UiKit.sectionLabel(this, "Display & About"));
        LinearLayout about = UiKit.makeCard(this, false);
        about.addView(UiKit.label(this, "ZX Designer v" + BuildConfig.VERSION_NAME, 15f, Color.WHITE, true));
        about.addView(UiKit.label(this,
                "Viewport: " + Responsive.screenWidthDp(this) + "×" + Responsive.screenHeightDp(this) + "dp • Font scale: "
                        + String.format("%.2fx", Responsive.fontScale(this))
                        + "\nNative Java + Jetpack Compose project generation supported.",
                12f, UiKit.TEXT_SECONDARY, false));
        body.addView(about);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void addToggle(LinearLayout parent, String glyph, String title, String sub,
                           String prefKey, boolean defaultVal, int accent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = ColorUtil.dp(this, 8);
        row.setPadding(p, p, p, p);
        row.setBackground(ColorUtil.roundRect(Color.parseColor("#0B0F15"),
                ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), ColorUtil.parseSafe("#1F2836", UiKit.STROKE)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = ColorUtil.dp(this, 7);
        row.setLayoutParams(rlp);

        row.addView(UiKit.iconBadge(this, glyph, accent, 36));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 8), 0);
        col.addView(UiKit.label(this, title, 13.5f, Color.WHITE, true));
        col.addView(UiKit.label(this, sub, 11f, UiKit.TEXT_MUTED, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(ZxPrefs.get(this, prefKey, defaultVal));
        sw.setOnCheckedChangeListener((btn, checked) -> {
            ZxPrefs.set(this, prefKey, checked);
            if (ZxPrefs.hapticFeedback(this)) {
                row.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            }
        });
        row.addView(sw);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        parent.addView(row);
    }

    private void clearDir(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list != null) {
            for (File f : list) {
                if (f.isDirectory()) clearDir(f);
                f.delete();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        com.zxdesigner.util.StoragePermissionHelper.handlePermissionResult(this, requestCode, grantResults, this::recreate);
    }
}
