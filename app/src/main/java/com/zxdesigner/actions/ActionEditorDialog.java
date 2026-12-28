package com.zxdesigner.actions;

import android.app.AlertDialog;
import android.content.Context;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen 11 — Action / Navigation Manager dialog.
 * Supports Open Activity, Open URL, Open External App, Open Login, Open Profile,
 * Share, Call, Send Email, Go Back, Supported Internal Action, and data binding.
 */
public final class ActionEditorDialog {
    private ActionEditorDialog() {}

    public interface OnSaved { void onSaved(); }

    public static void show(Context ctx, ZxProject project, ZxWidgetSpec widget, OnSaved callback) {
        if (widget.action == null) widget.action = new ZxActionSpec();

        String[] actionTypes = new String[]{
                ZxActionSpec.NONE,
                ZxActionSpec.OPEN_ACTIVITY,
                ZxActionSpec.OPEN_URL,
                ZxActionSpec.OPEN_EXTERNAL_APP,
                ZxActionSpec.OPEN_LOGIN,
                ZxActionSpec.OPEN_PROFILE,
                ZxActionSpec.SHARE,
                ZxActionSpec.CALL,
                ZxActionSpec.SEND_EMAIL,
                ZxActionSpec.GO_BACK,
                ZxActionSpec.INTERNAL_ACTION,
                ZxActionSpec.TOGGLE_DRAWER
        };

        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(ctx, 18);
        ll.setPadding(p, p, p, p);

        ll.addView(UiKit.label(ctx, "Action Type", 12f, UiKit.TEXT_SECONDARY, true));
        Spinner typeSp = new Spinner(ctx);
        typeSp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, actionTypes));
        int currentIdx = 0;
        for (int i = 0; i < actionTypes.length; i++) {
            if (actionTypes[i].equals(widget.action.type)) { currentIdx = i; break; }
        }
        typeSp.setSelection(currentIdx);
        ll.addView(typeSp);

        ll.addView(UiKit.sectionLabel(ctx, "Destination Activity (if Open Activity)"));
        List<String> actNames = new ArrayList<>();
        List<String> actIds = new ArrayList<>();
        actNames.add("— None —");
        actIds.add("");
        int actIdx = 0;
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled) continue;
            actNames.add(a.displayTitle + " (" + a.name + ")");
            actIds.add(a.id);
            if (a.id.equals(widget.action.target)) actIdx = actIds.size() - 1;
        }
        Spinner actSp = new Spinner(ctx);
        actSp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, actNames));
        actSp.setSelection(actIdx);
        ll.addView(actSp);

        ll.addView(UiKit.sectionLabel(ctx, "URL / Phone / Email / Package Target"));
        EditText targetEt = UiKit.makeInput(ctx, "e.g. https://example.com or +1234567890",
                ZxActionSpec.OPEN_ACTIVITY.equals(widget.action.type) ? "" : widget.action.target, 0);
        ll.addView(targetEt);

        ll.addView(UiKit.sectionLabel(ctx, "Data Binding (optional)"));
        EditText bindEt = UiKit.makeInput(ctx, "e.g. user.email or item.id", widget.action.dataBinding, 0);
        ll.addView(bindEt);

        new AlertDialog.Builder(ctx)
                .setTitle("Click Action — " + widget.label)
                .setView(ll)
                .setPositiveButton("Apply Action", (d, w) -> {
                    String selType = typeSp.getSelectedItem().toString();
                    widget.action.type = selType;
                    if (ZxActionSpec.OPEN_ACTIVITY.equals(selType)) {
                        widget.action.target = actIds.get(actSp.getSelectedItemPosition());
                    } else {
                        widget.action.target = targetEt.getText().toString().trim();
                    }
                    widget.action.dataBinding = bindEt.getText().toString().trim();
                    if (callback != null) callback.onSaved();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
