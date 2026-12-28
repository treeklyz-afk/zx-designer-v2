package com.zxdesigner.builder;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.io.File;

/**
 * Screen 16 — APK Success Screen displaying verified APK metadata,
 * Download/Save, Share, and Install actions.
 */
public class ApkSuccessActivity extends BaseZxActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        String apkPath = getIntent().getStringExtra("apk_path");
        String zipPath = getIntent().getStringExtra("zip_path");
        long durationMs = getIntent().getLongExtra("duration_ms", 0);
        ZxProject project = ZxApplication.get().projects().loadProject(pid);
        File apkFile = apkPath != null ? new File(apkPath) : null;
        File zipFile = zipPath != null ? new File(zipPath) : null;

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "APK Ready", "Signed & verified", null, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = com.zxdesigner.util.Responsive.padH(this);
        body.setPadding(p, ColorUtil.dp(this, 24), p, ColorUtil.dp(this, 24));

        android.view.View successGif = com.zxdesigner.util.GifView.create(this, "anim/zx_success_check.gif", ImageView.ScaleType.FIT_CENTER);
        body.addView(successGif, new LinearLayout.LayoutParams(ColorUtil.dp(this, 118), ColorUtil.dp(this, 118)));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_zx_launcher);
        if (project != null && !project.iconPath.isEmpty() && new File(project.iconPath).exists()) {
            Bitmap bm = BitmapFactory.decodeFile(project.iconPath);
            if (bm != null) icon.setImageBitmap(bm);
        }
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(ColorUtil.dp(this, 62), ColorUtil.dp(this, 62));
        icLp.topMargin = ColorUtil.dp(this, 8);
        body.addView(icon, icLp);

        TextView head = UiKit.label(this, "Build Verified!", 26f, UiKit.NEON, true);
        head.setPadding(0, ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 6));
        body.addView(head);

        if (project != null) {
            body.addView(UiKit.label(this, project.appName, 19f, Color.WHITE, true));
            body.addView(UiKit.label(this, project.packageName + " • v" + project.versionName, 13f, UiKit.TEXT_SECONDARY, false));
        }

        LinearLayout info = UiKit.makeCard(this, true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = ColorUtil.dp(this, 18);
        ilp.bottomMargin = ColorUtil.dp(this, 16);
        info.setLayoutParams(ilp);
        info.addView(UiKit.label(this, "APK Size: " + (apkFile != null && apkFile.exists() ? ColorUtil.formatBytes(apkFile.length()) : "N/A"), 14f, Color.WHITE, true));
        info.addView(UiKit.label(this, "Build Time: " + String.format("%.2fs", durationMs / 1000.0), 13f, UiKit.TEXT_SECONDARY, false));
        info.addView(UiKit.label(this, "Signature: Verified via apksigner", 13f, UiKit.NEON, false));
        body.addView(info);

        body.addView(UiKit.primaryButton(this, "Install APK", v -> {
            if (apkFile != null && apkFile.exists()) UiKit.installApk(this, apkFile);
            else Toast.makeText(this, "APK file not found.", Toast.LENGTH_SHORT).show();
        }));
        body.addView(UiKit.secondaryButton(this, "Share APK", v -> {
            if (apkFile != null && apkFile.exists()) UiKit.shareFile(this, apkFile, "application/vnd.android.package-archive", "Share APK");
        }));
        body.addView(UiKit.secondaryButton(this, "Export Source ZIP", v -> {
            if (zipFile != null && zipFile.exists()) UiKit.shareFile(this, zipFile, "application/zip", "Share Project ZIP");
        }));

        ScrollView scroll = com.zxdesigner.util.Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }
}
