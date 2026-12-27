package com.zxdesigner.ui;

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
import com.zxdesigner.activity.ActivityManagerActivity;
import com.zxdesigner.backend.BackendManagerActivity;
import com.zxdesigner.builder.BuildApkActivity;
import com.zxdesigner.canvas.CanvasDesignerActivity;
import com.zxdesigner.codegen.ProjectCodeGenerator;
import com.zxdesigner.diagnostics.DiagnosticsActivity;
import com.zxdesigner.library.LibraryManagerActivity;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.theme.ThemeEditorActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.io.File;

/**
 * Clean Project Workspace Hub — every module opens on its own dedicated screen.
 * Includes prominent Generate APK button inside the project editor.
 */
public class ProjectHubActivity extends BaseZxActivity {
    private String projectId;
    private ZxProject project;
    private TextView statsTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        projectId = getIntent().getStringExtra("project_id");
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        project = ZxApplication.get().projects().loadProject(projectId);
        if (project == null) {
            Toast.makeText(this, "Project not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        buildUi();
    }

    private void buildUi() {
        project = ZxApplication.get().projects().loadProject(projectId);
        if (project == null) return;

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, project.appName, project.packageName + " • v" + project.versionName,
                "Build APK", v -> open(BuildApkActivity.class)));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        body.setPadding(p, p, p, p);

        // Quick action hero card
        LinearLayout hero = UiKit.makeCard(this, true);
        hero.addView(UiKit.badge(this, "PROJECT WORKSPACE", UiKit.NEON));
        statsTv = UiKit.label(this,
                project.activities.size() + " Activities  •  " + project.totalWidgetCount() + " Widgets  •  " + project.backend.displayLabel(),
                13.5f, UiKit.TEXT_SECONDARY, false);
        statsTv.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 12));
        hero.addView(statsTv);

        LinearLayout heroBtns = new LinearLayout(this);
        heroBtns.setOrientation(LinearLayout.HORIZONTAL);
        TextView openCanvas = UiKit.primaryButton(this, "Open Canvas Designer", v -> {
            ZxActivitySpec start = project.findStartActivity();
            Intent i = new Intent(this, CanvasDesignerActivity.class);
            i.putExtra("project_id", project.id);
            if (start != null) i.putExtra("activity_id", start.id);
            startActivity(i);
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
        lp1.rightMargin = ColorUtil.dp(this, 8);
        heroBtns.addView(openCanvas, lp1);

        TextView previewBtn = UiKit.secondaryButton(this, "▶ Preview", v -> open(ScreenPreviewActivity.class));
        heroBtns.addView(previewBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        hero.addView(heroBtns);
        body.addView(hero);

        body.addView(UiKit.sectionLabel(this, "Design Modules"));
        addRow(body, "Activity Manager", "Add, rename, duplicate, set start screen", "▤", UiKit.NEON, () -> open(ActivityManagerActivity.class));
        addRow(body, "Background & Theme", "Colors, gradients, animations & typography", "◈", UiKit.PURPLE, () -> open(ThemeEditorActivity.class));
        addRow(body, "App Details", "Icon, package name, version & description", "ⓘ", UiKit.CYAN, () -> open(CreateAppDetailsActivity.class));

        body.addView(UiKit.sectionLabel(this, "Integrations & Assets"));
        addRow(body, "Backend Manager", "Firebase, Supabase, REST API (" + project.backend.displayLabel() + ")", "⚡", UiKit.ORANGE, () -> open(BackendManagerActivity.class));
        addRow(body, "Screen & Asset Manager", "Images, icons, fonts, APIs & permissions", "🖼", UiKit.CYAN, () -> open(AssetManagerActivity.class));
        addRow(body, "Library Manager", "AAR, JAR, SO & Maven dependencies (" + project.libraries.size() + ")", "◫", UiKit.AMBER, () -> open(LibraryManagerActivity.class));

        body.addView(UiKit.sectionLabel(this, "Build & Release"));
        addRow(body, "Generate APK", "9-stage build, live logs, signing & verification", "🚀", UiKit.NEON, () -> open(BuildApkActivity.class));
        addRow(body, "Diagnostics", "Validate nav targets, backend keys & toolchain ABI", "✓", UiKit.CYAN, () -> open(DiagnosticsActivity.class));
        addRow(body, "Export Source ZIP", "Gradle + GitHub Actions + portable zx_build.sh", "⤓", UiKit.TEXT_PRIMARY, this::exportZip);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void open(Class<?> cls) {
        Intent i = new Intent(this, cls);
        i.putExtra("project_id", projectId);
        startActivity(i);
    }

    private void exportZip() {
        Toast.makeText(this, "Generating project ZIP...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                File src = new File(getFilesDir(), "builds/" + project.id + "/export_src");
                ProjectCodeGenerator.generateProject(this, project, src);
                File zip = new File(getFilesDir(), "exports/" + project.appName.toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_zx_source.zip");
                ProjectCodeGenerator.zipDirectory(src, zip);
                runOnUiThread(() -> UiKit.shareFile(this, zip, "application/zip", "Share ZX Project ZIP"));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void addRow(LinearLayout parent, String title, String sub, String glyph, int color, Runnable click) {
        LinearLayout c = UiKit.makeCard(this, false);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setOnClickListener(v -> click.run());

        TextView g = new TextView(this);
        g.setText(glyph);
        g.setGravity(Gravity.CENTER);
        g.setTextSize(17f);
        g.setTypeface(Typeface.DEFAULT_BOLD);
        g.setTextColor(color);
        g.setBackground(ColorUtil.roundRect(Color.argb(32, Color.red(color), Color.green(color), Color.blue(color)), ColorUtil.dp(this, 10), 0, 0));
        c.addView(g, new LinearLayout.LayoutParams(ColorUtil.dp(this, 40), ColorUtil.dp(this, 40)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ColorUtil.dp(this, 12), 0, 0, 0);
        col.addView(UiKit.label(this, title, 15f, Color.WHITE, true));
        col.addView(UiKit.label(this, sub, 12f, UiKit.TEXT_SECONDARY, false));
        c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(UiKit.label(this, "›", 22f, UiKit.TEXT_MUTED, false));
        parent.addView(c);
    }
}
