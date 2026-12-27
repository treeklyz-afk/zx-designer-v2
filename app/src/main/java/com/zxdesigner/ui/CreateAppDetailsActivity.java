package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.activity.ActivityTemplates;
import com.zxdesigner.model.ZxAssetSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.theme.ThemeEditorActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 5 — Guided Wizard Step 1: Create App Details.
 * Collects App Name, App Icon (gallery), Package Name, Version, Description.
 */
public class CreateAppDetailsActivity extends BaseZxActivity {
    private ZxProject project;
    private boolean isWizard = true;
    private ImageView iconPreview;
    private TextView errorView;
    private Uri pendingIconUri;

    private final ActivityResultLauncher<String> iconPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    pendingIconUri = uri;
                    String path = ZxApplication.get().projects().importUriToProjectAssets(
                            project.id, uri, "app_icon.png", ZxAssetSpec.TYPE_ICON);
                    if (!path.isEmpty()) {
                        project.iconPath = path;
                        Bitmap bm = BitmapFactory.decodeFile(path);
                        if (bm != null) iconPreview.setImageBitmap(bm);
                        Toast.makeText(this, "App icon imported!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String editId = getIntent().getStringExtra("project_id");
        if (editId != null && !editId.isEmpty()) {
            project = ZxApplication.get().projects().loadProject(editId);
            isWizard = false;
        }
        if (project == null) {
            project = new ZxProject();
            project.activities = ActivityTemplates.createDefaultProjectActivities();
            ZxApplication.get().projects().saveProject(project);
        }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this,
                isWizard ? "Create App Details" : "Edit App Details",
                isWizard ? "Step 1 of 4 • Identity & Package" : project.packageName,
                null, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = com.zxdesigner.util.Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 16), ph, ColorUtil.dp(this, 24));

        // App Icon picker card
        LinearLayout iconCard = UiKit.makeCard(this, true);
        iconCard.setOrientation(LinearLayout.HORIZONTAL);
        iconCard.setGravity(Gravity.CENTER_VERTICAL);
        iconPreview = new ImageView(this);
        iconPreview.setBackground(ColorUtil.roundRect(Color.parseColor("#0A1A13"), ColorUtil.dp(this, 16), ColorUtil.dp(this, 1), UiKit.NEON));
        iconPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (!project.iconPath.isEmpty()) {
            Bitmap bm = BitmapFactory.decodeFile(project.iconPath);
            if (bm != null) iconPreview.setImageBitmap(bm);
        }
        iconCard.addView(iconPreview, new LinearLayout.LayoutParams(ColorUtil.dp(this, 68), ColorUtil.dp(this, 68)));

        LinearLayout iconMeta = new LinearLayout(this);
        iconMeta.setOrientation(LinearLayout.VERTICAL);
        iconMeta.setPadding(ColorUtil.dp(this, 14), 0, 0, 0);
        iconMeta.addView(UiKit.label(this, "App Icon", 15f, Color.WHITE, true));
        iconMeta.addView(UiKit.label(this, "Pick PNG/JPG from gallery", 12f, UiKit.TEXT_SECONDARY, false));
        TextView pickBtn = UiKit.badge(this, "SELECT ICON", UiKit.NEON);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = ColorUtil.dp(this, 8);
        iconMeta.addView(pickBtn, pbLp);
        iconCard.addView(iconMeta);
        iconCard.setOnClickListener(v -> iconPicker.launch("image/*"));
        body.addView(iconCard);

        errorView = new TextView(this);
        errorView.setVisibility(View.GONE);
        errorView.setTextColor(UiKit.RED);
        errorView.setBackground(ColorUtil.roundRect(Color.parseColor("#2B1114"), ColorUtil.dp(this, 10), ColorUtil.dp(this, 1), UiKit.RED));
        int ep = ColorUtil.dp(this, 12);
        errorView.setPadding(ep, ep, ep, ep);
        body.addView(errorView);

        body.addView(UiKit.sectionLabel(this, "1. App Name *"));
        EditText nameEt = UiKit.makeInput(this, "e.g. Neon Commerce", project.appName.equals("My ZX App") ? "" : project.appName, 0);
        body.addView(nameEt);

        body.addView(UiKit.sectionLabel(this, "2. Package Name *"));
        EditText pkgEt = UiKit.makeInput(this, "com.company.appname", project.packageName, 0);
        body.addView(pkgEt);

        body.addView(UiKit.sectionLabel(this, "3. App Version *"));
        EditText verEt = UiKit.makeInput(this, "1.0.0", project.versionName, 0);
        body.addView(verEt);

        body.addView(UiKit.sectionLabel(this, "4. App Description"));
        EditText descEt = UiKit.makeInput(this, "Short description of your app", project.description, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        descEt.setMinLines(3);
        descEt.setGravity(Gravity.TOP | Gravity.START);
        body.addView(descEt);

        body.addView(UiKit.sectionLabel(this, "5. Project Framework"));
        LinearLayout fwRow = new LinearLayout(this);
        fwRow.setOrientation(LinearLayout.VERTICAL);
        TextView fwJava = UiKit.secondaryButton(this, "", null);
        TextView fwCompose = UiKit.secondaryButton(this, "", null);
        Runnable refreshFw = () -> {
            boolean isCompose = ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework);
            fwJava.setText((!isCompose ? "✓ " : "") + "Native Java (Offline Toolchain + Gradle)");
            fwJava.setTextColor(!isCompose ? UiKit.NEON : UiKit.TEXT_PRIMARY);
            fwJava.setBackground(ColorUtil.roundRect(!isCompose ? UiKit.NEON_SOFT : UiKit.CARD_ALT,
                    ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), !isCompose ? UiKit.NEON : UiKit.STROKE));
            fwCompose.setText((isCompose ? "✓ " : "") + "Jetpack Compose (Kotlin + Material 3)");
            fwCompose.setTextColor(isCompose ? UiKit.CYAN : UiKit.TEXT_PRIMARY);
            fwCompose.setBackground(ColorUtil.roundRect(isCompose ? Color.parseColor("#0D2630") : UiKit.CARD_ALT,
                    ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), isCompose ? UiKit.CYAN : UiKit.STROKE));
        };
        fwJava.setOnClickListener(v -> { project.projectFramework = ZxProject.FRAMEWORK_NATIVE_JAVA; refreshFw.run(); });
        fwCompose.setOnClickListener(v -> { project.projectFramework = ZxProject.FRAMEWORK_JETPACK_COMPOSE; refreshFw.run(); });
        refreshFw.run();
        fwRow.addView(fwJava);
        fwRow.addView(fwCompose);
        body.addView(fwRow);

        TextView backBtn = UiKit.secondaryButton(this, "← Back", v -> finish());
        TextView nextBtn = UiKit.primaryButton(this, isWizard ? "Next: Theme →" : "Save Details", v -> {
            String nm = nameEt.getText().toString().trim();
            String pkg = pkgEt.getText().toString().trim();
            String ver = verEt.getText().toString().trim();
            if (nm.isEmpty()) { showErr("App Name is required."); return; }
            if (!pkg.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")) {
                showErr("Invalid package name! Use lowercase segments like com.example.myapp");
                return;
            }
            if (ver.isEmpty()) { showErr("App Version is required (e.g. 1.0.0)."); return; }

            project.appName = nm;
            project.packageName = pkg;
            project.versionName = ver;
            project.description = descEt.getText().toString().trim();
            ZxApplication.get().projects().saveProject(project);

            if (isWizard) {
                Intent i = new Intent(this, ThemeEditorActivity.class);
                i.putExtra("project_id", project.id);
                i.putExtra("wizard_mode", true);
                startActivity(i);
            } else {
                Toast.makeText(this, "App details saved!", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
        LinearLayout navRow = UiKit.makeResponsivePair(this, backBtn, nextBtn, 1f, 1.4f);
        navRow.setPadding(0, ColorUtil.dp(this, 10), 0, 0);
        body.addView(navRow);

        ScrollView scroll = com.zxdesigner.util.Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void showErr(String msg) {
        errorView.setText(msg);
        errorView.setVisibility(View.VISIBLE);
    }
}
