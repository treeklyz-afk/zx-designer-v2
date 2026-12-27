package com.zxdesigner.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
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
 * Templates Gallery powered directly by the compiled app/libs/zx-templates.jar catalog!
 * Includes 14 ready-to-use multi-screen templates across Starter, Store, Fintech, Social, Media, Tools.
 */
public class TemplatesActivity extends BaseZxActivity {
    private String selectedCat = "All";
    private LinearLayout chipRow, listArea;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Templates Library",
                "zx-templates.jar v" + ZxTemplateCatalog.CATALOG_VERSION + " • " + ZxTemplateCatalog.all().size() + " ready apps", null, null));
        root.addView(UiKit.divider(this));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#0A0D12"));
        hsv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10), ColorUtil.dp(this, 8));
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(chipRow);
        root.addView(hsv);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 12), ph, ColorUtil.dp(this, 24));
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
            tv.setTextSize(Responsive.safeSp(this, 11.5f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            tv.setOnClickListener(v -> { selectedCat = c; renderChips(); renderList(); });
            chipRow.addView(tv, lp);
        }
    }

    private void renderList() {
        listArea.removeAllViews();
        List<TemplateDef> items = ZxTemplateCatalog.byCategory(selectedCat);
        for (TemplateDef t : items) {
            LinearLayout card = UiKit.makeCard(this, "CLEAN_STARTER".equals(t.id) || "NEON_STORE".equals(t.id));
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            int accent = ColorUtil.parseSafe(t.primaryHex, UiKit.NEON);

            TextView tag = UiKit.badge(this, t.tag, accent);
            tag.setTextSize(Responsive.safeSp(this, 10f));
            top.addView(tag, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView fw = UiKit.label(this, "  " + (t.framework.contains("COMPOSE") ? "Compose" : "Java") + " • " + t.category,
                    Responsive.safeSp(this, 10.5f), UiKit.TEXT_MUTED, false);
            top.addView(fw);
            card.addView(top);

            TextView title = UiKit.label(this, t.title, Responsive.safeSp(this, 15.5f), Color.WHITE, true);
            title.setPadding(0, ColorUtil.dp(this, 7), 0, ColorUtil.dp(this, 2));
            card.addView(title);

            TextView desc = UiKit.label(this, t.description, Responsive.safeSp(this, 12f), UiKit.TEXT_SECONDARY, false);
            desc.setPadding(0, 0, 0, ColorUtil.dp(this, 10));
            card.addView(desc);

            if (!t.requiredDeps.isEmpty()) {
                TextView depNote = UiKit.label(this, "Includes deps: " + t.requiredDeps.size() + " Maven libs",
                        Responsive.safeSp(this, 10.5f), UiKit.CYAN, false);
                depNote.setPadding(0, 0, 0, ColorUtil.dp(this, 8));
                card.addView(depNote);
            }

            TextView btn = UiKit.primaryButton(this, "Use Template →", v -> {
                ZxProject p = ZxApplication.get().projects().createFromTemplate(t.id);
                Toast.makeText(this, "Created #" + p.id + " (" + p.appName + ")", Toast.LENGTH_SHORT).show();
                Intent i = new Intent(this, ProjectHubActivity.class);
                i.putExtra("project_id", p.id);
                startActivity(i);
                finish();
            });
            btn.setTextSize(Responsive.safeSp(this, 13f));
            card.addView(btn);
            listArea.addView(card);
        }
    }
}
