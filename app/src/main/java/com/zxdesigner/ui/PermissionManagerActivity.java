package com.zxdesigner.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxruntime.ZxPermissionCatalog;
import com.zxruntime.ZxPermissionEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * Connected Permissions Manager (v2.9):
 * Loads all 96 categorized Android permissions straight from compiled zx.jar (ZxPermissionCatalog).
 * Every toggle immediately syncs to project.permissions -> AndroidManifest.xml on build!
 */
public class PermissionManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private String activeCategory = "All";
    private String query = "";
    private LinearLayout catRow;
    private LinearLayout listContainer;
    private TextView countTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        if (project.permissions == null) project.permissions = new ArrayList<>();

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Permissions Manager",
                project.appName + " • Loaded from zx.jar (" + ZxPermissionCatalog.all().size() + ")",
                "Essentials", v -> {
                    ensurePerm("android.permission.INTERNET");
                    ensurePerm("android.permission.ACCESS_NETWORK_STATE");
                    ensurePerm("android.permission.VIBRATE");
                    ensurePerm("android.permission.POST_NOTIFICATIONS");
                    save();
                    renderList();
                    Toast.makeText(this, "Added 4 essential permissions!", Toast.LENGTH_SHORT).show();
                }));
        root.addView(UiKit.divider(this));

        LinearLayout topArea = new LinearLayout(this);
        topArea.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        topArea.setPadding(ph, ColorUtil.dp(this, 10), ph, ColorUtil.dp(this, 6));

        countTv = UiKit.label(this, "", 12f, UiKit.NEON, true);
        countTv.setPadding(0, 0, 0, ColorUtil.dp(this, 6));
        topArea.addView(countTv);

        EditText searchEt = UiKit.makeInput(this, "Search camera, storage, sms, bluetooth...", "", 0);
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString();
                renderList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        topArea.addView(searchEt);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 4));
        catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(catRow);
        topArea.addView(hsv);
        root.addView(topArea);
        root.addView(UiKit.divider(this));

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(ph, ColorUtil.dp(this, 10), ph, ColorUtil.dp(this, 24));
        ScrollView scroll = Responsive.wrapScrollable(this, listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderCategories();
        renderList();
    }

    private void renderCategories() {
        catRow.removeAllViews();
        List<String> cats = new ArrayList<>();
        cats.add("All");
        cats.addAll(ZxPermissionCatalog.categories());
        for (String c : cats) {
            boolean sel = c.equals(activeCategory);
            TextView chip = UiKit.badge(this, c, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            chip.setOnClickListener(v -> {
                activeCategory = c;
                renderCategories();
                renderList();
            });
            catRow.addView(chip, lp);
        }
    }

    private void renderList() {
        listContainer.removeAllViews();
        List<ZxPermissionEntry> items = ZxPermissionCatalog.filter(query, activeCategory);
        countTv.setText("Active in Manifest: " + project.permissions.size() + " • Showing " + items.size() + " / " + ZxPermissionCatalog.all().size());

        for (ZxPermissionEntry e : items) {
            boolean enabled = project.permissions.contains(e.name);
            int riskColor = "DANGEROUS".equals(e.risk) ? UiKit.AMBER
                    : "SPECIAL".equals(e.risk) ? UiKit.RED : UiKit.NEON;

            LinearLayout card = UiKit.makeCard(this, enabled);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(0, 0, ColorUtil.dp(this, 8), 0);

            LinearLayout titleRow = new LinearLayout(this);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            titleRow.addView(UiKit.label(this, e.title, 14f, Color.WHITE, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            titleRow.addView(UiKit.badge(this, e.risk + " • API " + e.minSdk, riskColor));
            col.addView(titleRow);

            col.addView(UiKit.label(this, e.name, 10.5f, UiKit.CYAN, false));
            col.addView(UiKit.label(this, e.description, 11.5f, UiKit.TEXT_SECONDARY, false));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Switch sw = new Switch(this);
            sw.setChecked(enabled);
            sw.setOnCheckedChangeListener((btn, checked) -> {
                if (checked) ensurePerm(e.name);
                else project.permissions.remove(e.name);
                save();
                countTv.setText("Active in Manifest: " + project.permissions.size() + " • Showing " + items.size() + " / " + ZxPermissionCatalog.all().size());
            });
            row.addView(sw);
            row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
            card.addView(row);
            listContainer.addView(card);
        }
    }

    private void ensurePerm(String name) {
        if (!project.permissions.contains(name)) project.permissions.add(name);
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
        ZxApplication.get().projects().syncSourceFolder(project);
    }
}
