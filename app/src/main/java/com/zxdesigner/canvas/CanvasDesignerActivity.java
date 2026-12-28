package com.zxdesigner.canvas;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.zxdesigner.ui.BaseZxActivity;

import com.google.gson.Gson;
import com.zxdesigner.R;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.actions.ActionEditorDialog;
import com.zxdesigner.builder.BuildApkActivity;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxAssetSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.properties.WidgetPropertySheet;
import com.zxdesigner.ui.ScreenPreviewActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;
import com.zxdesigner.widget.WidgetRegistry;
import com.zxdesigner.widget.WidgetViewFactory;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Screen 9 — Visual Canvas Designer.
 * Full mobile-friendly visual builder with:
 * - Actual phone-like preview frame occupying most of the screen
 * - Drag & drop from widget toolbar + tap-to-add
 * - Move, corner resize handle, select, multi-select, group/ungroup
 * - Duplicate, delete, undo/redo, zoom, grid guides, alignment snap, layers sheet
 * - Compact horizontally scrollable bottom widget library
 */
public class CanvasDesignerActivity extends BaseZxActivity {
    private static final float VIRTUAL_W = 360f;
    private static final float VIRTUAL_H = 720f;
    private static final float GRID_STEP = 8f;

    private ZxProject project;
    private ZxActivitySpec activity;
    private final Gson gson = new Gson();
    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();
    private final Set<String> selectedIds = new HashSet<>();

    private String currentCategory = WidgetRegistry.CAT_BASIC;
    private boolean showGrid = true;
    private boolean multiSelectMode = false;
    private static ZxWidgetSpec widgetClipboard = null;
    private float zoom = 1.0f;
    private int baseFrameW = 0;
    private int baseFrameH = 0;
    private ZxWidgetSpec imageTargetWidget;

    private FrameLayout phoneFrame;
    private FrameLayout widgetLayer;
    private View gridOverlay;
    private TextView screenNameTv, zoomTv;
    private LinearLayout selectionBar;
    private LinearLayout categoryRow;
    private LinearLayout widgetPaletteRow;

    private final ActivityResultLauncher<String> galleryPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && imageTargetWidget != null) {
                    String path = ZxApplication.get().projects().importUriToProjectAssets(
                            project.id, uri, "widget_img.png", ZxAssetSpec.TYPE_IMAGE);
                    if (!path.isEmpty()) {
                        pushUndo();
                        imageTargetWidget.setProp("imagePath", path);
                        save();
                        renderCanvas();
                        Toast.makeText(this, "Image applied to " + imageTargetWidget.label, Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        String aid = getIntent().getStringExtra("activity_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        activity = project.findActivityById(aid);
        if (activity == null) activity = project.findStartActivity();
        if (activity == null) { finish(); return; }

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(buildTopToolbar());
        root.addView(buildUtilityStrip());
        root.addView(UiKit.divider(this));

        // Center Canvas Stage (occupies MOST of available screen!)
        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.parseColor("#040608"));
        stage.setOnClickListener(v -> {
            selectedIds.clear();
            renderCanvas();
        });

        phoneFrame = new FrameLayout(this);
        phoneFrame.setBackgroundResource(R.drawable.bg_phone_frame);
        phoneFrame.setClipToOutline(true);

        widgetLayer = new FrameLayout(this);
        phoneFrame.addView(widgetLayer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        gridOverlay = new View(this) {
            private final Paint paint = new Paint();
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                if (!showGrid) return;
                paint.setColor(0x1800FF87);
                paint.setStrokeWidth(1f);
                float step = getWidth() / 12f;
                for (float x = step; x < getWidth(); x += step) canvas.drawLine(x, 0, x, getHeight(), paint);
                for (float y = step; y < getHeight(); y += step) canvas.drawLine(0, y, getWidth(), y, paint);
            }
        };
        phoneFrame.addView(gridOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Accept drag & drop from bottom widget palette directly onto the phone canvas!
        phoneFrame.setOnDragListener((v, event) -> {
            if (event.getAction() == DragEvent.ACTION_DROP) {
                String type = event.getClipData().getItemAt(0).getText().toString();
                float vx = (event.getX() / Math.max(1f, phoneFrame.getWidth())) * VIRTUAL_W;
                float vy = (event.getY() / Math.max(1f, phoneFrame.getHeight())) * VIRTUAL_H;
                addWidget(type, Math.max(4, vx - 60), Math.max(16, vy - 24));
                return true;
            }
            return true;
        });

        FrameLayout.LayoutParams pfLp = new FrameLayout.LayoutParams(
                ColorUtil.dp(this, 240), ColorUtil.dp(this, 480), Gravity.CENTER);
        stage.addView(phoneFrame, pfLp);

        stage.addOnLayoutChangeListener((v, left, top, right, bottom, ol, ot, or, ob) -> {
            int aw = right - left;
            int ah = bottom - top;
            if (aw > 80 && ah > 160) {
                int[] fit = Responsive.fitPhoneFrame(aw, ah);
                if (fit[0] != baseFrameW || fit[1] != baseFrameH) {
                    baseFrameW = fit[0];
                    baseFrameH = fit[1];
                    v.post(this::applyCanvasZoom);
                }
            }
        });

        // Selected widget floating quick bar (scrollable on narrow screens / large fonts)
        HorizontalScrollView sbScroll = new HorizontalScrollView(this);
        sbScroll.setHorizontalScrollBarEnabled(false);
        selectionBar = new LinearLayout(this);
        selectionBar.setOrientation(LinearLayout.HORIZONTAL);
        selectionBar.setGravity(Gravity.CENTER);
        selectionBar.setBackground(ColorUtil.roundRect(Color.parseColor("#EE10151C"), ColorUtil.dp(this, 14), ColorUtil.dp(this, 1), UiKit.NEON));
        selectionBar.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 6), ColorUtil.dp(this, 8), ColorUtil.dp(this, 6));
        selectionBar.setVisibility(View.GONE);
        sbScroll.addView(selectionBar);
        FrameLayout.LayoutParams sbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sbLp.bottomMargin = ColorUtil.dp(this, 8);
        stage.addView(sbScroll, sbLp);

        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(UiKit.divider(this));
        root.addView(buildBottomWidgetToolbar());
        setContentView(root);

        renderCategoryBar();
        renderWidgetPalette();
        renderCanvas();
    }

    private LinearLayout buildTopToolbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#080B0F"));
        bar.setPadding(ColorUtil.dp(this, 6), ColorUtil.dp(this, 8), ColorUtil.dp(this, 6), ColorUtil.dp(this, 8));

        bar.addView(iconBtn(R.drawable.ic_back, v -> { save(); finish(); }));

        screenNameTv = UiKit.label(this, activity.displayTitle + " ▾", 14.5f, Color.WHITE, true);
        screenNameTv.setPadding(ColorUtil.dp(this, 4), ColorUtil.dp(this, 6), ColorUtil.dp(this, 4), ColorUtil.dp(this, 6));
        screenNameTv.setOnClickListener(v -> showActivitySwitcher());
        bar.addView(screenNameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(iconBtn(R.drawable.ic_undo, v -> undo()));
        bar.addView(iconBtn(R.drawable.ic_redo, v -> redo()));
        bar.addView(iconBtn(R.drawable.ic_play, v -> {
            save();
            Intent i = new Intent(this, ScreenPreviewActivity.class);
            i.putExtra("project_id", project.id);
            i.putExtra("activity_id", activity.id);
            startActivity(i);
        }));
        bar.addView(iconBtn(R.drawable.ic_save, v -> {
            save();
            Toast.makeText(this, "Saved " + activity.displayTitle, Toast.LENGTH_SHORT).show();
        }));
        return bar;
    }

    private View buildUtilityStrip() {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#0B0E13"));
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 6), ColorUtil.dp(this, 8), ColorUtil.dp(this, 6));

        strip.addView(miniTool("−", () -> { zoom = Math.max(0.65f, zoom - 0.1f); applyCanvasZoom(); }));
        zoomTv = UiKit.label(this, "100%", 11.5f, UiKit.TEXT_SECONDARY, true);
        zoomTv.setPadding(ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 6), 0);
        strip.addView(zoomTv);
        strip.addView(miniTool("+", () -> { zoom = Math.min(1.25f, zoom + 0.1f); applyCanvasZoom(); }));

        strip.addView(miniTool("Grid", () -> { showGrid = !showGrid; gridOverlay.invalidate(); }));
        strip.addView(miniTool("Layers", this::showLayersSheet));
        strip.addView(miniTool("Multi", () -> {
            multiSelectMode = !multiSelectMode;
            Toast.makeText(this, multiSelectMode ? "Multi-select ON" : "Multi-select OFF", Toast.LENGTH_SHORT).show();
        }));
        strip.addView(miniTool("Group", this::groupOrUngroupSelected));
        strip.addView(miniTool("Paste", () -> {
            if (widgetClipboard == null) {
                Toast.makeText(this, "Select a widget & tap Copy first", Toast.LENGTH_SHORT).show();
                return;
            }
            pushUndo();
            ZxWidgetSpec pasted = widgetClipboard.deepCopy();
            pasted.x = Math.min(VIRTUAL_W - 40, pasted.x + 12);
            pasted.y = Math.min(VIRTUAL_H - 40, pasted.y + 16);
            activity.widgets.add(pasted);
            selectedIds.clear();
            selectedIds.add(pasted.id);
            save();
            renderCanvas();
            Toast.makeText(this, "Pasted " + pasted.label, Toast.LENGTH_SHORT).show();
        }));

        strip.addView(miniTool("Code", () -> {
            save();
            Intent ci = new Intent(this, com.zxdesigner.codegen.CodeViewerActivity.class);
            ci.putExtra("project_id", project.id);
            ci.putExtra("focus_class", com.zxdesigner.codegen.ProjectCodeGenerator.sanitizeClassName(activity.name));
            startActivity(ci);
        }));

        TextView buildPill = UiKit.badge(this, "BUILD APK", UiKit.NEON);
        LinearLayout.LayoutParams bpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bpLp.leftMargin = ColorUtil.dp(this, 8);
        buildPill.setOnClickListener(v -> {
            save();
            Intent i = new Intent(this, BuildApkActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });
        strip.addView(buildPill, bpLp);
        hsv.addView(strip);
        return hsv;
    }

    private LinearLayout buildBottomWidgetToolbar() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Color.parseColor("#080B0F"));
        panel.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 6), ColorUtil.dp(this, 8), ColorUtil.dp(this, 8));

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        categoryRow = new LinearLayout(this);
        categoryRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(categoryRow);
        panel.addView(catScroll);

        HorizontalScrollView palScroll = new HorizontalScrollView(this);
        palScroll.setHorizontalScrollBarEnabled(false);
        palScroll.setPadding(0, ColorUtil.dp(this, 6), 0, 0);
        widgetPaletteRow = new LinearLayout(this);
        widgetPaletteRow.setOrientation(LinearLayout.HORIZONTAL);
        palScroll.addView(widgetPaletteRow);
        panel.addView(palScroll);
        return panel;
    }

    private void renderCategoryBar() {
        categoryRow.removeAllViews();
        TextView aarBtn = new TextView(this);
        aarBtn.setText("+ 1056 AAR");
        aarBtn.setTextSize(Responsive.safeSp(this, 10.5f));
        aarBtn.setTypeface(Typeface.DEFAULT_BOLD);
        aarBtn.setTextColor(UiKit.NEON_DARK);
        aarBtn.setBackground(ColorUtil.roundRect(UiKit.CYAN, ColorUtil.dp(this, 8), 0, 0));
        aarBtn.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 5), ColorUtil.dp(this, 10), ColorUtil.dp(this, 5));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.rightMargin = ColorUtil.dp(this, 6);
        aarBtn.setOnClickListener(v -> com.zxdesigner.widget.WidgetPackPickerDialog.show(this, pw -> {
            pushUndo();
            ZxWidgetSpec w = WidgetRegistry.instantiate(pw.type, 20, 120 + (activity.widgets.size() * 14) % 300);
            w.label = pw.name;
            w.width = pw.w;
            w.height = pw.h;
            w.setProp("title", pw.name);
            w.setProp("text", pw.name);
            w.zIndex = activity.widgets.size();
            activity.widgets.add(w);
            autoConnectMenuWidgets(w);
            selectedIds.clear();
            selectedIds.add(w.id);
            save();
            renderCanvas();
            Toast.makeText(this, "Added " + pw.name, Toast.LENGTH_SHORT).show();
        }));
        categoryRow.addView(aarBtn, alp);

        for (String cat : WidgetRegistry.getCategories()) {
            boolean sel = cat.equals(currentCategory);
            TextView tv = new TextView(this);
            tv.setText(cat);
            tv.setTextSize(11f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(sel ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
            tv.setBackground(ColorUtil.roundRect(sel ? UiKit.NEON : UiKit.CARD, ColorUtil.dp(this, 8), ColorUtil.dp(this, 1), sel ? UiKit.NEON : UiKit.STROKE));
            tv.setPadding(ColorUtil.dp(this, 11), ColorUtil.dp(this, 5), ColorUtil.dp(this, 11), ColorUtil.dp(this, 5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ColorUtil.dp(this, 6);
            tv.setOnClickListener(v -> {
                currentCategory = cat;
                renderCategoryBar();
                renderWidgetPalette();
            });
            categoryRow.addView(tv, lp);
        }
    }

    private void renderWidgetPalette() {
        widgetPaletteRow.removeAllViews();
        for (WidgetRegistry.WidgetMeta m : WidgetRegistry.getByCategory(currentCategory)) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(this, 10), ColorUtil.dp(this, 1), UiKit.STROKE));
            int pad = ColorUtil.dp(this, 6);
            box.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ColorUtil.dp(this, 74), ColorUtil.dp(this, 62));
            lp.rightMargin = ColorUtil.dp(this, 7);

            TextView glyph = new TextView(this);
            glyph.setText(m.shortGlyph);
            glyph.setTextSize(14f);
            glyph.setTypeface(Typeface.DEFAULT_BOLD);
            glyph.setTextColor(ColorUtil.parseSafe(m.accentHex, UiKit.NEON));
            glyph.setGravity(Gravity.CENTER);
            box.addView(glyph);

            TextView lbl = new TextView(this);
            lbl.setText(m.label);
            lbl.setTextSize(10f);
            lbl.setTextColor(UiKit.TEXT_PRIMARY);
            lbl.setSingleLine(true);
            lbl.setGravity(Gravity.CENTER);
            lbl.setPadding(0, ColorUtil.dp(this, 3), 0, 0);
            box.addView(lbl);

            // Tap-to-add for touch devices
            box.setOnClickListener(v -> addWidget(m.type, 24, 120 + (activity.widgets.size() * 14) % 300));
            // Long-press drag-and-drop to canvas
            box.setOnLongClickListener(v -> {
                ClipData cd = ClipData.newPlainText("widget_type", m.type);
                v.startDragAndDrop(cd, new View.DragShadowBuilder(v), null, 0);
                return true;
            });
            widgetPaletteRow.addView(box, lp);
        }
    }

    private void addWidget(String type, float x, float y) {
        pushUndo();
        ZxWidgetSpec w = WidgetRegistry.instantiate(type, x, y);
        w.zIndex = activity.widgets.size();
        activity.widgets.add(w);
        autoConnectMenuWidgets(w);
        selectedIds.clear();
        selectedIds.add(w.id);
        save();
        renderCanvas();
    }

    /**
     * Auto-connect: HEADER auto-creates a Side Menu (MENU_DRAWER) on the same screen
     * and wires its ☰ button to TOGGLE_DRAWER. MENU_DRAWER auto-creates a HEADER if
     * none exists. Menu items auto-fill from the project's screen names so navigation
     * links work without manual setup.
     */
    private void autoConnectMenuWidgets(ZxWidgetSpec added) {
        if (added == null) return;
        if ("HEADER".equals(added.type)) {
            added.setProp("showMenu", "true");
            if (added.action == null) added.action = new com.zxdesigner.model.ZxActionSpec();
            added.action.type = com.zxdesigner.model.ZxActionSpec.TOGGLE_DRAWER;
            ZxWidgetSpec drawer = findWidgetOfType("MENU_DRAWER");
            if (drawer == null) {
                ZxWidgetSpec d = WidgetRegistry.instantiate("MENU_DRAWER", 8, 90);
                d.label = "Side Menu";
                d.zIndex = activity.widgets.size();
                String items = buildMenuItemsFromScreens();
                if (!items.isEmpty()) d.setProp("items", items);
                activity.widgets.add(d);
                Toast.makeText(this, "☰ Header + Side Menu auto-connected! Tap ☰ in preview to open the drawer.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "☰ Header connected to existing Side Menu.", Toast.LENGTH_SHORT).show();
            }
        } else if ("MENU_DRAWER".equals(added.type)) {
            String items = buildMenuItemsFromScreens();
            if (!items.isEmpty()) added.setProp("items", items);
            ZxWidgetSpec header = findWidgetOfType("HEADER");
            if (header == null) {
                ZxWidgetSpec h = WidgetRegistry.instantiate("HEADER", 16, 16);
                h.label = "App Header";
                h.zIndex = activity.widgets.size();
                h.setProp("showMenu", "true");
                if (h.action == null) h.action = new com.zxdesigner.model.ZxActionSpec();
                h.action.type = com.zxdesigner.model.ZxActionSpec.TOGGLE_DRAWER;
                activity.widgets.add(h);
                Toast.makeText(this, "☰ Header auto-added & connected to this Side Menu!", Toast.LENGTH_LONG).show();
            } else {
                header.setProp("showMenu", "true");
                if (header.action == null) header.action = new com.zxdesigner.model.ZxActionSpec();
                header.action.type = com.zxdesigner.model.ZxActionSpec.TOGGLE_DRAWER;
                Toast.makeText(this, "Side Menu connected to your Header ☰ button.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private ZxWidgetSpec findWidgetOfType(String type) {
        for (ZxWidgetSpec w : activity.widgets) {
            if (type.equals(w.type)) return w;
        }
        return null;
    }

    private String buildMenuItemsFromScreens() {
        StringBuilder sb = new StringBuilder();
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled || !a.included) continue;
            String name = a.displayTitle != null && !a.displayTitle.trim().isEmpty()
                    ? a.displayTitle.trim() : a.name;
            if (name == null || name.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(",");
            sb.append(name.trim());
            if (sb.toString().split(",").length >= 8) break;
        }
        return sb.toString();
    }

    private void renderCanvas() {
        widgetLayer.removeAllViews();
        ZxThemeSpec theme = activity.useCustomTheme ? activity.themeOverride : project.globalTheme;

        // Apply activity background
        if ("GRADIENT".equals(theme.backgroundType)) {
            phoneFrame.setBackground(ColorUtil.gradientRect(
                    ColorUtil.parseSafe(theme.gradientStart, UiKit.BG),
                    ColorUtil.parseSafe(theme.gradientEnd, Color.parseColor("#0D2B1D")),
                    ColorUtil.dp(this, 24), ColorUtil.dp(this, 3), Color.parseColor("#2E3847")));
        } else {
            phoneFrame.setBackground(ColorUtil.roundRect(
                    ColorUtil.parseSafe(theme.backgroundColor, UiKit.BG),
                    ColorUtil.dp(this, 24), ColorUtil.dp(this, 3), Color.parseColor("#2E3847")));
        }
        if ("IMAGE".equals(theme.backgroundType) && !theme.backgroundImagePath.isEmpty()
                && new File(theme.backgroundImagePath).exists()) {
            ImageView bgIv = new ImageView(this);
            Bitmap bm = BitmapFactory.decodeFile(theme.backgroundImagePath);
            if (bm != null) bgIv.setImageBitmap(bm);
            bgIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bgIv.setAlpha(theme.backgroundOpacity);
            widgetLayer.addView(bgIv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        int curW = Math.max(120, Math.round((baseFrameW > 0 ? baseFrameW : ColorUtil.dp(this, 240)) * zoom));
        int curH = Math.max(240, Math.round((baseFrameH > 0 ? baseFrameH : ColorUtil.dp(this, 480)) * zoom));
        float scaleX = curW / VIRTUAL_W;
        float scaleY = curH / VIRTUAL_H;

        List<ZxWidgetSpec> sorted = new ArrayList<>(activity.widgets);
        Collections.sort(sorted, (a, b) -> Integer.compare(a.zIndex, b.zIndex));

        for (ZxWidgetSpec w : sorted) {
            if (!w.visible) continue;
            FrameLayout wrapper = new FrameLayout(this);
            View rendered = WidgetViewFactory.build(this, w, theme, false);
            wrapper.addView(rendered, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            boolean isSel = selectedIds.contains(w.id);
            if (isSel) {
                View border = new View(this);
                border.setBackground(ColorUtil.roundRect(Color.TRANSPARENT, ColorUtil.dp(this, 6), ColorUtil.dp(this, 2), UiKit.NEON));
                wrapper.addView(border, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                // Larger touch-friendly corner resize handle (20dp)
                View handle = new View(this);
                handle.setBackground(ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 10), ColorUtil.dp(this, 2), Color.BLACK));
                FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(ColorUtil.dp(this, 20), ColorUtil.dp(this, 20), Gravity.END | Gravity.BOTTOM);
                handle.setOnTouchListener(makeResizeListener(w, scaleX, scaleY));
                wrapper.addView(handle, hlp);
            }

            FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                    Math.max(24, Math.round(w.width * scaleX)),
                    Math.max(16, Math.round(w.height * scaleY)));
            wlp.leftMargin = Math.round(w.x * scaleX);
            wlp.topMargin = Math.round(w.y * scaleY);

            wrapper.setOnTouchListener(makeDragListener(w, scaleX, scaleY));
            widgetLayer.addView(wrapper, wlp);
        }

        gridOverlay.bringToFront();
        renderSelectionBar();
    }

    private View.OnTouchListener makeDragListener(ZxWidgetSpec w, float scaleX, float scaleY) {
        return new View.OnTouchListener() {
            float downX, downY, origX, origY;
            boolean moved = false;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        origX = w.x;
                        origY = w.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = (e.getRawX() - downX) / scaleX;
                        float dy = (e.getRawY() - downY) / scaleY;
                        if (Math.abs(dx) > 4 || Math.abs(dy) > 4) {
                            if (!moved) { pushUndo(); moved = true; }
                            if (!w.locked) {
                                float nx = origX + dx;
                                float ny = origY + dy;
                                if (showGrid) {
                                    nx = Math.round(nx / GRID_STEP) * GRID_STEP;
                                    ny = Math.round(ny / GRID_STEP) * GRID_STEP;
                                }
                                w.x = Math.max(0, Math.min(VIRTUAL_W - 24, nx));
                                w.y = Math.max(0, Math.min(VIRTUAL_H - 24, ny));
                                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
                                lp.leftMargin = Math.round(w.x * scaleX);
                                lp.topMargin = Math.round(w.y * scaleY);
                                v.setLayoutParams(lp);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            if (multiSelectMode) {
                                if (selectedIds.contains(w.id)) selectedIds.remove(w.id);
                                else selectedIds.add(w.id);
                            } else {
                                selectedIds.clear();
                                selectedIds.add(w.id);
                            }
                            renderCanvas();
                        } else {
                            save();
                        }
                        return true;
                }
                return false;
            }
        };
    }

    private View.OnTouchListener makeResizeListener(ZxWidgetSpec w, float scaleX, float scaleY) {
        return new View.OnTouchListener() {
            float downX, downY, origW, origH;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    pushUndo();
                    downX = e.getRawX();
                    downY = e.getRawY();
                    origW = w.width;
                    origH = w.height;
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    w.width = Math.max(28, Math.min(VIRTUAL_W, origW + (e.getRawX() - downX) / scaleX));
                    w.height = Math.max(16, Math.min(VIRTUAL_H, origH + (e.getRawY() - downY) / scaleY));
                    View parent = (View) v.getParent();
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) parent.getLayoutParams();
                    lp.width = Math.round(w.width * scaleX);
                    lp.height = Math.round(w.height * scaleY);
                    parent.setLayoutParams(lp);
                    return true;
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    save();
                    return true;
                }
                return false;
            }
        };
    }

    private void renderSelectionBar() {
        selectionBar.removeAllViews();
        if (selectedIds.isEmpty()) {
            selectionBar.setVisibility(View.GONE);
            return;
        }
        selectionBar.setVisibility(View.VISIBLE);
        ZxWidgetSpec first = activity.findWidgetById(selectedIds.iterator().next());
        if (first == null) { selectionBar.setVisibility(View.GONE); return; }

        selectionBar.addView(selChip("Edit", () -> openProperties(first)));
        selectionBar.addView(selChip("Logic", () -> {
            save();
            Intent li = new Intent(this, com.zxdesigner.logic.LogicBlockActivity.class);
            li.putExtra("project_id", project.id);
            li.putExtra("activity_id", activity.id);
            li.putExtra("event_name", "onClick:" + first.id);
            startActivity(li);
        }));
        selectionBar.addView(selChip("Action", () -> ActionEditorDialog.show(this, project, first, () -> { save(); renderCanvas(); })));
        selectionBar.addView(selChip("Copy", () -> {
            pushUndo();
            ZxWidgetSpec dup = first.deepCopy();
            widgetClipboard = first.deepCopy();
            activity.widgets.add(dup);
            selectedIds.clear();
            selectedIds.add(dup.id);
            save(); renderCanvas();
            Toast.makeText(this, "Duplicated & saved to Paste clipboard", Toast.LENGTH_SHORT).show();
        }));
        selectionBar.addView(selChip("Center H", () -> {
            pushUndo();
            first.x = Math.max(0, (VIRTUAL_W - first.width) / 2f);
            save(); renderCanvas();
        }));
        selectionBar.addView(selChip("Full W", () -> {
            pushUndo();
            first.x = 16f;
            first.width = VIRTUAL_W - 32f;
            save(); renderCanvas();
        }));
        selectionBar.addView(selChip("◀", () -> nudgeSelected(first, -4, 0)));
        selectionBar.addView(selChip("▲", () -> nudgeSelected(first, 0, -4)));
        selectionBar.addView(selChip("▼", () -> nudgeSelected(first, 0, 4)));
        selectionBar.addView(selChip("▶", () -> nudgeSelected(first, 4, 0)));
        selectionBar.addView(selChip("Front", () -> {
            pushUndo();
            first.zIndex = activity.widgets.size() + 2;
            save(); renderCanvas();
        }));
        selectionBar.addView(selChip("Del", () -> {
            pushUndo();
            activity.widgets.removeIf(item -> selectedIds.contains(item.id));
            selectedIds.clear();
            save(); renderCanvas();
        }));
    }

    private void nudgeSelected(ZxWidgetSpec w, float dx, float dy) {
        if (w.locked) { Toast.makeText(this, "Widget is locked", Toast.LENGTH_SHORT).show(); return; }
        pushUndo();
        w.x = Math.max(0, Math.min(VIRTUAL_W - 24, w.x + dx));
        w.y = Math.max(0, Math.min(VIRTUAL_H - 24, w.y + dy));
        save();
        renderCanvas();
    }

    private void openProperties(ZxWidgetSpec w) {
        WidgetPropertySheet.show(this, project, w, new WidgetPropertySheet.Listener() {
            @Override public void onPropertyChanged() { save(); renderCanvas(); }
            @Override public void onPickImageForWidget(ZxWidgetSpec widget) {
                imageTargetWidget = widget;
                galleryPicker.launch("image/*");
            }
            @Override public void onDeleteWidget(ZxWidgetSpec widget) {
                pushUndo();
                activity.widgets.remove(widget);
                selectedIds.remove(widget.id);
                save(); renderCanvas();
            }
            @Override public void onDuplicateWidget(ZxWidgetSpec widget) {
                pushUndo();
                ZxWidgetSpec dup = widget.deepCopy();
                activity.widgets.add(dup);
                selectedIds.clear();
                selectedIds.add(dup.id);
                save(); renderCanvas();
            }
        });
    }

    private void showLayersSheet() {
        String[] labels = new String[activity.widgets.size()];
        for (int i = 0; i < activity.widgets.size(); i++) {
            ZxWidgetSpec w = activity.widgets.get(i);
            labels[i] = (w.visible ? "👁 " : "◌ ") + w.label + " (" + w.type + ")" + (w.groupId.isEmpty() ? "" : " [Grouped]");
        }
        new AlertDialog.Builder(this)
                .setTitle("Layers (" + activity.widgets.size() + ")")
                .setItems(labels, (d, idx) -> {
                    ZxWidgetSpec w = activity.widgets.get(idx);
                    selectedIds.clear();
                    selectedIds.add(w.id);
                    renderCanvas();
                    openProperties(w);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showActivitySwitcher() {
        String[] names = new String[project.activities.size()];
        for (int i = 0; i < project.activities.size(); i++) {
            ZxActivitySpec a = project.activities.get(i);
            names[i] = a.displayTitle + (a.id.equals(activity.id) ? " ✓" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle("Switch Activity")
                .setItems(names, (d, idx) -> {
                    save();
                    activity = project.activities.get(idx);
                    screenNameTv.setText(activity.displayTitle + " ▾");
                    selectedIds.clear();
                    undoStack.clear();
                    redoStack.clear();
                    renderCanvas();
                })
                .show();
    }

    private void groupOrUngroupSelected() {
        if (selectedIds.size() < 2) {
            Toast.makeText(this, "Enable 'Multi' & tap 2+ widgets to group.", Toast.LENGTH_SHORT).show();
            return;
        }
        pushUndo();
        String gid = UUID.randomUUID().toString();
        for (ZxWidgetSpec w : activity.widgets) {
            if (selectedIds.contains(w.id)) w.groupId = w.groupId.isEmpty() ? gid : "";
        }
        save();
        renderCanvas();
        Toast.makeText(this, "Group state toggled for " + selectedIds.size() + " widgets.", Toast.LENGTH_SHORT).show();
    }

    private void applyCanvasZoom() {
        int bw = baseFrameW > 0 ? baseFrameW : ColorUtil.dp(this, 240);
        int bh = baseFrameH > 0 ? baseFrameH : ColorUtil.dp(this, 480);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) phoneFrame.getLayoutParams();
        lp.width = Math.max(120, Math.round(bw * zoom));
        lp.height = Math.max(240, Math.round(bh * zoom));
        phoneFrame.setLayoutParams(lp);
        zoomTv.setText(Math.round(zoom * 100) + "%");
        renderCanvas();
    }

    private void pushUndo() {
        if (undoStack.size() >= 25) undoStack.removeFirst();
        undoStack.addLast(gson.toJson(activity));
        redoStack.clear();
    }

    private void undo() {
        if (undoStack.isEmpty()) { Toast.makeText(this, "Nothing to undo", Toast.LENGTH_SHORT).show(); return; }
        redoStack.addLast(gson.toJson(activity));
        ZxActivitySpec restored = gson.fromJson(undoStack.removeLast(), ZxActivitySpec.class);
        replaceCurrentActivity(restored);
    }

    private void redo() {
        if (redoStack.isEmpty()) { Toast.makeText(this, "Nothing to redo", Toast.LENGTH_SHORT).show(); return; }
        undoStack.addLast(gson.toJson(activity));
        ZxActivitySpec restored = gson.fromJson(redoStack.removeLast(), ZxActivitySpec.class);
        replaceCurrentActivity(restored);
    }

    private void replaceCurrentActivity(ZxActivitySpec restored) {
        for (int i = 0; i < project.activities.size(); i++) {
            if (project.activities.get(i).id.equals(activity.id)) {
                project.activities.set(i, restored);
                break;
            }
        }
        activity = restored;
        save();
        renderCanvas();
    }

    private ImageButton iconBtn(int res, View.OnClickListener click) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(ColorUtil.dp(this, 36), ColorUtil.dp(this, 36)));
        return b;
    }

    private TextView miniTool(String text, Runnable click) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(UiKit.TEXT_PRIMARY);
        tv.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(this, 7), ColorUtil.dp(this, 1), UiKit.STROKE));
        tv.setPadding(ColorUtil.dp(this, 8), ColorUtil.dp(this, 4), ColorUtil.dp(this, 8), ColorUtil.dp(this, 4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = ColorUtil.dp(this, 5);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    private TextView selChip(String label, Runnable click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor("Del".equals(label) ? UiKit.RED : UiKit.TEXT_PRIMARY);
        tv.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 4), ColorUtil.dp(this, 10), ColorUtil.dp(this, 4));
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
    }
}
