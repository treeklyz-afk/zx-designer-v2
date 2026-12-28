package com.zxdesigner.codegen;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-App Generated Source Code Viewer & Editor.
 * Generates the project's real Java/Kotlin/XML/Gradle/Manifest files and lets users
 * browse, inspect, edit, save, copy, and share any source file directly on their phone.
 */
public class CodeViewerActivity extends BaseZxActivity {
    private ZxProject project;
    private File srcRoot;
    private final List<File> sourceFiles = new ArrayList<>();
    private File currentFile;
    private EditText editorEt;
    private TextView fileLabelTv;
    private LinearLayout chipRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Code Viewer & Editor", project.appName + " • Java / XML / Kotlin",
                "Files", v -> showFilePickerDialog()));
        root.addView(UiKit.divider(this));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#080B10"));
        hsv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10), ColorUtil.dp(this, 8));
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(chipRow);
        root.addView(hsv);
        root.addView(UiKit.divider(this));

        LinearLayout metaBar = new LinearLayout(this);
        metaBar.setOrientation(LinearLayout.HORIZONTAL);
        metaBar.setGravity(Gravity.CENTER_VERTICAL);
        metaBar.setBackgroundColor(Color.parseColor("#0B1016"));
        int ph = Responsive.padH(this);
        metaBar.setPadding(ph, ColorUtil.dp(this, 8), ph, ColorUtil.dp(this, 8));
        fileLabelTv = UiKit.label(this, "Generating source tree...", 12f, UiKit.CYAN, true);
        metaBar.addView(fileLabelTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(metaBar);

        editorEt = new EditText(this);
        editorEt.setTypeface(Typeface.MONOSPACE);
        editorEt.setTextSize(Responsive.safeSp(this, 11.5f));
        editorEt.setTextColor(Color.parseColor("#E6EDF3"));
        editorEt.setBackgroundColor(Color.parseColor("#030507"));
        editorEt.setGravity(Gravity.TOP | Gravity.START);
        editorEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        int ep = ColorUtil.dp(this, 12);
        editorEt.setPadding(ep, ep, ep, ep);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(editorEt, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setBackgroundColor(Color.parseColor("#080B10"));
        bottom.setPadding(ph, ColorUtil.dp(this, 10), ph, ColorUtil.dp(this, 10));
        bottom.addView(UiKit.makeResponsivePair(this,
                UiKit.secondaryButton(this, "Copy Code", v -> UiKit.copyToClipboard(this, currentFile != null ? currentFile.getName() : "Code", editorEt.getText().toString())),
                UiKit.primaryButton(this, "Save File", v -> saveCurrentFile()),
                1f, 1.2f));
        root.addView(bottom);
        setContentView(root);

        regenerateAndLoad();
    }

    private void regenerateAndLoad() {
        new Thread(() -> {
            try {
                srcRoot = ZxApplication.get().projects().getProjectSrcFolder(project.id);
                ProjectCodeGenerator.generateProject(this, project, srcRoot);
                sourceFiles.clear();
                collectEditable(srcRoot);
                Collections.sort(sourceFiles, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                runOnUiThread(() -> {
                    renderQuickChips();
                    if (!sourceFiles.isEmpty()) {
                        File preferred = sourceFiles.get(0);
                        for (File f : sourceFiles) {
                            if (f.getName().endsWith("Activity.java") || f.getName().endsWith("MainActivity.kt")) {
                                preferred = f;
                                break;
                            }
                        }
                        openFile(preferred);
                    } else {
                        fileLabelTv.setText("No source files generated.");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Codegen error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void collectEditable(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) {
                if ("build_zx".equals(f.getName())) continue;
                collectEditable(f);
            } else {
                String n = f.getName().toLowerCase();
                if (n.endsWith(".java") || n.endsWith(".kt") || n.endsWith(".xml")
                        || n.endsWith(".gradle") || n.endsWith(".kts") || n.endsWith(".json") || n.endsWith(".md")) {
                    sourceFiles.add(f);
                }
            }
        }
    }

    private void renderQuickChips() {
        chipRow.removeAllViews();
        int shown = Math.min(sourceFiles.size(), 12);
        for (int i = 0; i < shown; i++) {
            File f = sourceFiles.get(i);
            boolean active = currentFile != null && currentFile.equals(f);
            TextView tv = UiKit.badge(this, f.getName(), active ? UiKit.NEON : UiKit.TEXT_SECONDARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            tv.setOnClickListener(v -> openFile(f));
            chipRow.addView(tv, lp);
        }
    }

    private void showFilePickerDialog() {
        if (sourceFiles.isEmpty()) return;
        String[] labels = new String[sourceFiles.size()];
        for (int i = 0; i < sourceFiles.size(); i++) {
            labels[i] = srcRoot.toURI().relativize(sourceFiles.get(i).toURI()).getPath();
        }
        new AlertDialog.Builder(this)
                .setTitle("Generated Source Files (" + sourceFiles.size() + ")")
                .setItems(labels, (d, which) -> openFile(sourceFiles.get(which)))
                .show();
    }

    private void openFile(File f) {
        currentFile = f;
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            String txt = out.toString("UTF-8");
            editorEt.setText(txt);
            int lines = txt.isEmpty() ? 0 : txt.split("\n", -1).length;
            fileLabelTv.setText(srcRoot.toURI().relativize(f.toURI()).getPath() + " • " + lines + " lines");
            renderQuickChips();
        } catch (Exception e) {
            Toast.makeText(this, "Read failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveCurrentFile() {
        if (currentFile == null) return;
        try (FileOutputStream fos = new FileOutputStream(currentFile)) {
            fos.write(editorEt.getText().toString().getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, "Saved " + currentFile.getName(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
