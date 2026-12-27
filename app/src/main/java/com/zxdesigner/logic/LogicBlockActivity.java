package com.zxdesigner.logic;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxEventLogic;
import com.zxdesigner.model.ZxLogicBlock;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sketchware-style Visual Block Logic Editor.
 * Bind color-coded logic blocks to onCreate, onResume, or any widget's onClick event,
 * reorder, edit parameters, preview generated Java code, and save directly into logic.json.
 */
public class LogicBlockActivity extends BaseZxActivity {
    private ZxProject project;
    private ZxActivitySpec activity;
    private ZxEventLogic currentEvent;

    private LinearLayout eventStrip, blocksArea;
    private TextView codePreviewTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        String aid = getIntent().getStringExtra("activity_id");
        String eventHint = getIntent().getStringExtra("event_name");

        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        activity = project.findActivityById(aid);
        if (activity == null) activity = project.findStartActivity();
        if (activity == null) { finish(); return; }

        if (eventHint != null && !eventHint.isEmpty()) {
            currentEvent = activity.getOrCreateEvent(eventHint, eventHint.replace(":", " "));
        } else {
            currentEvent = activity.getOrCreateEvent("onCreate", "onCreate");
        }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Logic Blocks", activity.displayTitle + " • #" + project.id,
                "+ Block", v -> showAddBlockDialog()));
        root.addView(UiKit.divider(this));

        // Event selector strip
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#0A0D12"));
        hsv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 8), ColorUtil.dp(this, 10), ColorUtil.dp(this, 8));
        eventStrip = new LinearLayout(this);
        eventStrip.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(eventStrip);
        root.addView(hsv);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 12), ph, ColorUtil.dp(this, 24));

        body.addView(UiKit.primaryButton(this, "+ Add Logic Block to " + currentEvent.displayName, v -> showAddBlockDialog()));

        body.addView(UiKit.sectionLabel(this, "Event Blocks (Executes Top → Bottom)"));
        blocksArea = new LinearLayout(this);
        blocksArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(blocksArea);

        body.addView(UiKit.sectionLabel(this, "Generated Code Preview"));
        LinearLayout codeCard = UiKit.makeCard(this, false);
        codeCard.setBackground(ColorUtil.roundRect(Color.parseColor("#040608"), ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        codePreviewTv = new TextView(this);
        codePreviewTv.setTypeface(Typeface.MONOSPACE);
        codePreviewTv.setTextSize(11.5f);
        codePreviewTv.setTextColor(UiKit.NEON);
        codeCard.addView(codePreviewTv);
        body.addView(codeCard);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderEventStrip();
        renderBlocks();
    }

    private void renderEventStrip() {
        eventStrip.removeAllViews();
        List<String[]> events = new ArrayList<>();
        events.add(new String[]{"onCreate", "onCreate"});
        events.add(new String[]{"onResume", "onResume"});
        for (ZxWidgetSpec w : activity.widgets) {
            if (w.type.contains("BUTTON") || w.category.equals("CARDS") || "SWITCH".equals(w.type)) {
                events.add(new String[]{"onClick:" + w.id, "Click: " + w.label});
            }
        }
        for (String[] ev : events) {
            boolean sel = ev[0].equals(currentEvent.eventName);
            TextView chip = UiKit.badge(this, ev[1], sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            chip.setOnClickListener(v -> {
                currentEvent = activity.getOrCreateEvent(ev[0], ev[1]);
                renderEventStrip();
                renderBlocks();
            });
            eventStrip.addView(chip, lp);
        }
    }

    private void renderBlocks() {
        blocksArea.removeAllViews();
        StringBuilder code = new StringBuilder();
        if (currentEvent.blocks.isEmpty()) {
            LinearLayout empty = UiKit.makeCard(this, false);
            empty.addView(UiKit.label(this, "No blocks in " + currentEvent.displayName, 14f, Color.WHITE, true));
            empty.addView(UiKit.label(this, "Tap '+ Add Logic Block' to add Toasts, Screen Navigation, API calls, Preferences & more.", 12f, UiKit.TEXT_SECONDARY, false));
            blocksArea.addView(empty);
            codePreviewTv.setText("// Add blocks above to generate live code");
            return;
        }

        for (int i = 0; i < currentEvent.blocks.size(); i++) {
            final int idx = i;
            ZxLogicBlock b = currentEvent.blocks.get(i);
            int accent = ColorUtil.parseSafe(b.colorHex, UiKit.NEON);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = ColorUtil.dp(this, 12);
            card.setPadding(p, p, p, p);
            card.setBackground(ColorUtil.roundRect(
                    Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), accent));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = ColorUtil.dp(this, 8);
            card.setLayoutParams(clp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(UiKit.badge(this, b.category, accent));
            TextView title = UiKit.label(this, "  " + b.summary(), 13.5f, Color.WHITE, true);
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Switch sw = new Switch(this);
            sw.setChecked(b.enabled);
            sw.setOnCheckedChangeListener((btn, ch) -> { b.enabled = ch; saveAndRefreshCode(); });
            top.addView(sw);
            card.addView(top);

            LinearLayout ops = new LinearLayout(this);
            ops.setOrientation(LinearLayout.HORIZONTAL);
            ops.setPadding(0, ColorUtil.dp(this, 8), 0, 0);
            ops.addView(opChip("Edit", () -> showEditBlockDialog(b)));
            ops.addView(opChip("↑", () -> {
                if (idx > 0) { Collections.swap(currentEvent.blocks, idx, idx - 1); save(); renderBlocks(); }
            }));
            ops.addView(opChip("↓", () -> {
                if (idx < currentEvent.blocks.size() - 1) { Collections.swap(currentEvent.blocks, idx, idx + 1); save(); renderBlocks(); }
            }));
            ops.addView(opChip("Delete", () -> {
                currentEvent.blocks.remove(idx); save(); renderBlocks();
            }));
            card.addView(ops);
            blocksArea.addView(card);

            String line = LogicBlockCatalog.toJavaSnippet(b);
            if (!line.isEmpty()) code.append(line).append('\n');
        }
        codePreviewTv.setText(code.toString().trim());
    }

    private void showAddBlockDialog() {
        List<LogicBlockCatalog.BlockSpec> specs = LogicBlockCatalog.all();
        String[] labels = new String[specs.size()];
        for (int i = 0; i < specs.size(); i++) {
            LogicBlockCatalog.BlockSpec s = specs.get(i);
            labels[i] = "[" + s.category + "]  " + s.title;
        }
        new AlertDialog.Builder(this)
                .setTitle("Add Logic Block")
                .setItems(labels, (d, which) -> {
                    LogicBlockCatalog.BlockSpec spec = specs.get(which);
                    ZxLogicBlock block = new ZxLogicBlock(spec.opcode, spec.category, spec.colorHex, "", "");
                    showEditBlockDialog(block, true);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEditBlockDialog(ZxLogicBlock block) {
        showEditBlockDialog(block, false);
    }

    private void showEditBlockDialog(ZxLogicBlock block, boolean isNew) {
        LogicBlockCatalog.BlockSpec spec = LogicBlockCatalog.find(block.opcode);
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 18);
        ll.setPadding(p, p, p, p);

        final EditText p1 = !spec.hint1.isEmpty() ? UiKit.makeInput(this, spec.hint1, block.param1, 0) : null;
        final EditText p2 = !spec.hint2.isEmpty() ? UiKit.makeInput(this, spec.hint2, block.param2, 0) : null;
        if (p1 != null) { ll.addView(UiKit.label(this, spec.hint1, 12f, UiKit.TEXT_SECONDARY, true)); ll.addView(p1); }
        if (p2 != null) { ll.addView(UiKit.label(this, spec.hint2, 12f, UiKit.TEXT_SECONDARY, true)); ll.addView(p2); }
        if (p1 == null && p2 == null) {
            ll.addView(UiKit.label(this, "This block has no extra parameters.", 13f, UiKit.TEXT_SECONDARY, false));
        }

        new AlertDialog.Builder(this)
                .setTitle(spec.title)
                .setView(ll)
                .setPositiveButton(isNew ? "Add Block" : "Save", (d, w) -> {
                    if (p1 != null) block.param1 = p1.getText().toString().trim();
                    if (p2 != null) block.param2 = p2.getText().toString().trim();
                    if (isNew) currentEvent.blocks.add(block);
                    save();
                    renderBlocks();
                    Toast.makeText(this, isNew ? "Block added!" : "Block updated!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private TextView opChip(String text, Runnable click) {
        TextView tv = UiKit.badge(this, text, "Delete".equals(text) ? UiKit.RED : UiKit.TEXT_PRIMARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = ColorUtil.dp(this, 6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    private void saveAndRefreshCode() {
        save();
        StringBuilder code = new StringBuilder();
        for (ZxLogicBlock b : currentEvent.blocks) {
            String line = LogicBlockCatalog.toJavaSnippet(b);
            if (!line.isEmpty()) code.append(line).append('\n');
        }
        codePreviewTv.setText(code.length() == 0 ? "// All blocks disabled" : code.toString().trim());
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
        ZxApplication.get().projects().syncSourceFolder(project);
    }
}
