package com.zxdesigner.ui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxEventLogic;
import com.zxdesigner.model.ZxLogicBlock;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxruntime.ZxSnippetCatalog;
import com.zxruntime.ZxSnippetEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * Connected Snippets, Imports & Backend Logic Manager (v2.9):
 * Powered directly by compiled zx.jar (ZxSnippetCatalog).
 * Browse, Copy Code, Copy Imports, or 1-tap inject into your Start Activity's onCreate Logic Block!
 */
public class SnippetManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private String activeCategory = "All";
    private String query = "";
    private LinearLayout catRow;
    private LinearLayout listContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Snippets & Imports",
                "zx.jar • " + ZxSnippetCatalog.all().size() + " ready-made templates", null, null));
        root.addView(UiKit.divider(this));

        LinearLayout topArea = new LinearLayout(this);
        topArea.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        topArea.setPadding(ph, ColorUtil.dp(this, 10), ph, ColorUtil.dp(this, 6));

        EditText searchEt = UiKit.makeInput(this, "Search firebase, supabase, dialog, import...", "", 0);
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString();
                renderList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        topArea.addView(searchEt);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 4));
        catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(catRow);
        topArea.addView(hsv);
        root.addView(topArea);
        root.addView(UiKit.divider(this));

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(ph, ColorUtil.dp(this, 10), ph, ColorUtil.dp(this, 24));
        ScrollView scroll = Responsive.wrapScrollable(this, listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderCategories();
        renderList();
    }

    private void renderCategories() {
        catRow.removeAllViews();
        List<String> cats = new ArrayList<>();
        cats.add("All");
        cats.addAll(ZxSnippetCatalog.categories());
        for (String c : cats) {
            boolean sel = c.equals(activeCategory);
            TextView chip = UiKit.badge(this, c, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            chip.setOnClickListener(v -> {
                activeCategory = c;
                renderCategories();
                renderList();
            });
            catRow.addView(chip, lp);
        }
    }

    private void renderList() {
        listContainer.removeAllViews();
        List<ZxSnippetEntry> items = ZxSnippetCatalog.filter(query, activeCategory);
        for (ZxSnippetEntry s : items) {
            LinearLayout card = UiKit.makeCard(this, false);
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(UiKit.label(this, s.title, 14.5f, Color.WHITE, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(UiKit.badge(this, s.category, UiKit.CYAN));
            card.addView(head);

            card.addView(UiKit.label(this, s.description, 11.5f, UiKit.TEXT_SECONDARY, false));

            TextView codeBox = new TextView(this);
            codeBox.setTypeface(Typeface.MONOSPACE);
            codeBox.setTextSize(Responsive.safeSp(this, 10.5f));
            codeBox.setTextColor(UiKit.NEON);
            codeBox.setTextIsSelectable(true);
            codeBox.setBackground(ColorUtil.roundRect(Color.parseColor("#040608"),
                    ColorUtil.dp(this, 10), ColorUtil.dp(this, 1), UiKit.STROKE));
            int cp = ColorUtil.dp(this, 10);
            codeBox.setPadding(cp, cp, cp, cp);
            String body = (s.imports != null && !s.imports.isEmpty() ? s.imports + "\n\n" : "") + s.code;
            codeBox.setText(body);
            LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cblp.topMargin = ColorUtil.dp(this, 8);
            cblp.bottomMargin = ColorUtil.dp(this, 8);
            card.addView(codeBox, cblp);

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.addView(actionChip("Copy Code", UiKit.TEXT_PRIMARY, () ->
                    UiKit.copyToClipboard(this, s.title, s.code)));
            if (s.imports != null && !s.imports.isEmpty()) {
                btns.addView(actionChip("Copy Imports", UiKit.CYAN, () ->
                        UiKit.copyToClipboard(this, s.title + " Imports", s.imports)));
            }
            if (project != null && !"Imports".equalsIgnoreCase(s.category)) {
                btns.addView(actionChip("+ Add Block", UiKit.NEON, () -> injectAsBlock(s)));
            }
            card.addView(btns);
            listContainer.addView(card);
        }
    }

    private void injectAsBlock(ZxSnippetEntry s) {
        ZxActivitySpec start = project.findStartActivity();
        if (start == null) {
            Toast.makeText(this, "No active start screen found.", Toast.LENGTH_SHORT).show();
            return;
        }
        ZxEventLogic ev = start.getOrCreateEvent("onCreate", "onCreate (Start)");
        ev.blocks.add(new ZxLogicBlock("ADD_SOURCE_DIRECTLY", "Core", "#00FF87", s.code, ""));
        ZxApplication.get().projects().saveProject(project);
        ZxApplication.get().projects().syncSourceFolder(project);
        Toast.makeText(this, "Added '" + s.title + "' to " + start.name + ".onCreate!", Toast.LENGTH_SHORT).show();
    }

    private TextView actionChip(String label, int color, Runnable click) {
        TextView tv = UiKit.badge(this, label, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = ColorUtil.dp(this, 6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> click.run());
        return tv;
    }
}
