package com.zxdesigner.diagnostics;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.util.List;

public class DiagnosticsActivity extends BaseZxActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        ZxProject project = ZxApplication.get().projects().loadProject(pid);
        List<DiagnosticsEngine.CheckItem> checks = DiagnosticsEngine.runDiagnostics(project, ZxApplication.get().toolchain());

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Diagnostics", "Schema, safety & toolchain report", "Copy",
                v -> UiKit.copyToClipboard(this, "Diagnostics Report", DiagnosticsEngine.toReportText(checks))));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = com.zxdesigner.util.Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 24));

        for (DiagnosticsEngine.CheckItem item : checks) {
            LinearLayout c = UiKit.makeCard(this, false);
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(UiKit.label(this, item.title, 15.5f, Color.WHITE, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            int badgeCol = "PASS".equals(item.status) ? UiKit.NEON
                    : "WARN".equals(item.status) ? UiKit.AMBER : UiKit.RED;
            top.addView(UiKit.badge(this, item.status, badgeCol));
            c.addView(top);
            c.addView(UiKit.label(this, item.detail, 12.5f, UiKit.TEXT_SECONDARY, false));
            body.addView(c);
        }

        ScrollView scroll = com.zxdesigner.util.Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }
}
