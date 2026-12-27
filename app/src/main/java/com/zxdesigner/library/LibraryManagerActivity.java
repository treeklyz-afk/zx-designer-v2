package com.zxdesigner.library;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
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

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.io.File;
import java.util.List;

/**
 * Screen 13 — Library Manager with Smart Dependency Auto-Detector & 1-Tap Maven/JAR Download.
 */
public class LibraryManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private LinearLayout missingArea, listArea;

    private final ActivityResultLauncher<String[]> libFilePicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && project != null) {
                    String path = ZxApplication.get().projects().importUriToProjectAssets(
                            project.id, uri, "custom_lib.jar", "LIB");
                    project = ZxApplication.get().projects().loadProject(project.id);
                    ZxLibrarySpec spec = new ZxLibrarySpec();
                    spec.name = uri.getLastPathSegment() != null ? uri.getLastPathSegment() : "library.jar";
                    spec.type = spec.name.endsWith(".aar") ? ZxLibrarySpec.TYPE_AAR
                            : spec.name.endsWith(".so") ? ZxLibrarySpec.TYPE_SO : ZxLibrarySpec.TYPE_JAR;
                    spec.filePath = path;
                    spec.abi = ZxLibrarySpec.TYPE_SO.equals(spec.type) ? "arm64-v8a" : "universal";
                    LibraryValidator.validate(spec);
                    project.libraries.add(spec);
                    ZxApplication.get().projects().saveProject(project);
                    renderAll();
                    Toast.makeText(this, "Imported & validated " + spec.name, Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Library Manager", "Smart Maven, JAR, AAR & SO", "+ Add", v -> showAddMavenDialog()));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 24));

        body.addView(UiKit.sectionLabel(this, "Pre-Bundled Offline Libraries (Ready)"));
        LinearLayout bundledCard = UiKit.makeCard(this, true);
        bundledCard.addView(UiKit.label(this, "Included inside app — no download needed!", 13.5f, UiKit.NEON, true));
        TextView bundledList = UiKit.label(this,
                "✓ OkHttp 4.12.0 + Okio 3.6.0\n"
                        + "✓ Gson 2.11.0\n"
                        + "✓ Kotlin stdlib 1.9.22\n"
                        + "✓ AndroidX Annotation 1.8.0\n"
                        + "✓ Firebase Auth 23.1.0 AAR\n"
                        + "✓ Firebase Realtime DB 21.0.0 AAR\n"
                        + "✓ Material 3 Components 1.12.0 AAR\n"
                        + "✓ zx-widgets-1000.aar (1,056 widgets)\n"
                        + "✓ zx-templates.jar (14 templates)",
                12f, UiKit.TEXT_PRIMARY, false);
        bundledList.setPadding(0, ColorUtil.dp(this, 6), 0, 0);
        bundledCard.addView(bundledList);
        body.addView(bundledCard);

        body.addView(UiKit.sectionLabel(this, "Recommended / Missing Dependencies"));
        missingArea = new LinearLayout(this);
        missingArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(missingArea);

        body.addView(UiKit.sectionLabel(this, "Add Custom Library"));
        body.addView(UiKit.makeResponsivePair(this,
                UiKit.primaryButton(this, "Upload AAR/JAR/SO", v -> libFilePicker.launch(new String[]{"*/*"})),
                UiKit.secondaryButton(this, "+ Maven Coord", v -> showAddMavenDialog()), 1f, 1f));

        body.addView(UiKit.sectionLabel(this, "Installed Libraries"));
        listArea = new LinearLayout(this);
        listArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(listArea);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderAll();
    }

    private void renderAll() {
        renderMissing();
        renderList();
    }

    private void renderMissing() {
        missingArea.removeAllViews();
        List<DependencyResolver.Suggestion> suggestions = DependencyResolver.detectMissing(project);
        if (suggestions.isEmpty()) {
            LinearLayout ok = UiKit.makeCard(this, true);
            ok.addView(UiKit.label(this, "✓ All recommended dependencies are added!", 13.5f, UiKit.NEON, true));
            missingArea.addView(ok);
            return;
        }
        for (DependencyResolver.Suggestion s : suggestions) {
            LinearLayout c = UiKit.makeCard(this, false);
            c.addView(UiKit.label(this, s.title, 14.5f, Color.WHITE, true));
            c.addView(UiKit.label(this, s.reason + "\n" + s.coordinate, 11.5f, UiKit.TEXT_SECONDARY, false));

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setPadding(0, ColorUtil.dp(this, 8), 0, 0);

            TextView addBtn = UiKit.badge(this, "+ Add", UiKit.NEON);
            addBtn.setOnClickListener(v -> {
                ZxLibrarySpec lib = new ZxLibrarySpec();
                lib.type = ZxLibrarySpec.TYPE_MAVEN;
                lib.coordinate = s.coordinate;
                lib.name = s.title;
                lib.enabled = true;
                LibraryValidator.validate(lib);
                project.libraries.add(lib);
                ZxApplication.get().projects().saveProject(project);
                Toast.makeText(this, "Added " + s.title, Toast.LENGTH_SHORT).show();
                renderAll();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            btns.addView(addBtn, lp);

            if (s.jarDownloadable) {
                TextView dlBtn = UiKit.badge(this, "Download JAR", UiKit.CYAN);
                dlBtn.setOnClickListener(v -> {
                    Toast.makeText(this, "Downloading " + s.title + " JAR...", Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        try {
                            File libsDir = new File(ZxApplication.get().projects().getProjectFolder(project.id), "libs");
                            File jar = DependencyResolver.downloadJarToProject(s, libsDir);
                            ZxLibrarySpec lib = new ZxLibrarySpec();
                            lib.type = ZxLibrarySpec.TYPE_JAR;
                            lib.name = jar.getName();
                            lib.coordinate = s.coordinate;
                            lib.filePath = jar.getAbsolutePath();
                            lib.enabled = true;
                            LibraryValidator.validate(lib);
                            project.libraries.add(lib);
                            ZxApplication.get().projects().saveProject(project);
                            runOnUiThread(() -> {
                                Toast.makeText(this, "Downloaded: " + jar.getName(), Toast.LENGTH_SHORT).show();
                                renderAll();
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> Toast.makeText(this, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                        }
                    }).start();
                });
                LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp2.rightMargin = ColorUtil.dp(this, 6);
                btns.addView(dlBtn, lp2);
            }

            TextView webBtn = UiKit.badge(this, "Maven ↗", UiKit.TEXT_PRIMARY);
            webBtn.setOnClickListener(v -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s.mavenPageUrl()))); }
                catch (Exception e) { Toast.makeText(this, "Cannot open browser", Toast.LENGTH_SHORT).show(); }
            });
            btns.addView(webBtn);
            c.addView(btns);
            missingArea.addView(c);
        }
    }

    private void renderList() {
        listArea.removeAllViews();
        if (project.libraries.isEmpty()) {
            LinearLayout c = UiKit.makeCard(this, false);
            c.addView(UiKit.label(this, "No custom libraries added yet.", 13.5f, UiKit.TEXT_SECONDARY, false));
            listArea.addView(c);
            return;
        }
        for (ZxLibrarySpec lib : project.libraries) {
            LinearLayout c = UiKit.makeCard(this, false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(UiKit.label(this, lib.name + " [" + lib.type + " • " + lib.version + "]", 14f, Color.WHITE, true));
            col.addView(UiKit.label(this, lib.validationMessage, 11.5f, lib.compatible ? UiKit.NEON : UiKit.RED, false));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Switch sw = new Switch(this);
            sw.setChecked(lib.enabled);
            sw.setOnCheckedChangeListener((b, ch) -> {
                lib.enabled = ch;
                ZxApplication.get().projects().saveProject(project);
            });
            row.addView(sw);
            c.addView(row);

            TextView rem = UiKit.label(this, "Remove", 12f, UiKit.RED, true);
            rem.setPadding(0, ColorUtil.dp(this, 8), 0, 0);
            rem.setOnClickListener(v -> {
                project.libraries.remove(lib);
                ZxApplication.get().projects().saveProject(project);
                renderAll();
            });
            c.addView(rem);
            listArea.addView(c);
        }
    }

    private void showAddMavenDialog() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 18);
        ll.setPadding(p, p, p, p);
        EditText coordEt = UiKit.makeInput(this, "com.squareup.okhttp3:okhttp:4.12.0", "", 0);
        ll.addView(UiKit.label(this, "Maven Coordinate (group:artifact:version)", 12f, UiKit.TEXT_SECONDARY, true));
        ll.addView(coordEt);
        Spinner abiSp = new Spinner(this);
        abiSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"universal", "arm64-v8a", "armeabi-v7a", "x86_64"}));
        ll.addView(abiSp);
        new AlertDialog.Builder(this).setTitle("Add Maven Dependency").setView(ll)
                .setPositiveButton("Validate & Add", (d, w) -> {
                    ZxLibrarySpec lib = new ZxLibrarySpec();
                    lib.type = ZxLibrarySpec.TYPE_MAVEN;
                    lib.coordinate = coordEt.getText().toString().trim();
                    lib.abi = abiSp.getSelectedItem().toString();
                    LibraryValidator.validate(lib);
                    project.libraries.add(lib);
                    ZxApplication.get().projects().saveProject(project);
                    renderAll();
                }).setNegativeButton("Cancel", null).show();
    }
}
