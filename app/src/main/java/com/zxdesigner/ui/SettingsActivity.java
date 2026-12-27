package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.BuildConfig;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.builder.ToolchainManager;
import com.zxdesigner.firebase.ZxFirebaseManager;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

public class SettingsActivity extends BaseZxActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Settings", "Firebase, updates, bugs & toolchain", null, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 16), ph, ColorUtil.dp(this, 24));

        // Account Card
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

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        com.zxdesigner.util.StoragePermissionHelper.handlePermissionResult(this, requestCode, grantResults, this::recreate);
    }
}
