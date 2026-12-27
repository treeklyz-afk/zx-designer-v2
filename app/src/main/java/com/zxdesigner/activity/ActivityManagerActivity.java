package com.zxdesigner.activity;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.canvas.CanvasDesignerActivity;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 8 — Activity Manager.
 * Manage default & custom activities: enable/disable, include, set start, rename,
 * duplicate, delete, configure navigation, open Canvas. Does NOT force Login or Splash.
 */
public class ActivityManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private boolean wizardMode = false;
    private LinearLayout listContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        wizardMode = getIntent().getBooleanExtra("wizard_mode", false);
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Activity Manager",
                wizardMode ? "Step 4 of 4 • Choose Screens" : project.appName,
                wizardMode ? "Open Canvas →" : "Validate", v -> {
                    if (wizardMode) {
                        ZxActivitySpec start = project.findStartActivity();
                        if (start == null) {
                            Toast.makeText(this, "Enable at least one start activity.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Intent i = new Intent(this, CanvasDesignerActivity.class);
                        i.putExtra("project_id", project.id);
                        i.putExtra("activity_id", start.id);
                        startActivity(i);
                    } else {
                        validateAll();
                    }
                }));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = com.zxdesigner.util.Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 24));

        body.addView(UiKit.primaryButton(this, "+ CREATE NEW ACTIVITY", v -> showCreateDialog()));
        body.addView(UiKit.label(this, "Choose which screens to include. Login & Splash are optional.", 12.5f, UiKit.TEXT_SECONDARY, false));
        body.addView(UiKit.sectionLabel(this, "Project Activities"));

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(listContainer);

        ScrollView scroll = com.zxdesigner.util.Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (project != null) {
            ZxProject reloaded = ZxApplication.get().projects().loadProject(project.id);
            if (reloaded != null) { project = reloaded; renderList(); }
        }
    }

    private void renderList() {
        listContainer.removeAllViews();
        for (ZxActivitySpec a : project.activities) {
            LinearLayout c = UiKit.makeCard(this, a.isStartActivity);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout titles = new LinearLayout(this);
            titles.setOrientation(LinearLayout.VERTICAL);
            titles.addView(UiKit.label(this, a.displayTitle + "  (" + a.name + ")", 15f, Color.WHITE, true));
            titles.addView(UiKit.label(this, a.type + " • " + a.widgets.size() + " widgets" + (a.isStartActivity ? " • START" : ""),
                    11.5f, a.isStartActivity ? UiKit.NEON : UiKit.TEXT_SECONDARY, a.isStartActivity));
            top.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Switch en = new Switch(this);
            en.setChecked(a.enabled && a.included);
            en.setOnCheckedChangeListener((btn, checked) -> {
                a.enabled = checked;
                a.included = checked;
                save();
                renderList();
            });
            top.addView(en);
            c.addView(top);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, ColorUtil.dp(this, 10), 0, 0);

            TextView canvasBtn = actionChip("Canvas", UiKit.NEON, UiKit.NEON_DARK, () -> {
                Intent i = new Intent(this, CanvasDesignerActivity.class);
                i.putExtra("project_id", project.id);
                i.putExtra("activity_id", a.id);
                startActivity(i);
            });
            TextView startBtn = actionChip(a.isStartActivity ? "★ Start" : "Set Start",
                    UiKit.CARD_ALT, a.isStartActivity ? UiKit.NEON : UiKit.TEXT_PRIMARY, () -> {
                        for (ZxActivitySpec other : project.activities) other.isStartActivity = false;
                        a.isStartActivity = true;
                        a.enabled = true;
                        a.included = true;
                        save();
                        renderList();
                    });
            TextView moreBtn = actionChip("Options ▾", UiKit.CARD_ALT, UiKit.TEXT_PRIMARY, () -> showOptions(a));

            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            l1.rightMargin = ColorUtil.dp(this, 6);
            actions.addView(canvasBtn, l1);
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            l2.rightMargin = ColorUtil.dp(this, 6);
            actions.addView(startBtn, l2);
            actions.addView(moreBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
            c.addView(actions);
            listContainer.addView(c);
        }
    }

    private void showCreateDialog() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 18);
        ll.setPadding(p, p, p, p);

        EditText nameEt = UiKit.makeInput(this, "Activity name (e.g. OrdersActivity)", "", 0);
        ll.addView(UiKit.label(this, "Activity Name", 12f, UiKit.TEXT_SECONDARY, true));
        ll.addView(nameEt);

        ll.addView(UiKit.label(this, "Activity Type", 12f, UiKit.TEXT_SECONDARY, true));
        Spinner typeSp = new Spinner(this);
        typeSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ActivityTemplates.getActivityTypes()));
        ll.addView(typeSp);

        EditText bgEt = UiKit.makeInput(this, "Background HEX (e.g. #060608)", "#060608", 0);
        ll.addView(UiKit.label(this, "Background Color", 12f, UiKit.TEXT_SECONDARY, true));
        ll.addView(bgEt);

        new AlertDialog.Builder(this)
                .setTitle("Create New Activity")
                .setView(ll)
                .setPositiveButton("Create", (d, w) -> {
                    String rawName = nameEt.getText().toString().trim();
                    if (rawName.isEmpty()) rawName = "CustomScreen" + (project.activities.size() + 1);
                    String display = rawName.replace("Activity", "").trim();
                    if (display.isEmpty()) display = rawName;
                    String type = typeSp.getSelectedItem().toString();
                    ZxActivitySpec created = ActivityTemplates.createByType(rawName.replaceAll("\\s+", ""), display, type, false);
                    String bg = bgEt.getText().toString().trim();
                    if (ColorUtil.isValidHex(bg)) {
                        created.useCustomTheme = true;
                        created.themeOverride.backgroundColor = bg.startsWith("#") ? bg : "#" + bg;
                    }
                    project.activities.add(created);
                    save();
                    renderList();
                    Toast.makeText(this, "Created " + created.name, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showOptions(ZxActivitySpec a) {
        String[] opts = new String[]{"Rename", "Duplicate", "Configure Default Navigation", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(a.displayTitle)
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        EditText et = UiKit.makeInput(this, "New name", a.displayTitle, 0);
                        new AlertDialog.Builder(this).setTitle("Rename Activity").setView(et)
                                .setPositiveButton("Save", (dd, ww) -> {
                                    String nv = et.getText().toString().trim();
                                    if (!nv.isEmpty()) {
                                        a.displayTitle = nv;
                                        a.name = nv.replaceAll("[^a-zA-Z0-9]", "") + "Activity";
                                        save(); renderList();
                                    }
                                }).setNegativeButton("Cancel", null).show();
                    } else if (which == 1) {
                        ZxActivitySpec copy = a.deepCopy(a.name + "Copy");
                        project.activities.add(copy);
                        save(); renderList();
                    } else if (which == 2) {
                        String[] names = new String[project.activities.size() + 1];
                        names[0] = "None";
                        for (int i = 0; i < project.activities.size(); i++) names[i + 1] = project.activities.get(i).displayTitle;
                        new AlertDialog.Builder(this).setTitle("Default Next Screen")
                                .setItems(names, (dd, idx) -> {
                                    a.defaultNavTargetId = idx == 0 ? "" : project.activities.get(idx - 1).id;
                                    save();
                                    Toast.makeText(this, "Navigation updated", Toast.LENGTH_SHORT).show();
                                }).show();
                    } else if (which == 3) {
                        if (project.activities.size() <= 1) {
                            Toast.makeText(this, "Project must keep at least 1 activity.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        project.activities.remove(a);
                        save(); renderList();
                    }
                }).show();
    }

    private void validateAll() {
        ZxActivitySpec start = project.findStartActivity();
        if (start == null) {
            Toast.makeText(this, "ERROR: No enabled start activity!", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "✓ Valid! Start: " + start.name + " | Active: " + countEnabled() + " screens.", Toast.LENGTH_SHORT).show();
        }
    }

    private int countEnabled() {
        int c = 0;
        for (ZxActivitySpec a : project.activities) if (a.enabled && a.included) c++;
        return c;
    }

    private TextView actionChip(String label, int bg, int fg, Runnable click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(fg);
        tv.setBackground(ColorUtil.roundRect(bg, ColorUtil.dp(this, 8), ColorUtil.dp(this, 1), UiKit.STROKE));
        tv.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 7), ColorUtil.dp(this, 8), ColorUtil.dp(this, 7));
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
    }
}
