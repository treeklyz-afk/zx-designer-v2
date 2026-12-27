package com.zxdesigner.properties;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.zxdesigner.actions.ActionEditorDialog;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

/**
 * Screen 10 — Widget Property Editor bottom sheet.
 * Every change immediately updates the live canvas.
 */
public final class WidgetPropertySheet {
    public interface Listener {
        void onPropertyChanged();
        void onPickImageForWidget(ZxWidgetSpec widget);
        void onDeleteWidget(ZxWidgetSpec widget);
        void onDuplicateWidget(ZxWidgetSpec widget);
    }

    private WidgetPropertySheet() {}

    public static void show(Context ctx, ZxProject project, ZxWidgetSpec w, Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ColorUtil.roundRect(Color.parseColor("#0D1117"), ColorUtil.dp(ctx, 20), ColorUtil.dp(ctx, 1), UiKit.STROKE));
        int p = ColorUtil.dp(ctx, 16);
        root.setPadding(p, p, p, p);

        // Header
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout tCol = new LinearLayout(ctx);
        tCol.setOrientation(LinearLayout.VERTICAL);
        tCol.addView(UiKit.label(ctx, w.label + " Properties", 17f, Color.WHITE, true));
        tCol.addView(UiKit.label(ctx, w.type + " • " + (int) w.width + "×" + (int) w.height + "dp", 11.5f, UiKit.NEON, false));
        head.addView(tCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = UiKit.badge(ctx, "DONE", UiKit.NEON);
        close.setOnClickListener(v -> dialog.dismiss());
        head.addView(close);
        root.addView(head);

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, ColorUtil.dp(ctx, 12), 0, ColorUtil.dp(ctx, 8));

        // Image picker for image/banner widgets
        if (w.type.contains("IMAGE") || w.type.contains("BANNER") || w.type.contains("PRODUCT")) {
            body.addView(UiKit.primaryButton(ctx, "🖼  Pick Image from Gallery", v -> {
                listener.onPickImageForWidget(w);
                dialog.dismiss();
            }));
        }
        if ("ICON".equals(w.type) || w.type.contains("BUTTON")) {
            body.addView(UiKit.secondaryButton(ctx, "✦ Pick Icon from 1,200 Icon Pack", v ->
                    com.zxdesigner.icons.IconPickerDialog.show(ctx, (item, vectorXml) -> {
                        w.setProp("iconName", item.name);
                        w.setProp("iconPackFile", item.file);
                        listener.onPropertyChanged();
                    })));
        }

        // Common text/title fields based on widget type
        if ("TEXT".equals(w.type) || w.type.contains("BUTTON") || "SWITCH".equals(w.type)) {
            addField(ctx, body, "Text Content", w.prop("text", w.label), val -> { w.setProp("text", val); listener.onPropertyChanged(); });
        }
        if (w.category.equals("CARDS") || w.category.equals("BACKEND") || w.category.equals("LAYOUT") || w.type.contains("BANNER")) {
            addField(ctx, body, "Title", w.prop("title", w.label), val -> { w.setProp("title", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Subtitle / Description", w.prop("subtitle", ""), val -> { w.setProp("subtitle", val); listener.onPropertyChanged(); });
        }
        if ("INPUT".equals(w.type)) {
            addField(ctx, body, "Hint", w.prop("hint", ""), val -> { w.setProp("hint", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Input Type (TEXT / EMAIL / PASSWORD / NUMBER)", w.prop("inputType", "TEXT"), val -> { w.setProp("inputType", val.toUpperCase()); listener.onPropertyChanged(); });
            addField(ctx, body, "Validation (NONE / EMAIL / MIN_6)", w.prop("validation", "NONE"), val -> { w.setProp("validation", val.toUpperCase()); listener.onPropertyChanged(); });
            CheckBox req = new CheckBox(ctx);
            req.setText("Required field");
            req.setTextColor(UiKit.TEXT_PRIMARY);
            req.setChecked("true".equalsIgnoreCase(w.prop("required", "false")));
            req.setOnCheckedChangeListener((b, ch) -> { w.setProp("required", String.valueOf(ch)); listener.onPropertyChanged(); });
            body.addView(req);
            CheckBox pv = new CheckBox(ctx);
            pv.setText("Password visibility toggle");
            pv.setTextColor(UiKit.TEXT_PRIMARY);
            pv.setChecked("true".equalsIgnoreCase(w.prop("passwordToggle", "false")));
            pv.setOnCheckedChangeListener((b, ch) -> { w.setProp("passwordToggle", String.valueOf(ch)); listener.onPropertyChanged(); });
            body.addView(pv);
        }

        // Dimensions & Position
        body.addView(UiKit.sectionLabel(ctx, "Size & Style"));
        LinearLayout dimRow = new LinearLayout(ctx);
        dimRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText wEt = UiKit.makeInput(ctx, "Width", String.valueOf((int) w.width), 2);
        EditText hEt = UiKit.makeInput(ctx, "Height", String.valueOf((int) w.height), 2);
        EditText rEt = UiKit.makeInput(ctx, "Radius", w.prop("radius", "14"), 2);
        LinearLayout.LayoutParams dlp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dlp1.rightMargin = ColorUtil.dp(ctx, 6);
        LinearLayout.LayoutParams dlp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dlp2.rightMargin = ColorUtil.dp(ctx, 6);
        dimRow.addView(wEt, dlp1);
        dimRow.addView(hEt, dlp2);
        dimRow.addView(rEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(dimRow);

        body.addView(UiKit.secondaryButton(ctx, "Apply Size & Radius", v -> {
            try { w.width = Math.max(24, Float.parseFloat(wEt.getText().toString())); } catch (Exception ignored) {}
            try { w.height = Math.max(12, Float.parseFloat(hEt.getText().toString())); } catch (Exception ignored) {}
            w.setProp("radius", rEt.getText().toString().trim());
            listener.onPropertyChanged();
            Toast.makeText(ctx, "Updated canvas!", Toast.LENGTH_SHORT).show();
        }));

        if ("TEXT".equals(w.type)) {
            addField(ctx, body, "Font Size (sp)", w.prop("fontSize", "16"), val -> { w.setProp("fontSize", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Weight (NORMAL / BOLD)", w.prop("fontWeight", "BOLD"), val -> { w.setProp("fontWeight", val.toUpperCase()); listener.onPropertyChanged(); });
            addField(ctx, body, "Alignment (LEFT / CENTER / RIGHT)", w.prop("align", "LEFT"), val -> { w.setProp("align", val.toUpperCase()); listener.onPropertyChanged(); });
            addField(ctx, body, "Text Color HEX", w.prop("color", "#FFFFFF"), val -> { w.setProp("color", val); listener.onPropertyChanged(); });
        } else if ("GRADIENT_BUTTON".equals(w.type)) {
            addField(ctx, body, "Gradient Start HEX", w.prop("gradientStart", "#00FF87"), val -> { w.setProp("gradientStart", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Gradient End HEX", w.prop("gradientEnd", "#00E5FF"), val -> { w.setProp("gradientEnd", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Text Color HEX", w.prop("textColor", "#04120A"), val -> { w.setProp("textColor", val); listener.onPropertyChanged(); });
        } else {
            addField(ctx, body, "Background HEX", w.prop("bgColor", "#14181F"), val -> { w.setProp("bgColor", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Border Color HEX", w.prop("borderColor", "#26303D"), val -> { w.setProp("borderColor", val); listener.onPropertyChanged(); });
            addField(ctx, body, "Shadow Elevation (dp)", w.prop("shadow", "2"), val -> { w.setProp("shadow", val); listener.onPropertyChanged(); });
        }

        if (w.type.contains("IMAGE") || w.type.contains("BANNER")) {
            addField(ctx, body, "Image Fit (CENTER_CROP / FIT_CENTER / FIT_XY)", w.prop("imageFit", "CENTER_CROP"), val -> {
                w.setProp("imageFit", val.toUpperCase());
                w.setProp("scaleType", val.toUpperCase());
                listener.onPropertyChanged();
            });
        }

        // Click Action
        body.addView(UiKit.sectionLabel(ctx, "Interaction / Navigation"));
        String actLabel = "Click Action: " + (w.action != null ? w.action.summary() : "None");
        body.addView(UiKit.secondaryButton(ctx, actLabel, v ->
                ActionEditorDialog.show(ctx, project, w, listener::onPropertyChanged)));

        // Quick widget actions
        LinearLayout ops = new LinearLayout(ctx);
        ops.setOrientation(LinearLayout.HORIZONTAL);
        TextView dup = UiKit.secondaryButton(ctx, "Duplicate", v -> { listener.onDuplicateWidget(w); dialog.dismiss(); });
        LinearLayout.LayoutParams op1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        op1.rightMargin = ColorUtil.dp(ctx, 8);
        ops.addView(dup, op1);

        TextView del = new TextView(ctx);
        del.setText("Delete");
        del.setGravity(Gravity.CENTER);
        del.setTextColor(UiKit.RED);
        del.setTypeface(Typeface.DEFAULT_BOLD);
        del.setBackground(ColorUtil.roundRect(Color.parseColor("#2A1215"), ColorUtil.dp(ctx, 12), ColorUtil.dp(ctx, 1), UiKit.RED));
        del.setMinHeight(ColorUtil.dp(ctx, 46));
        del.setOnClickListener(v -> { listener.onDeleteWidget(w); dialog.dismiss(); });
        ops.addView(del, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(ops);

        scroll.addView(body);
        int maxSheetH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.68f);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxSheetH));
        dialog.setContentView(root);
        dialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.show();
    }

    private interface ValCb { void apply(String v); }

    private static void addField(Context ctx, LinearLayout parent, String label, String current, ValCb cb) {
        parent.addView(UiKit.label(ctx, label, 11.5f, UiKit.TEXT_SECONDARY, true));
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText et = UiKit.makeInput(ctx, label, current, 0);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        elp.rightMargin = ColorUtil.dp(ctx, 6);
        elp.bottomMargin = ColorUtil.dp(ctx, 8);
        row.addView(et, elp);

        TextView apply = UiKit.badge(ctx, "APPLY", UiKit.NEON);
        apply.setOnClickListener(v -> cb.apply(et.getText().toString()));
        row.addView(apply);
        parent.addView(row);
    }
}
