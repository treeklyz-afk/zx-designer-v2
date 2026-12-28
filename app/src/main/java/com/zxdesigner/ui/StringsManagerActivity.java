package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Strings & Values Manager (v2.9):
 * Edit app_name, app_description, and custom res/values/strings.xml key/value pairs.
 */
public class StringsManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private LinearLayout listArea;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        if (project.customStrings == null) project.customStrings = new LinkedHashMap<>();

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Strings Manager",
                "res/values/strings.xml", "+ Add", v -> showAddDialog()));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 24));

        // Core app strings
        LinearLayout core = UiKit.makeCard(this, true);
        core.addView(UiKit.label(this, "Core App Strings", 15.5f, Color.WHITE, true));
        EditText nameEt = UiKit.makeInput(this, "app_name", project.appName, 0);
        EditText descEt = UiKit.makeInput(this, "app_description", project.description, 0);
        core.addView(UiKit.sectionLabel(this, "app_name"));
        core.addView(nameEt);
        core.addView(UiKit.sectionLabel(this, "app_description"));
        core.addView(descEt);
        core.addView(UiKit.primaryButton(this, "Save Core Strings", v -> {
            String nm = nameEt.getText().toString().trim();
            if (!nm.isEmpty()) project.appName = nm;
            project.description = descEt.getText().toString().trim();
            save();
            Toast.makeText(this, "Saved to strings.xml!", Toast.LENGTH_SHORT).show();
        }));
        body.addView(core);

        body.addView(UiKit.sectionLabel(this, "Custom String Resources"));
        listArea = new LinearLayout(this);
        listArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(listArea);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderCustomStrings();
    }

    private void renderCustomStrings() {
        listArea.removeAllViews();
        if (project.customStrings.isEmpty()) {
            LinearLayout empty = UiKit.makeCard(this, false);
            empty.addView(UiKit.label(this, "No custom strings yet", 14f, Color.WHITE, true));
            empty.addView(UiKit.label(this, "Tap '+ Add' to create string keys exported into res/values/strings.xml.", 12f, UiKit.TEXT_SECONDARY, false));
            listArea.addView(empty);
            return;
        }
        for (Map.Entry<String, String> e : new LinkedHashMap<>(project.customStrings).entrySet()) {
            LinearLayout card = UiKit.makeCard(this, false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(UiKit.label(this, "@string/" + e.getKey(), 13f, UiKit.CYAN, true));
            col.addView(UiKit.label(this, e.getValue(), 12.5f, Color.WHITE, false));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = UiKit.badge(this, "✕", UiKit.RED);
            del.setOnClickListener(v -> {
                project.customStrings.remove(e.getKey());
                save();
                renderCustomStrings();
            });
            row.addView(del);
            card.addView(row);
            listArea.addView(card);
        }
    }

    private void showAddDialog() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        ll.setPadding(p, p, p, p);
        EditText keyEt = UiKit.makeInput(this, "key_name (lowercase_underscore)", "", 0);
        EditText valEt = UiKit.makeInput(this, "String value", "", 0);
        ll.addView(keyEt);
        ll.addView(valEt);
        new AlertDialog.Builder(this)
                .setTitle("Add Custom String")
                .setView(ll)
                .setPositiveButton("Add", (d, w) -> {
                    String k = keyEt.getText().toString().trim().toLowerCase().replaceAll("[^a-z0-9_]", "_");
                    if (k.isEmpty() || Character.isDigit(k.charAt(0))) k = "str_" + k;
                    project.customStrings.put(k, valEt.getText().toString());
                    save();
                    renderCustomStrings();
                }).setNegativeButton("Cancel", null).show();
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
        ZxApplication.get().projects().syncSourceFolder(project);
    }
}
