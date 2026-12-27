package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxApiEndpointSpec;
import com.zxdesigner.model.ZxAssetSpec;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 12 — Screen & Asset Manager.
 * Dedicated manager tabs for Activities, Widgets, Images, Icons, Fonts,
 * Backgrounds, Libraries, APIs, and Permissions.
 */
public class AssetManagerActivity extends BaseZxActivity {
    private static final String[] TABS = new String[]{
            "Images", "Icons", "Fonts", "Backgrounds", "Activities", "Widgets", "Libraries", "APIs", "Permissions"
    };

    private ZxProject project;
    private String activeTab = "Images";
    private LinearLayout tabRow, contentArea;

    private final ActivityResultLauncher<String> filePicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && project != null) {
                    String type = "Icons".equals(activeTab) ? ZxAssetSpec.TYPE_ICON
                            : "Fonts".equals(activeTab) ? ZxAssetSpec.TYPE_FONT
                            : "Backgrounds".equals(activeTab) ? ZxAssetSpec.TYPE_BACKGROUND
                            : ZxAssetSpec.TYPE_IMAGE;
                    String path = ZxApplication.get().projects().importUriToProjectAssets(
                            project.id, uri, type.toLowerCase() + "_asset", type);
                    project = ZxApplication.get().projects().loadProject(project.id);
                    if (!path.isEmpty()) Toast.makeText(this, "Imported to " + activeTab, Toast.LENGTH_SHORT).show();
                    renderContent();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Asset Manager", project.appName, null, null));
        root.addView(UiKit.divider(this));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#0B0E13"));
        hsv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10), ColorUtil.dp(this, 8));
        tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(tabRow);
        root.addView(hsv);

        ScrollView scroll = new ScrollView(this);
        contentArea = new LinearLayout(this);
        contentArea.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        contentArea.setPadding(p, p, p, p);
        scroll.addView(contentArea);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderTabs();
        renderContent();
    }

    private void renderTabs() {
        tabRow.removeAllViews();
        for (String t : TABS) {
            boolean sel = t.equals(activeTab);
            TextView tv = new TextView(this);
            tv.setText(t);
            tv.setTextSize(12f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(sel ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
            tv.setBackground(ColorUtil.roundRect(sel ? UiKit.NEON : UiKit.CARD, ColorUtil.dp(this, 9), ColorUtil.dp(this, 1), sel ? UiKit.NEON : UiKit.STROKE));
            tv.setPadding(ColorUtil.dp(this, 12), ColorUtil.dp(this, 7), ColorUtil.dp(this, 12), ColorUtil.dp(this, 7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            tv.setOnClickListener(v -> { activeTab = t; renderTabs(); renderContent(); });
            tabRow.addView(tv, lp);
        }
    }

    private void renderContent() {
        contentArea.removeAllViews();
        switch (activeTab) {
            case "Images":
            case "Icons":
            case "Fonts":
            case "Backgrounds": {
                String type = "Icons".equals(activeTab) ? ZxAssetSpec.TYPE_ICON
                        : "Fonts".equals(activeTab) ? ZxAssetSpec.TYPE_FONT
                        : "Backgrounds".equals(activeTab) ? ZxAssetSpec.TYPE_BACKGROUND
                        : ZxAssetSpec.TYPE_IMAGE;
                String mime = "Fonts".equals(activeTab) ? "*/*" : "image/*";
                if ("Icons".equals(activeTab)) {
                    contentArea.addView(UiKit.primaryButton(this, "✦ Browse 1,200 Icon Pack (icon.pack.zip)", v ->
                            com.zxdesigner.icons.IconPickerDialog.show(this, (item, vectorXml) -> {
                                try {
                                    java.io.File dir = ZxApplication.get().projects().getProjectAssetsFolder(project.id);
                                    java.io.File out = new java.io.File(dir, "ic_pack_" + item.name.replace('-', '_') + ".xml");
                                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                                        fos.write(vectorXml.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                                    }
                                    project.assets.add(new ZxAssetSpec("ic_" + item.name, ZxAssetSpec.TYPE_ICON, out.getAbsolutePath(), out.length()));
                                    ZxApplication.get().projects().saveProject(project);
                                    Toast.makeText(this, "Added icon: " + item.name, Toast.LENGTH_SHORT).show();
                                    renderContent();
                                } catch (Exception e) {
                                    Toast.makeText(this, "Icon error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            })));
                    contentArea.addView(UiKit.secondaryButton(this, "+ Import Custom Icon from Gallery", v -> filePicker.launch(mime)));
                } else {
                    contentArea.addView(UiKit.primaryButton(this, "+ Import " + activeTab, v -> filePicker.launch(mime)));
                }
                int count = 0;
                for (ZxAssetSpec a : project.assets) {
                    if (!type.equals(a.type)) continue;
                    count++;
                    LinearLayout c = UiKit.makeCard(this, false);
                    c.addView(UiKit.label(this, a.name, 14.5f, Color.WHITE, true));
                    c.addView(UiKit.label(this, a.type + " • " + ColorUtil.formatBytes(a.sizeBytes), 12f, UiKit.TEXT_SECONDARY, false));
                    contentArea.addView(c);
                }
                if (count == 0) contentArea.addView(UiKit.label(this, "No " + activeTab.toLowerCase() + " imported yet.", 13f, UiKit.TEXT_MUTED, false));
                break;
            }
            case "Activities":
                for (ZxActivitySpec a : project.activities) {
                    LinearLayout c = UiKit.makeCard(this, a.isStartActivity);
                    c.addView(UiKit.label(this, a.displayTitle + " (" + a.name + ")", 15f, Color.WHITE, true));
                    c.addView(UiKit.label(this, a.type + " • " + a.widgets.size() + " widgets • " + (a.enabled ? "Enabled" : "Disabled"), 12f, UiKit.TEXT_SECONDARY, false));
                    contentArea.addView(c);
                }
                break;
            case "Widgets":
                for (ZxActivitySpec a : project.activities) {
                    for (ZxWidgetSpec w : a.widgets) {
                        LinearLayout c = UiKit.makeCard(this, false);
                        c.addView(UiKit.label(this, w.label + "  [" + w.type + "]", 14f, Color.WHITE, true));
                        c.addView(UiKit.label(this, "Screen: " + a.displayTitle + " • " + (int) w.width + "×" + (int) w.height + "dp", 12f, UiKit.TEXT_SECONDARY, false));
                        contentArea.addView(c);
                    }
                }
                break;
            case "Libraries":
                for (ZxLibrarySpec l : project.libraries) {
                    LinearLayout c = UiKit.makeCard(this, false);
                    c.addView(UiKit.label(this, l.name + " [" + l.type + "]", 14.5f, Color.WHITE, true));
                    c.addView(UiKit.label(this, l.validationMessage, 12f, l.compatible ? UiKit.NEON : UiKit.RED, false));
                    contentArea.addView(c);
                }
                if (project.libraries.isEmpty()) contentArea.addView(UiKit.label(this, "No custom libraries added. Open Library Manager to import.", 13f, UiKit.TEXT_MUTED, false));
                break;
            case "APIs":
                contentArea.addView(UiKit.primaryButton(this, "+ Add API Endpoint", v -> showAddApiDialog()));
                for (ZxApiEndpointSpec ep : project.apis) {
                    LinearLayout c = UiKit.makeCard(this, false);
                    c.addView(UiKit.label(this, ep.method + "  " + ep.path, 14f, UiKit.CYAN, true));
                    c.addView(UiKit.label(this, ep.name + " • " + ep.description, 12f, UiKit.TEXT_SECONDARY, false));
                    contentArea.addView(c);
                }
                break;
            case "Permissions":
                contentArea.addView(UiKit.primaryButton(this, "+ Add Android Permission", v -> showAddPermDialog()));
                for (String perm : project.permissions) {
                    LinearLayout c = UiKit.makeCard(this, false);
                    c.addView(UiKit.label(this, perm, 13f, UiKit.TEXT_PRIMARY, true));
                    contentArea.addView(c);
                }
                break;
        }
    }

    private void showAddApiDialog() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 18);
        ll.setPadding(p, p, p, p);
        EditText nameEt = UiKit.makeInput(this, "Endpoint name", "", 0);
        EditText methodEt = UiKit.makeInput(this, "Method (GET/POST/PUT/DELETE)", "GET", 0);
        EditText pathEt = UiKit.makeInput(this, "Path (/api/v1/users)", "/api/v1/", 0);
        ll.addView(nameEt); ll.addView(methodEt); ll.addView(pathEt);
        new AlertDialog.Builder(this).setTitle("Add API Endpoint").setView(ll)
                .setPositiveButton("Add", (d, w) -> {
                    project.apis.add(new ZxApiEndpointSpec(nameEt.getText().toString(), methodEt.getText().toString().toUpperCase(), pathEt.getText().toString(), ""));
                    ZxApplication.get().projects().saveProject(project);
                    renderContent();
                }).setNegativeButton("Cancel", null).show();
    }

    private void showAddPermDialog() {
        String[] common = new String[]{
                "android.permission.CAMERA",
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.POST_NOTIFICATIONS",
                "android.permission.VIBRATE",
                "android.permission.RECORD_AUDIO"
        };
        new AlertDialog.Builder(this).setTitle("Add Permission").setItems(common, (d, i) -> {
            if (!project.permissions.contains(common[i])) {
                project.permissions.add(common[i]);
                ZxApplication.get().projects().saveProject(project);
                renderContent();
            }
        }).show();
    }
}
