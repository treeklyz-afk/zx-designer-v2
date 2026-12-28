package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.data.ProjectBackupManager;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.StoragePermissionHelper;
import com.zxdesigner.util.UiKit;

import java.io.File;
import java.util.List;

/**
 * My Projects with bold Material 3 cards, Sketchware #600+ folder labels,
 * and full .zx.zip Backup Export / Import support.
 */
public class MyProjectsActivity extends BaseZxActivity {
    private LinearLayout listContainer;

    private final ActivityResultLauncher<String[]> importPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                Toast.makeText(this, "Importing project backup...", Toast.LENGTH_SHORT).show();
                new Thread(() -> {
                    try {
                        ZxProject imported = ProjectBackupManager.importBackup(this, ZxApplication.get().projects(), uri);
                        runOnUiThread(() -> {
                            Toast.makeText(this, "✓ Imported #" + imported.id + " (" + imported.appName + ")", Toast.LENGTH_LONG).show();
                            reload();
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "My Projects", "Folder: " + StoragePermissionHelper.describeActiveLocation(this), "+ New",
                v -> startActivity(new Intent(this, CreateAppDetailsActivity.class))));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 24));

        body.addView(UiKit.secondaryButton(this, "⤒  Import Project Backup (.zx.zip)", v ->
                importPicker.launch(new String[]{"application/zip", "application/octet-stream", "*/*"})));

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(listContainer);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        listContainer.removeAllViews();
        List<ZxProject> projects = ZxApplication.get().projects().listProjects();
        if (projects.isEmpty()) {
            LinearLayout c = UiKit.makeCard(this, true);
            c.addView(UiKit.label(this, "No projects yet", 18f, Color.WHITE, true));
            TextView sub = UiKit.label(this, "Start fresh, pick one of the 10 templates, or import a .zx.zip backup.", 13f, UiKit.TEXT_SECONDARY, false);
            sub.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 14));
            c.addView(sub);
            c.addView(UiKit.makeResponsivePair(this,
                    UiKit.primaryButton(this, "+ Create App", v -> startActivity(new Intent(this, CreateAppDetailsActivity.class))),
                    UiKit.secondaryButton(this, "Browse Templates", v -> startActivity(new Intent(this, TemplatesActivity.class))),
                    1f, 1f));
            listContainer.addView(c);
            return;
        }
        for (ZxProject p : projects) {
            LinearLayout c = UiKit.makeCard(this, false);
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView badge = new TextView(this);
            badge.setText(p.appName.isEmpty() ? "Z" : p.appName.substring(0, 1).toUpperCase());
            badge.setGravity(Gravity.CENTER);
            badge.setTextSize(Responsive.safeSp(this, 20f));
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setTextColor(UiKit.NEON_DARK);
            badge.setBackground(ColorUtil.roundRect(ColorUtil.parseSafe(p.globalTheme.primaryColor, UiKit.NEON), ColorUtil.dp(this, 14), 0, 0));
            top.addView(badge, new LinearLayout.LayoutParams(ColorUtil.dp(this, 50), ColorUtil.dp(this, 50)));

            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.VERTICAL);
            meta.setPadding(ColorUtil.dp(this, 14), 0, 0, 0);
            meta.addView(UiKit.label(this, p.appName, 17f, Color.WHITE, true));
            meta.addView(UiKit.label(this, "#" + p.id + " • " + p.packageName + " • v" + p.versionName, 12f, UiKit.TEXT_SECONDARY, false));
            meta.addView(UiKit.label(this, p.activities.size() + " screens • " + p.totalWidgetCount() + " widgets • " + p.backend.displayLabel(),
                    11.5f, UiKit.CYAN, false));
            top.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            c.addView(top);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, ColorUtil.dp(this, 14), 0, 0);

            TextView open = miniBtn("Open", UiKit.NEON, UiKit.NEON_DARK, () -> {
                Intent i = new Intent(this, ProjectHubActivity.class);
                i.putExtra("project_id", p.id);
                startActivity(i);
            });
            TextView backup = miniBtn("Backup", UiKit.CARD_ALT, UiKit.CYAN, () -> new Thread(() -> {
                try {
                    File zip = ProjectBackupManager.exportBackup(this, ZxApplication.get().projects(), p);
                    runOnUiThread(() -> UiKit.shareFile(this, zip, "application/zip", "Share Project Backup (.zx.zip)"));
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start());
            TextView dup = miniBtn("Dup", UiKit.CARD_ALT, UiKit.TEXT_PRIMARY, () -> {
                ZxApplication.get().projects().duplicateProject(p.id);
                Toast.makeText(this, "Project duplicated", Toast.LENGTH_SHORT).show();
                reload();
            });
            TextView del = miniBtn("Del", Color.parseColor("#2A1215"), UiKit.RED, () ->
                    new AlertDialog.Builder(this)
                            .setTitle("Delete Project")
                            .setMessage("Delete '" + p.appName + "' permanently?")
                            .setPositiveButton("Delete", (d, w) -> {
                                ZxApplication.get().projects().deleteProject(p.id);
                                reload();
                            })
                            .setNegativeButton("Cancel", null)
                            .show());

            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f);
            lp1.rightMargin = ColorUtil.dp(this, 6);
            actions.addView(open, lp1);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp2.rightMargin = ColorUtil.dp(this, 6);
            actions.addView(backup, lp2);
            LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f);
            lp3.rightMargin = ColorUtil.dp(this, 6);
            actions.addView(dup, lp3);
            actions.addView(del, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.75f));
            c.addView(actions);

            c.setOnClickListener(v -> {
                Intent i = new Intent(this, ProjectHubActivity.class);
                i.putExtra("project_id", p.id);
                startActivity(i);
            });
            listContainer.addView(c);
        }
    }

    private TextView miniBtn(String text, int bg, int fg, Runnable click) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(Responsive.safeSp(this, 12.5f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(fg);
        tv.setMinHeight(ColorUtil.dp(this, 44));
        tv.setBackground(ColorUtil.roundRect(bg, ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        tv.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 8), ColorUtil.dp(this, 8), ColorUtil.dp(this, 8));
        tv.setOnClickListener(v -> click.run());
        return tv;
    }
}
