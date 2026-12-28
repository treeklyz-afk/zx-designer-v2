package com.zxdesigner.logic;

import android.app.AlertDialog;
import android.content.Intent;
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
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxComponentSpec;
import com.zxdesigner.model.ZxEventLogic;
import com.zxdesigner.model.ZxLogicBlock;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.ui.ScreenPreviewActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sketchware Pro–style Logic Studio:
 * - 3 clean tabs: BLOCKS (event sequence + live code), EVENTS (all screen & widget events), COMPONENTS (ready-made components)
 * - Searchable 118+ color-coded block palette loaded directly from assets/blocks.json
 * - 1-tap "▶ Test Live" executing blocks in real time inside ScreenPreviewActivity!
 */
public class LogicBlockActivity extends BaseZxActivity {
    private static final String[][] READY_COMPONENTS = new String[][]{
            {"SharedPreferences", "prefs", "Local key-value storage", "#2CA5E2"},
            {"Intent", "intent", "Screen & external navigation", "#6C5CE7"},
            {"Timer", "timer", "Delayed & repeating tasks", "#E1A91A"},
            {"Dialog", "dialog", "Alerts & confirm popups", "#00E5FF"},
            {"RequestNetwork", "api", "REST HTTP GET/POST client", "#0984E3"},
            {"FirebaseAuth", "fAuth", "Email/Password authentication", "#FF7600"},
            {"FirebaseDB", "fDb", "Realtime Database sync", "#FF9100"},
            {"Firestore", "fStore", "Cloud document collections", "#FFB300"},
            {"SupabaseClient", "sb", "Postgres & Auth client", "#00FF87"},
            {"Vibrator", "vib", "Haptic vibration feedback", "#9C7BFF"},
            {"FilePicker", "picker", "Gallery & file importer", "#00B894"},
            {"MediaPlayer", "player", "Audio & sound playback", "#FF6E40"},
            {"Calendar", "cal", "Date & time utilities", "#4A6CD4"},
            {"Clipboard", "clip", "Copy & paste text", "#5CB712"}
    };

    private ZxProject project;
    private ZxActivitySpec activity;
    private ZxEventLogic currentEvent;
    private int activeTab = 0; // 0=BLOCKS, 1=EVENTS, 2=COMPONENTS

    private TextView[] tabBtns = new TextView[3];
    private LinearLayout contentContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LogicBlockCatalog.load(this);

        String pid = getIntent().getStringExtra("project_id");
        String aid = getIntent().getStringExtra("activity_id");
        String eventHint = getIntent().getStringExtra("event_name");

        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        if (project.components == null) project.components = new ArrayList<>();

        activity = project.findActivityById(aid);
        if (activity == null) activity = project.findStartActivity();
        if (activity == null) { finish(); return; }

        if (eventHint != null && !eventHint.isEmpty()) {
            currentEvent = activity.getOrCreateEvent(eventHint, formatEventDisplay(eventHint));
        } else {
            currentEvent = activity.getOrCreateEvent("onCreate", "onCreate (Start)");
        }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Logic Studio",
                activity.displayTitle + " • " + LogicBlockCatalog.load(this).blocks.size() + " blocks",
                "▶ Test Live", v -> {
                    save();
                    Intent pi = new Intent(this, ScreenPreviewActivity.class);
                    pi.putExtra("project_id", project.id);
                    pi.putExtra("activity_id", activity.id);
                    startActivity(pi);
                }));
        root.addView(UiKit.divider(this));

        // 3 Tabs: BLOCKS | EVENTS | COMPONENTS
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackgroundColor(Color.parseColor("#0A0D12"));
        int tp = ColorUtil.dp(this, 6);
        tabBar.setPadding(tp, tp, tp, tp);
        String[] labels = new String[]{"BLOCKS", "EVENTS", "COMPONENTS"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView tb = new TextView(this);
            tb.setText(labels[i]);
            tb.setGravity(Gravity.CENTER);
            tb.setTextSize(Responsive.safeSp(this, 11.5f));
            tb.setTypeface(Typeface.DEFAULT_BOLD);
            tb.setMinHeight(ColorUtil.dp(this, 38));
            tb.setOnClickListener(v -> { activeTab = idx; updateTabs(); renderTab(); });
            tabBtns[i] = tb;
            tabBar.addView(tb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(tabBar);
        root.addView(UiKit.divider(this));

        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        contentContainer.setPadding(ph, ColorUtil.dp(this, 12), ph, ColorUtil.dp(this, 24));

        ScrollView scroll = Responsive.wrapScrollable(this, contentContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        updateTabs();
        renderTab();
    }

    private void updateTabs() {
        for (int i = 0; i < 3; i++) {
            boolean sel = i == activeTab;
            tabBtns[i].setBackground(sel ? ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 9), 0, 0) : null);
            tabBtns[i].setTextColor(sel ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
        }
    }

    private void renderTab() {
        contentContainer.removeAllViews();
        if (activeTab == 0) renderBlocksTab();
        else if (activeTab == 1) renderEventsTab();
        else renderComponentsTab();
    }

    private void renderBlocksTab() {
        // Active event pill + add block button
        LinearLayout topCard = UiKit.makeCard(this, true);
        topCard.addView(UiKit.label(this, "Event: " + currentEvent.displayName, 14f, Color.WHITE, true));
        topCard.addView(UiKit.label(this, currentEvent.blocks.size() + " blocks • executes top to bottom in real time", 11.5f, UiKit.TEXT_SECONDARY, false));
        LinearLayout btns = UiKit.makeResponsivePair(this,
                UiKit.primaryButton(this, "+ Add Block (" + LogicBlockCatalog.load(this).blocks.size() + ")", v -> showBlockPickerDialog()),
                UiKit.secondaryButton(this, "Switch Event", v -> { activeTab = 1; updateTabs(); renderTab(); }),
                1.3f, 0.9f);
        btns.setPadding(0, ColorUtil.dp(this, 8), 0, 0);
        topCard.addView(btns);
        contentContainer.addView(topCard);

        StringBuilder code = new StringBuilder();
        if (currentEvent.blocks.isEmpty()) {
            LinearLayout empty = UiKit.makeCard(this, false);
            empty.addView(UiKit.label(this, "No blocks yet", 14f, Color.WHITE, true));
            empty.addView(UiKit.label(this, "Tap '+ Add Block' to add Toasts, Navigation, Variables, Lists, Animations, Firebase, Supabase, API calls & more!", 12f, UiKit.TEXT_SECONDARY, false));
            contentContainer.addView(empty);
            code.append("// Add blocks above to generate live Java/Kotlin code");
        } else {
            for (int i = 0; i < currentEvent.blocks.size(); i++) {
                final int idx = i;
                ZxLogicBlock b = currentEvent.blocks.get(i);
                int accent = ColorUtil.parseSafe(b.colorHex, UiKit.NEON);

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                int p = ColorUtil.dp(this, 11);
                card.setPadding(p, p, p, p);
                card.setBackground(ColorUtil.roundRect(
                        Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent)),
                        ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), accent));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.bottomMargin = ColorUtil.dp(this, 8);
                card.setLayoutParams(clp);

                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                top.addView(UiKit.badge(this, b.category, accent));
                TextView title = UiKit.label(this, "  " + b.summary(), 12.5f, Color.WHITE, true);
                top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                Switch sw = new Switch(this);
                sw.setChecked(b.enabled);
                sw.setOnCheckedChangeListener((btn, ch) -> { b.enabled = ch; save(); renderTab(); });
                top.addView(sw);
                card.addView(top);

                LinearLayout ops = new LinearLayout(this);
                ops.setOrientation(LinearLayout.HORIZONTAL);
                ops.setPadding(0, ColorUtil.dp(this, 7), 0, 0);
                ops.addView(opChip("Edit", () -> showEditBlockDialog(b, false)));
                ops.addView(opChip("Copy", () -> {
                    ZxLogicBlock dup = new ZxLogicBlock(b.opcode, b.category, b.colorHex, b.param1, b.param2);
                    currentEvent.blocks.add(idx + 1, dup);
                    save(); renderTab();
                }));
                ops.addView(opChip("↑", () -> {
                    if (idx > 0) { Collections.swap(currentEvent.blocks, idx, idx - 1); save(); renderTab(); }
                }));
                ops.addView(opChip("↓", () -> {
                    if (idx < currentEvent.blocks.size() - 1) { Collections.swap(currentEvent.blocks, idx, idx + 1); save(); renderTab(); }
                }));
                ops.addView(opChip("Del", () -> {
                    currentEvent.blocks.remove(idx); save(); renderTab();
                }));
                card.addView(ops);
                contentContainer.addView(card);

                String line = LogicBlockCatalog.toJavaSnippet(b);
                if (!line.isEmpty()) code.append(line).append('\n');
            }
        }

        contentContainer.addView(UiKit.sectionLabel(this, "Live Generated Java Preview"));
        LinearLayout codeCard = UiKit.makeCard(this, false);
        codeCard.setBackground(ColorUtil.roundRect(Color.parseColor("#040608"), ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        TextView tvCode = new TextView(this);
        tvCode.setTypeface(Typeface.MONOSPACE);
        tvCode.setTextSize(Responsive.safeSp(this, 10.5f));
        tvCode.setTextColor(UiKit.NEON);
        tvCode.setText(code.toString().trim());
        codeCard.addView(tvCode);
        contentContainer.addView(codeCard);
    }

    private void renderEventsTab() {
        contentContainer.addView(UiKit.sectionLabel(this, "Activity Lifecycle Events"));
        addEventRow("onCreate", "onCreate (Screen Start)", "#00FF87");
        addEventRow("onResume", "onResume (Return to Screen)", "#00E5FF");

        contentContainer.addView(UiKit.sectionLabel(this, "Widget Click & Toggle Events"));
        for (ZxWidgetSpec w : activity.widgets) {
            if ("SWITCH".equals(w.type)) {
                addEventRow("onSwitch:" + w.id, "onSwitch: " + w.label, "#FFB300");
            } else {
                addEventRow("onClick:" + w.id, "onClick: " + w.label + " [" + w.type + "]", "#9C7BFF");
            }
        }
    }

    private void addEventRow(String evKey, String evTitle, String hex) {
        ZxEventLogic existing = null;
        if (activity.eventLogic != null) {
            for (ZxEventLogic e : activity.eventLogic) {
                if (evKey.equals(e.eventName)) { existing = e; break; }
            }
        }
        int count = existing != null && existing.blocks != null ? existing.blocks.size() : 0;
        LinearLayout c = UiKit.makeCard(this, evKey.equals(currentEvent.eventName));
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setOnClickListener(v -> {
            currentEvent = activity.getOrCreateEvent(evKey, evTitle);
            activeTab = 0;
            updateTabs();
            renderTab();
        });
        c.addView(UiKit.label(this, evTitle, 13.5f, Color.WHITE, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(UiKit.badge(this, count + " blocks", ColorUtil.parseSafe(hex, UiKit.NEON)));
        contentContainer.addView(c);
    }

    private void renderComponentsTab() {
        contentContainer.addView(UiKit.primaryButton(this, "+ Add Ready-Made Component", v -> showAddComponentDialog()));
        contentContainer.addView(UiKit.sectionLabel(this, "Project Components (" + project.components.size() + ")"));
        for (ZxComponentSpec comp : project.components) {
            LinearLayout c = UiKit.makeCard(this, false);
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            int col = ColorUtil.parseSafe(comp.colorHex, UiKit.CYAN);
            top.addView(UiKit.badge(this, comp.type, col));
            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.VERTICAL);
            meta.setPadding(ColorUtil.dp(this, 10), 0, 0, 0);
            meta.addView(UiKit.label(this, comp.name, 14f, Color.WHITE, true));
            meta.addView(UiKit.label(this, comp.description, 11.5f, UiKit.TEXT_SECONDARY, false));
            top.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = UiKit.badge(this, "✕", UiKit.RED);
            del.setOnClickListener(v -> {
                project.components.remove(comp);
                save();
                renderTab();
            });
            top.addView(del);
            c.addView(top);
            contentContainer.addView(c);
        }
    }

    private void showAddComponentDialog() {
        String[] items = new String[READY_COMPONENTS.length];
        for (int i = 0; i < READY_COMPONENTS.length; i++) {
            items[i] = READY_COMPONENTS[i][0] + " — " + READY_COMPONENTS[i][2];
        }
        new AlertDialog.Builder(this)
                .setTitle("Add Component")
                .setItems(items, (d, which) -> {
                    String[] r = READY_COMPONENTS[which];
                    EditText nameEt = UiKit.makeInput(this, "Component variable name", r[1], 0);
                    new AlertDialog.Builder(this)
                            .setTitle("Name for " + r[0])
                            .setView(nameEt)
                            .setPositiveButton("Add", (dd, ww) -> {
                                String nm = nameEt.getText().toString().trim().replaceAll("[^a-zA-Z0-9_]", "");
                                if (nm.isEmpty()) nm = r[1];
                                project.components.add(new ZxComponentSpec(r[0], nm, r[2], r[3]));
                                save();
                                renderTab();
                                Toast.makeText(this, "Added component: " + nm, Toast.LENGTH_SHORT).show();
                            }).setNegativeButton("Cancel", null).show();
                }).show();
    }

    private void showBlockPickerDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ColorUtil.roundRect(Color.parseColor("#0B0E14"), ColorUtil.dp(this, 18), ColorUtil.dp(this, 1), UiKit.STROKE));
        int p = ColorUtil.dp(this, 14);
        root.setPadding(p, p, p, p);

        LogicBlockCatalog.BlocksFile bf = LogicBlockCatalog.load(this);
        root.addView(UiKit.label(this, "Block Palette (" + bf.blocks.size() + " blocks)", 15.5f, Color.WHITE, true));
        EditText search = UiKit.makeInput(this, "Search toast, open, firebase, anim...", "", 0);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = ColorUtil.dp(this, 8);
        root.addView(search, slp);

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(catRow);
        root.addView(catScroll);

        ScrollView listScroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(list);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.50f);
        root.addView(listScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));
        root.addView(UiKit.secondaryButton(this, "Close", v -> dialog.dismiss()));

        final String[] activeCat = {"All"};
        final Runnable[] renderList = new Runnable[1];
        final Runnable[] renderCats = new Runnable[1];

        renderCats[0] = () -> {
            catRow.removeAllViews();
            List<String> names = new ArrayList<>();
            names.add("All");
            for (LogicBlockCatalog.CategorySpec cs : bf.categories) names.add(cs.name);
            for (String cn : names) {
                boolean sel = cn.equals(activeCat[0]);
                TextView chip = UiKit.badge(this, cn, sel ? UiKit.NEON : UiKit.TEXT_SECONDARY);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = ColorUtil.dp(this, 6);
                lp.bottomMargin = ColorUtil.dp(this, 6);
                chip.setOnClickListener(v -> { activeCat[0] = cn; renderCats[0].run(); renderList[0].run(); });
                catRow.addView(chip, lp);
            }
        };

        renderList[0] = () -> {
            list.removeAllViews();
            for (LogicBlockCatalog.BlockSpec spec : LogicBlockCatalog.search(this, search.getText().toString(), activeCat[0])) {
                int col = ColorUtil.parseSafe(spec.color, UiKit.NEON);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(ColorUtil.roundRect(
                        Color.argb(42, Color.red(col), Color.green(col), Color.blue(col)),
                        ColorUtil.dp(this, 10), ColorUtil.dp(this, 1), col));
                int rp = ColorUtil.dp(this, 10);
                row.setPadding(rp, rp, rp, rp);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = ColorUtil.dp(this, 6);
                row.setLayoutParams(rlp);
                row.addView(UiKit.badge(this, spec.category, col));
                row.addView(UiKit.label(this, "  " + spec.title, 13f, Color.WHITE, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.setOnClickListener(v -> {
                    dialog.dismiss();
                    ZxLogicBlock b = new ZxLogicBlock(spec.opcode, spec.category, spec.color, "", "");
                    showEditBlockDialog(b, true);
                });
                list.addView(row);
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { renderList[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        renderCats[0].run();
        renderList[0].run();
        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            int w = Math.min(getResources().getDisplayMetrics().widthPixels - ColorUtil.dp(this, 20), Responsive.maxContentWidthPx(this));
            dialog.getWindow().setLayout(w > 0 ? w : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();
    }

    private void showEditBlockDialog(ZxLogicBlock block, boolean isNew) {
        LogicBlockCatalog.BlockSpec spec = LogicBlockCatalog.find(this, block.opcode);
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 18);
        ll.setPadding(p, p, p, p);

        final EditText p1 = (spec.hint1 != null && !spec.hint1.isEmpty()) ? UiKit.makeInput(this, spec.hint1, block.param1, 0) : null;
        if (p1 != null && "ADD_SOURCE_DIRECTLY".equals(block.opcode)) {
            p1.setSingleLine(false);
            p1.setMinLines(4);
            p1.setMaxLines(10);
            p1.setGravity(Gravity.TOP | Gravity.START);
            p1.setTypeface(Typeface.MONOSPACE);
            p1.setTextSize(Responsive.safeSp(this, 12f));
        }
        final EditText p2 = (spec.hint2 != null && !spec.hint2.isEmpty()) ? UiKit.makeInput(this, spec.hint2, block.param2, 0) : null;
        if (p1 != null) { ll.addView(UiKit.label(this, spec.hint1, 12f, UiKit.TEXT_SECONDARY, true)); ll.addView(p1); }
        if (p2 != null) { ll.addView(UiKit.label(this, spec.hint2, 12f, UiKit.TEXT_SECONDARY, true)); ll.addView(p2); }
        if (p1 == null && p2 == null) {
            ll.addView(UiKit.label(this, "No extra parameters needed.", 13f, UiKit.TEXT_SECONDARY, false));
        }

        new AlertDialog.Builder(this)
                .setTitle(spec.title)
                .setView(ll)
                .setPositiveButton(isNew ? "Add Block" : "Save", (d, w) -> {
                    if (p1 != null) block.param1 = p1.getText().toString().trim();
                    if (p2 != null) block.param2 = p2.getText().toString().trim();
                    if (isNew) currentEvent.blocks.add(block);
                    save();
                    renderTab();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String formatEventDisplay(String key) {
        if (key.startsWith("onClick:")) {
            ZxWidgetSpec w = activity.findWidgetById(key.substring("onClick:".length()));
            return w != null ? "onClick: " + w.label : "onClick";
        }
        return key;
    }

    private TextView opChip(String text, Runnable click) {
        TextView tv = UiKit.badge(this, text, "Del".equals(text) ? UiKit.RED : UiKit.TEXT_PRIMARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = ColorUtil.dp(this, 6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
        ZxApplication.get().projects().syncSourceFolder(project);
    }
}
