package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;


import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

public class TemplatesActivity extends BaseZxActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Templates", "Launch faster with starter apps", null, null));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        body.setPadding(p, p, p, p);

        addTemplate(body, "CLEAN", "Clean Starter App", "Splash, Login, Register, Home, Settings & Profile wired up.", "#00FF87", "6 Screens");
        addTemplate(body, "NEON_STORE", "Neon Store (E-Commerce)", "Dark storefront with Hero Banner, Product Card & Bottom Nav.", "#00E5FF", "E-Commerce");
        addTemplate(body, "FINTECH_HUB", "Pulse Wallet (Fintech)", "Purple-cyan gradient theme with dashboard & profile views.", "#7C4DFF", "Gradient UI");
        addTemplate(body, "CREATOR_BIO", "Creator Bio & Links", "Orange accent profile-first starter without forced Login.", "#FF9100", "No Login");

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void addTemplate(LinearLayout parent, String key, String title, String desc, String hex, String tag) {
        LinearLayout card = UiKit.makeCard(this, "CLEAN".equals(key));
        card.addView(UiKit.badge(this, tag, ColorUtil.parseSafe(hex, UiKit.NEON)));
        TextView t = UiKit.label(this, title, 17f, Color.WHITE, true);
        t.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 4));
        card.addView(t);
        TextView d = UiKit.label(this, desc, 13f, UiKit.TEXT_SECONDARY, false);
        d.setPadding(0, 0, 0, ColorUtil.dp(this, 12));
        card.addView(d);
        card.addView(UiKit.primaryButton(this, "Use Template", v -> {
            ZxProject p = ZxApplication.get().projects().createFromTemplate(key);
            Toast.makeText(this, "Created '" + p.appName + "'", Toast.LENGTH_SHORT).show();
            Intent i = new Intent(this, ProjectHubActivity.class);
            i.putExtra("project_id", p.id);
            startActivity(i);
            finish();
        }));
        parent.addView(card);
    }
}
