package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Color;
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
import com.zxdesigner.library.DependencyResolver;
import com.zxdesigner.library.LibraryManagerActivity;
import com.zxdesigner.logic.LogicBlockActivity;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.theme.ThemeEditorActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.io.File;
import java.util.List;

/**
 * Bold Material 3 Project Workspace Hub with Sketchware folder path (#600+), Logic Blocks,
 * smart Missing Dependency banner, framework switcher, and prominent Build APK button.
 */
public class ProjectHubActivity extends BaseZxActivity {
    private String projectId;
    private ZxProject project;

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
        root.addView(UiKit.makeTopBar(this, project.appName,
                "#" + project.id + " • " + project.packageName,
                "Build APK", v -> open(BuildApkActivity.class)));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 26));

        // Bold Hero Workspace Card
        LinearLayout hero = UiKit.makeCard(this, true);
        LinearLayout badges = new LinearLayout(this);
        badges.setOrientation(LinearLayout.HORIZONTAL);
        badges.addView(UiKit.badge(this, "ZX Designer/" + project.id + "/", UiKit.NEON));
        String fw = ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework) ? "Compose" : "Native Java";
        TextView fwBadge = UiKit.badge(this, fw, UiKit.CYAN);
        LinearLayout.LayoutParams fbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fbp.leftMargin = ColorUtil.dp(this, 8);
        badges.addView(fwBadge, fbp);
        hero.addView(badges);

        TextView heroTitle = UiKit.label(this, project.appName, 22f, Color.WHITE, true);
        heroTitle.setPadding(0, ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 2));
        hero.addView(heroTitle);

        TextView stats = UiKit.label(this,
                project.activities.size() + " Screens • " + project.totalWidgetCount() + " Widgets • " + project.backend.displayLabel(),
                13f, UiKit.TEXT_SECONDARY, false);
        stats.setPadding(0, 0, 0, ColorUtil.dp(this, 14));
        hero.addView(stats);

        TextView openCanvas = UiKit.primaryButton(this, "Open Visual Canvas", v -> {
            ZxActivitySpec start = project.findStartActivity();
            Intent i = new Intent(this, CanvasDesignerActivity.class);
            i.putExtra("project_id", project.id);
            if (start != null) i.putExtra("activity_id", start.id);
            startActivity(i);
        });
        TextView previewBtn = UiKit.secondaryButton(this, "▶ Live Preview", v -> open(ScreenPreviewActivity.class));
        hero.addView(UiKit.makeResponsivePair(this, openCanvas, previewBtn, 1.3f, 0.9f));
        body.addView(hero);

        // Smart Missing Dependencies Alert Banner
        List<DependencyResolver.Suggestion> missing = DependencyResolver.detectMissing(project);
        if (!missing.isEmpty()) {
            LinearLayout depBanner = new LinearLayout(this);
            depBanner.setOrientation(LinearLayout.HORIZONTAL);
            depBanner.setGravity(Gravity.CENTER_VERTICAL);
            int p = ColorUtil.dp(this, 14);
            depBanner.setPadding(p, p, p, p);
            depBanner.setBackground(ColorUtil.roundRect(Color.parseColor("#2A220E"), ColorUtil.dp(this, 16), ColorUtil.dp(this, 1), UiKit.AMBER));
            LinearLayout.LayoutParams dblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dblp.bottomMargin = ColorUtil.dp(this, 12);
            depBanner.setLayoutParams(dblp);
            depBanner.setOnClickListener(v -> open(LibraryManagerActivity.class));
            depBanner.addView(UiKit.label(this, "⚠ " + missing.size() + " recommended dependency(s) missing — tap to add", 12.5f, UiKit.AMBER, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            depBanner.addView(UiKit.label(this, "Fix ›", 13f, UiKit.AMBER, true));
            body.addView(depBanner);
        }

        body.addView(UiKit.sectionLabel(this, "Design & Logic"));
        addRow(body, "Logic Blocks (Sketchware)", "Visual event blocks: Toast, Nav, API, Firebase", "{}", UiKit.NEON, () -> {
            ZxActivitySpec start = project.findStartActivity();
            Intent i = new Intent(this, LogicBlockActivity.class);
            i.putExtra("project_id", project.id);
            if (start != null) i.putExtra("activity_id", start.id);
            startActivity(i);
        });
        addRow(body, "Code Viewer & Editor", "Inspect, edit & copy generated Java/Kotlin/XML", "</>", UiKit.CYAN,
                () -> open(com.zxdesigner.codegen.CodeViewerActivity.class));
        addRow(body, "Activity Manager", "Add, rename, duplicate, set start screen", "▤", UiKit.CYAN, () -> open(ActivityManagerActivity.class));
        addRow(body, "Background & Theme", "Colors, gradients, animations & typography", "◈", UiKit.PURPLE, () -> open(ThemeEditorActivity.class));
        addRow(body, "App Details & Framework", "Icon, package, version, Java / Compose", "ⓘ", UiKit.CYAN, () -> open(CreateAppDetailsActivity.class));

        body.addView(UiKit.sectionLabel(this, "Integrations & Assets"));
        addRow(body, "Backend & Ads Manager", "Firebase, Supabase, AdMob, Unity (" + project.backend.displayLabel() + ")", "⚡", UiKit.ORANGE, () -> open(BackendManagerActivity.class));
        addRow(body, "Interactive Setup Guide", "Step-by-step guide: Login → DB → Ads → Build", "🧭", UiKit.NEON, () -> open(com.zxdesigner.backend.SetupGuideActivity.class));
        addRow(body, "Permissions Manager (zx.jar)", "96 categorized Android permissions (" + (project.permissions != null ? project.permissions.size() : 0) + " ON)", "🛡", UiKit.NEON, () -> open(PermissionManagerActivity.class));
        addRow(body, "Snippets & Imports (zx.jar)", "37 Firebase, Supabase, REST & UI code snippets", "{}", UiKit.CYAN, () -> open(SnippetManagerActivity.class));
        addRow(body, "Strings & Values Manager", "Edit app_name, description & custom strings.xml", "Aa", UiKit.PURPLE, () -> open(StringsManagerActivity.class));
        addRow(body, "Library & Maven Manager", "Pre-bundled offline deps, Maven, AAR & SO (" + project.libraries.size() + ")", "◫", UiKit.AMBER, () -> open(LibraryManagerActivity.class));
        addRow(body, "Screen & Asset Manager", "Images, 1,200 icons, fonts, APIs & permissions", "🖼", UiKit.CYAN, () -> open(AssetManagerActivity.class));

        body.addView(UiKit.sectionLabel(this, "Build & Release"));
        addRow(body, "Generate APK (Auto-Fixer)", "9-stage build, ECJ 4.6.1, D8, logs & signing", "🚀", UiKit.NEON, () -> open(BuildApkActivity.class));
        addRow(body, "Diagnostics", "Validate nav, backend keys & arm64 toolchain", "✓", UiKit.NEON, () -> open(DiagnosticsActivity.class));
        addRow(body, "Settings (18 Toggles)", "Canvas, Build, Error Log, Editor & SDK options", "⚙", UiKit.CYAN, () -> startActivity(new Intent(this, SettingsActivity.class)));
        addRow(body, "Export Source ZIP", "Gradle + GitHub Actions + offline zx_build.sh", "⤓", UiKit.TEXT_PRIMARY, this::exportZip);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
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
                File src = ZxApplication.get().projects().getProjectSrcFolder(project.id);
                ProjectCodeGenerator.generateProject(this, project, src);
                File zip = new File(getFilesDir(), "exports/" + project.id + "_" + project.appName.toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_zx.zip");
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

        c.addView(UiKit.iconBadge(this, glyph, color, 46));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ColorUtil.dp(this, 14), 0, ColorUtil.dp(this, 6), 0);
        col.addView(UiKit.label(this, title, 15.5f, Color.WHITE, true));
        col.addView(UiKit.label(this, sub, 12f, UiKit.TEXT_SECONDARY, false));
        c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(UiKit.label(this, "›", 22f, UiKit.TEXT_MUTED, false));
        parent.addView(c);
    }
}
