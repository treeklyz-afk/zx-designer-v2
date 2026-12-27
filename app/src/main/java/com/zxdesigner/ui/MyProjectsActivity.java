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

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.StoragePermissionHelper;
import com.zxdesigner.util.UiKit;

import java.util.List;

/**
 * Screen — My Projects with bold Material 3 cards, Sketchware #600+ folder labels, and quick actions.
 */
public class MyProjectsActivity extends BaseZxActivity {
    private LinearLayout listContainer;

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
            TextView sub = UiKit.label(this, "Start fresh or pick one of the 10 curated templates.", 13f, UiKit.TEXT_SECONDARY, false);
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
            TextView dup = miniBtn("Duplicate", UiKit.CARD_ALT, UiKit.TEXT_PRIMARY, () -> {
                ZxApplication.get().projects().duplicateProject(p.id);
                Toast.makeText(this, "Project duplicated", Toast.LENGTH_SHORT).show();
                reload();
            });
            TextView del = miniBtn("Delete", Color.parseColor("#2A1215"), UiKit.RED, () ->
                    new AlertDialog.Builder(this)
                            .setTitle("Delete Project")
                            .setMessage("Delete '" + p.appName + "' permanently?")
                            .setPositiveButton("Delete", (d, w) -> {
                                ZxApplication.get().projects().deleteProject(p.id);
                                reload();
                            })
                            .setNegativeButton("Cancel", null)
                            .show());

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f);
            lp.rightMargin = ColorUtil.dp(this, 8);
            actions.addView(open, lp);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp2.rightMargin = ColorUtil.dp(this, 8);
            actions.addView(dup, lp2);
            actions.addView(del, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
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
        tv.setTextSize(Responsive.safeSp(this, 13f));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(fg);
        tv.setMinHeight(ColorUtil.dp(this, 44));
        tv.setBackground(ColorUtil.roundRect(bg, ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        tv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 10), ColorUtil.dp(this, 10), ColorUtil.dp(this, 10));
        tv.setOnClickListener(v -> click.run());
        return tv;
    }
}
