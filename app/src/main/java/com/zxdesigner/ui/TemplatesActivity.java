package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxtemplates.TemplateDef;
import com.zxtemplates.ZxTemplateCatalog;

import java.util.List;

/**
 * Templates Gallery powered by compiled app/libs/zx-templates.jar — EXACTLY 10 curated apps!
 */
public class TemplatesActivity extends BaseZxActivity {
    private String selectedCat = "All";
    private LinearLayout chipRow, listArea;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Templates Library",
                ZxTemplateCatalog.all().size() + " curated apps • zx-templates.jar v" + ZxTemplateCatalog.CATALOG_VERSION, null, null));
        root.addView(UiKit.divider(this));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#080B10"));
        hsv.setPadding(ColorUtil.dp(this, 12), ColorUtil.dp(this, 10), ColorUtil.dp(this, 12), ColorUtil.dp(this, 10));
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(chipRow);
        root.addView(hsv);
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 26));
        listArea = new LinearLayout(this);
        listArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(listArea);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderChips();
        renderList();
    }

    private void renderChips() {
        chipRow.removeAllViews();
        for (String c : ZxTemplateCatalog.categories()) {
            boolean sel = c.equals(selectedCat);
            TextView tv = UiKit.badge(this, c, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
            tv.setTextSize(Responsive.safeSp(this, 12.5f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 8);
            tv.setOnClickListener(v -> { selectedCat = c; renderChips(); renderList(); });
            chipRow.addView(tv, lp);
        }
    }

    private void renderList() {
        listArea.removeAllViews();
        List<TemplateDef> items = ZxTemplateCatalog.byCategory(selectedCat);
        for (int idx = 0; idx < items.size(); idx++) {
            TemplateDef t = items.get(idx);
            boolean featured = "SIMPLE_APP".equals(t.id) || "SHOP_FIREBASE".equals(t.id) || "LOGIN_BACKEND".equals(t.id);
            LinearLayout card = UiKit.makeCard(this, featured);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            int accent = ColorUtil.parseSafe(t.primaryHex, UiKit.NEON);

            String glyph = t.id.startsWith("SHOP") ? "🛍"
                    : t.id.startsWith("LOGIN") ? "🔐"
                    : t.id.startsWith("CHAT") ? "💬"
                    : t.id.startsWith("PULSE") ? "💳"
                    : t.id.startsWith("FOOD") ? "🍔"
                    : t.id.startsWith("CREATOR") ? "★"
                    : t.id.startsWith("LEARN") ? "📘"
                    : t.id.startsWith("TASK") ? "✓" : "⚡";
            top.addView(UiKit.iconBadge(this, glyph, accent, 46));

            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.VERTICAL);
            meta.setPadding(ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 8), 0);
            meta.addView(UiKit.label(this, t.title, 17f, Color.WHITE, true));
            meta.addView(UiKit.label(this,
                    (t.framework.contains("COMPOSE") ? "Compose" : "Native Java") + " • " + t.category + " • " + t.homeWidgets.size() + " widgets",
                    12f, UiKit.TEXT_SECONDARY, false));
            top.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            top.addView(UiKit.badge(this, t.tag, accent));
            card.addView(top);

            TextView desc = UiKit.label(this, t.description, 13f, UiKit.TEXT_SECONDARY, false);
            desc.setPadding(0, ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 12));
            desc.setLineSpacing(ColorUtil.dp(this, 2), 1f);
            card.addView(desc);

            LinearLayout footer = new LinearLayout(this);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.CENTER_VERTICAL);
            if (!t.requiredDeps.isEmpty()) {
                TextView depNote = UiKit.label(this, "Includes " + t.requiredDeps.size() + " lib(s)", 11.5f, UiKit.CYAN, true);
                footer.addView(depNote);
            }
            View sp = new View(this);
            footer.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
            TextView useLabel = UiKit.label(this, "Pkg: " + t.suggestedPackage, 11f, UiKit.TEXT_MUTED, false);
            footer.addView(useLabel);
            footer.setPadding(0, 0, 0, ColorUtil.dp(this, 10));
            card.addView(footer);

            TextView btn = UiKit.primaryButton(this, "Use Template →", v -> {
                ZxProject p = ZxApplication.get().projects().createFromTemplate(t.id);
                Toast.makeText(this, "Created #" + p.id + " (" + p.appName + ")", Toast.LENGTH_SHORT).show();
                Intent i = new Intent(this, ProjectHubActivity.class);
                i.putExtra("project_id", p.id);
                startActivity(i);
                finish();
            });
            card.addView(btn);
            listArea.addView(card);
        }
    }
}
