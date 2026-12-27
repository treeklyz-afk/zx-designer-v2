package com.zxdesigner.library;

import android.app.AlertDialog;
import android.graphics.Color;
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
import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 13 — Library Manager.
 * Import AAR, JAR, SO, and Maven dependencies with ABI & compatibility validation.
 */
public class LibraryManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private LinearLayout listArea;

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
                    renderList();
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
        root.addView(UiKit.makeTopBar(this, "Library Manager", "AAR, JAR, SO & Maven", "+ Maven", v -> showAddMavenDialog()));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        body.setPadding(p, p, p, p);

        body.addView(UiKit.label(this, "Security notice: Third-party libraries are treated as untrusted. Only compatible, enabled libraries are included in builds.", 11.5f, UiKit.AMBER, false));
        body.addView(UiKit.sectionLabel(this, "Import"));
        body.addView(UiKit.primaryButton(this, "Upload AAR / JAR / SO File", v -> libFilePicker.launch(new String[]{"*/*"})));
        body.addView(UiKit.secondaryButton(this, "+ Add Maven Dependency", v -> showAddMavenDialog()));

        body.addView(UiKit.sectionLabel(this, "Installed Libraries"));
        listArea = new LinearLayout(this);
        listArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(listArea);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderList();
    }

    private void renderList() {
        listArea.removeAllViews();
        if (project.libraries.isEmpty()) {
            LinearLayout c = UiKit.makeCard(this, false);
            c.addView(UiKit.label(this, "No custom libraries added", 14.5f, Color.WHITE, true));
            c.addView(UiKit.label(this, "Apps use built-in Android SDK APIs by default.", 12f, UiKit.TEXT_SECONDARY, false));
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
            col.addView(UiKit.label(this, lib.name + "  [" + lib.type + " • " + lib.version + "]", 14.5f, Color.WHITE, true));
            col.addView(UiKit.label(this, "ABI: " + lib.abi + " • " + lib.validationMessage, 11.5f,
                    lib.compatible ? UiKit.NEON : UiKit.RED, false));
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
                renderList();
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
        ll.addView(UiKit.label(this, "Target ABI", 12f, UiKit.TEXT_SECONDARY, true));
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
                    renderList();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
