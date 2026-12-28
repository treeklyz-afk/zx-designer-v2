package com.zxdesigner.codegen;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.builder.BuildApkActivity;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.ui.ScreenPreviewActivity;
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
 * Connected Visual Code Viewer & Editor:
 * - Line-number gutter synced live with editor
 * - Jumps straight to exact failing file & line when opened from BuildApkActivity
 * - Shows error banner until user saves their fix
 * - Saves fixes directly into builds/<id>/project_src/ and supports 1-tap Save & Rebuild
 *   (compiling the edited file without overwriting!) + Live Preview
 */
public class CodeViewerActivity extends BaseZxActivity {
    private ZxProject project;
    private File srcRoot;
    private File buildSrcRoot;
    private final List<File> sourceFiles = new ArrayList<>();
    private File currentFile;
    private EditText editorEt;
    private TextView gutterTv, fileLabelTv, errorBannerTv;
    private LinearLayout chipRow;
    private ScrollView editorScroll;

    private String targetErrorPath = "";
    private int targetErrorLine = 0;
    private String targetErrorMsg = "";
    private String focusClass = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        targetErrorPath = safe(getIntent().getStringExtra("error_file_path"));
        targetErrorLine = getIntent().getIntExtra("error_line", 0);
        targetErrorMsg = safe(getIntent().getStringExtra("error_message"));
        focusClass = safe(getIntent().getStringExtra("focus_class"));

        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }

        buildSrcRoot = new File(getFilesDir(), "builds/" + project.id + "/project_src");

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Code Editor", project.appName + " • Java / XML / Kotlin",
                "Files", v -> showFilePickerDialog()));
        root.addView(UiKit.divider(this));

        // Quick file chips
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#080B10"));
        hsv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10), ColorUtil.dp(this, 8));
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(chipRow);
        root.addView(hsv);
        root.addView(UiKit.divider(this));

        // Error jump banner (visible when launched from a build error; hides after Save)
        errorBannerTv = new TextView(this);
        errorBannerTv.setVisibility(View.GONE);
        errorBannerTv.setTextColor(Color.parseColor("#FFD2D6"));
        errorBannerTv.setTextSize(Responsive.safeSp(this, 12f));
        errorBannerTv.setTypeface(Typeface.DEFAULT_BOLD);
        errorBannerTv.setBackgroundColor(Color.parseColor("#3B1218"));
        int bp = ColorUtil.dp(this, 12);
        errorBannerTv.setPadding(bp, bp, bp, bp);
        root.addView(errorBannerTv);

        // File metadata bar
        LinearLayout metaBar = new LinearLayout(this);
        metaBar.setOrientation(LinearLayout.HORIZONTAL);
        metaBar.setGravity(Gravity.CENTER_VERTICAL);
        metaBar.setBackgroundColor(Color.parseColor("#0B1016"));
        int ph = Responsive.padH(this);
        metaBar.setPadding(ph, ColorUtil.dp(this, 8), ph, ColorUtil.dp(this, 8));
        fileLabelTv = UiKit.label(this, "Loading source files...", 12f, UiKit.CYAN, true);
        metaBar.addView(fileLabelTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView resetBtn = UiKit.badge(this, "Reset", UiKit.AMBER);
        resetBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Regenerate from Canvas?")
                .setMessage("This will overwrite custom edits with fresh code generated from Canvas & Logic Blocks.")
                .setPositiveButton("Regenerate", (d, w) -> regenerateFromCanvas(true))
                .setNegativeButton("Cancel", null)
                .show());
        metaBar.addView(resetBtn);
        root.addView(metaBar);

        // Editor with synced line-number gutter
        editorScroll = new ScrollView(this);
        editorScroll.setFillViewport(true);
        editorScroll.setBackgroundColor(Color.parseColor("#030507"));

        LinearLayout editorRow = new LinearLayout(this);
        editorRow.setOrientation(LinearLayout.HORIZONTAL);

        gutterTv = new TextView(this);
        gutterTv.setTypeface(Typeface.MONOSPACE);
        gutterTv.setTextSize(Responsive.safeSp(this, 11.5f));
        gutterTv.setTextColor(Color.parseColor("#546275"));
        gutterTv.setBackgroundColor(Color.parseColor("#080C12"));
        gutterTv.setGravity(Gravity.END);
        gutterTv.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 12), ColorUtil.dp(this, 8), ColorUtil.dp(this, 12));
        gutterTv.setVisibility(com.zxdesigner.util.ZxPrefs.editorLineNumbers(this) ? View.VISIBLE : View.GONE);
        editorRow.addView(gutterTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        editorEt = new EditText(this);
        editorEt.setTypeface(Typeface.MONOSPACE);
        editorEt.setTextSize(Responsive.safeSp(this, 11.5f));
        editorEt.setTextColor(Color.parseColor("#E6EDF3"));
        editorEt.setBackgroundColor(Color.TRANSPARENT);
        editorEt.setGravity(Gravity.TOP | Gravity.START);
        editorEt.setHorizontallyScrolling(!com.zxdesigner.util.ZxPrefs.editorWordWrap(this));
        editorEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editorEt.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 12), ColorUtil.dp(this, 12), ColorUtil.dp(this, 12));
        editorEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateGutter(s.toString()); }
        });
        editorRow.addView(editorEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        editorScroll.addView(editorRow, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(editorScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Connected bottom bar: Copy | Preview | Save & Rebuild
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setBackgroundColor(Color.parseColor("#080B10"));
        bottom.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10), ColorUtil.dp(this, 10));

        TextView copyBtn = UiKit.secondaryButton(this, "Copy", v ->
                UiKit.copyToClipboard(this, currentFile != null ? currentFile.getName() : "Code", editorEt.getText().toString()));
        TextView previewBtn = UiKit.secondaryButton(this, "Preview", v -> {
            Intent i = new Intent(this, ScreenPreviewActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });
        TextView saveBuildBtn = UiKit.primaryButton(this, "Save & Build", v -> {
            if (saveCurrentFile()) {
                errorBannerTv.setVisibility(View.GONE);
                Intent i = new Intent(this, BuildApkActivity.class);
                i.putExtra("project_id", project.id);
                i.putExtra("use_existing_src", true);
                startActivity(i);
                finish();
            }
        });

        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f);
        p1.rightMargin = ColorUtil.dp(this, 6);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
        p2.rightMargin = ColorUtil.dp(this, 6);
        bottom.addView(copyBtn, p1);
        bottom.addView(previewBtn, p2);
        bottom.addView(saveBuildBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f));
        root.addView(bottom);
        setContentView(root);

        // If launched from a build error and buildSrcRoot exists, load directly from buildSrcRoot so line numbers match 1:1!
        if (!targetErrorPath.isEmpty() && buildSrcRoot.exists()) {
            srcRoot = buildSrcRoot;
            loadExistingTree();
        } else {
            regenerateFromCanvas(false);
        }
    }

    private void regenerateFromCanvas(boolean force) {
        new Thread(() -> {
            try {
                srcRoot = ZxApplication.get().projects().getProjectSrcFolder(project.id);
                if (force || !new File(srcRoot, "app/src/main/AndroidManifest.xml").exists()) {
                    ProjectCodeGenerator.generateProject(this, project, srcRoot);
                }
                if (force && buildSrcRoot != null) {
                    ProjectCodeGenerator.generateProject(this, project, buildSrcRoot);
                }
                loadExistingTree();
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Codegen error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void loadExistingTree() {
        sourceFiles.clear();
        collectEditable(srcRoot);
        Collections.sort(sourceFiles, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        runOnUiThread(() -> {
            renderQuickChips();
            File chosen = pickInitialFile();
            if (chosen != null) {
                openFile(chosen);
                if (targetErrorLine > 0 && isTargetErrorFile(chosen)) {
                    errorBannerTv.setVisibility(View.VISIBLE);
                    errorBannerTv.setText("✕ Line " + targetErrorLine + " (" + chosen.getName() + "): "
                            + (targetErrorMsg.isEmpty() ? "Fix error below & tap Save & Build" : targetErrorMsg));
                    jumpToLine(targetErrorLine);
                }
            } else {
                fileLabelTv.setText("No source files found.");
            }
        });
    }

    private File pickInitialFile() {
        if (!targetErrorPath.isEmpty()) {
            File exact = new File(targetErrorPath);
            if (exact.exists()) return exact;
            String fname = exact.getName();
            for (File f : sourceFiles) {
                if (f.getName().equalsIgnoreCase(fname)) return f;
            }
        }
        if (!focusClass.isEmpty()) {
            for (File f : sourceFiles) {
                if (f.getName().equalsIgnoreCase(focusClass + ".java") || f.getName().equalsIgnoreCase(focusClass + "Screen.kt")) {
                    return f;
                }
            }
        }
        for (File f : sourceFiles) {
            if (f.getName().endsWith("Activity.java") || f.getName().endsWith("MainActivity.kt")) return f;
        }
        return sourceFiles.isEmpty() ? null : sourceFiles.get(0);
    }

    private boolean isTargetErrorFile(File f) {
        if (targetErrorPath.isEmpty() || f == null) return false;
        return f.getAbsolutePath().equals(targetErrorPath)
                || f.getName().equalsIgnoreCase(new File(targetErrorPath).getName());
    }

    private void jumpToLine(int lineNum) {
        editorEt.post(() -> {
            String text = editorEt.getText().toString();
            String[] lines = text.split("\n", -1);
            int targetIdx = Math.max(0, Math.min(lines.length - 1, lineNum - 1));
            int startOffset = 0;
            for (int i = 0; i < targetIdx; i++) startOffset += lines[i].length() + 1;
            int endOffset = Math.min(text.length(), startOffset + lines[targetIdx].length());
            // Paint a bright RED background highlight directly on the failing line
            Editable ed = editorEt.getText();
            if (ed != null && endOffset > startOffset) {
                Object[] oldSpans = ed.getSpans(0, ed.length(), android.text.style.BackgroundColorSpan.class);
                for (Object sp : oldSpans) ed.removeSpan(sp);
                ed.setSpan(new android.text.style.BackgroundColorSpan(Color.parseColor("#5A141E")),
                        startOffset, endOffset, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            editorEt.requestFocus();
            editorEt.setSelection(startOffset, endOffset);
            if (editorEt.getLayout() != null) {
                int y = editorEt.getLayout().getLineTop(Math.max(0, targetIdx - 2));
                editorScroll.smoothScrollTo(0, Math.max(0, y));
            }
        });
    }

    private void updateGutter(String text) {
        int lineCount = text.isEmpty() ? 1 : text.split("\n", -1).length;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        boolean errFile = targetErrorLine > 0 && isTargetErrorFile(currentFile);
        for (int i = 1; i <= lineCount; i++) {
            int st = sb.length();
            if (errFile && i == targetErrorLine) {
                sb.append("●").append(String.valueOf(i));
                sb.setSpan(new android.text.style.ForegroundColorSpan(UiKit.RED),
                        st, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new android.text.style.BackgroundColorSpan(Color.parseColor("#5A141E")),
                        st, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                sb.append(String.valueOf(i));
            }
            if (i < lineCount) sb.append('\n');
        }
        gutterTv.setText(sb);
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
        int shown = Math.min(sourceFiles.size(), 14);
        for (int i = 0; i < shown; i++) {
            File f = sourceFiles.get(i);
            boolean active = currentFile != null && currentFile.equals(f);
            boolean hasErr = isTargetErrorFile(f) && targetErrorLine > 0;
            int col = hasErr ? UiKit.RED : active ? UiKit.NEON : UiKit.TEXT_SECONDARY;
            TextView tv = UiKit.badge(this, (hasErr ? "✕ " : "") + f.getName(), col);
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
            labels[i] = relPath(sourceFiles.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle("Source Files (" + sourceFiles.size() + ")")
                .setItems(labels, (d, which) -> openFile(sourceFiles.get(which)))
                .show();
    }

    private String relPath(File f) {
        try {
            return srcRoot.toURI().relativize(f.toURI()).getPath();
        } catch (Exception e) {
            return f.getName();
        }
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
            updateGutter(txt);
            int lines = txt.isEmpty() ? 0 : txt.split("\n", -1).length;
            fileLabelTv.setText(relPath(f) + " • " + lines + " lines");
            renderQuickChips();
        } catch (Exception e) {
            Toast.makeText(this, "Read failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private boolean saveCurrentFile() {
        if (currentFile == null) return false;
        try {
            byte[] bytes = editorEt.getText().toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(currentFile)) {
                fos.write(bytes);
            }
            // Mirror save into builds/<id>/project_src/ AND ZX Designer/<id>/src/ so Rebuild compiles the exact fix!
            String rel = relPath(currentFile);
            if (!rel.startsWith("/") && buildSrcRoot != null) {
                File mirrorBuild = new File(buildSrcRoot, rel);
                if (mirrorBuild.getParentFile() != null && !mirrorBuild.getParentFile().exists()) {
                    mirrorBuild.getParentFile().mkdirs();
                }
                if (!mirrorBuild.getAbsolutePath().equals(currentFile.getAbsolutePath())) {
                    try (FileOutputStream fos = new FileOutputStream(mirrorBuild)) {
                        fos.write(bytes);
                    }
                }
            }
            Toast.makeText(this, "Saved " + currentFile.getName(), Toast.LENGTH_SHORT).show();
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
