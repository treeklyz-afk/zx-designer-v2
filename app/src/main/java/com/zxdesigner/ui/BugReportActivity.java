package com.zxdesigner.ui;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.BuildConfig;
import com.zxdesigner.ZxApplication;
import com.zxdesigner.firebase.ZxFirebaseManager;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated mobile-friendly Bug Report screen connected to Firebase RTDB
 * (with automatic local queue backup if offline).
 */
public class BugReportActivity extends BaseZxActivity {
    private LinearLayout historyArea;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Report a Bug", "Help improve ZX Designer v" + BuildConfig.VERSION_NAME, null, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 16), ph, ColorUtil.dp(this, 24));

        LinearLayout form = UiKit.makeCard(this, true);
        form.addView(UiKit.label(this, "Issue Details", 16f, Color.WHITE, true));
        form.addView(UiKit.label(this, "Firebase project: " + ZxApplication.get().firebase().getProjectId(), 12f, UiKit.CYAN, false));

        form.addView(UiKit.sectionLabel(this, "Category"));
        Spinner catSp = new Spinner(this);
        catSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"UI / Layout", "Canvas Designer", "APK Build / Toolchain", "Firebase / Backend", "Crash / Freeze", "Feature Request"}));
        catSp.setMinimumHeight(ColorUtil.dp(this, 48));
        form.addView(catSp);

        form.addView(UiKit.sectionLabel(this, "Describe the bug *"));
        EditText descEt = UiKit.makeInput(this, "What happened? Steps to reproduce...", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        descEt.setMinLines(4);
        descEt.setGravity(Gravity.TOP | Gravity.START);
        form.addView(descEt);

        CheckBox attachDiag = new CheckBox(this);
        attachDiag.setText("Attach device & toolchain info");
        attachDiag.setTextColor(UiKit.TEXT_PRIMARY);
        attachDiag.setChecked(true);
        attachDiag.setMinHeight(ColorUtil.dp(this, 48));
        form.addView(attachDiag);

        TextView submitBtn = UiKit.primaryButton(this, "Submit Bug Report", null);
        submitBtn.setOnClickListener(v -> {
            String desc = descEt.getText().toString().trim();
            if (desc.length() < 8) {
                Toast.makeText(this, "Please describe the issue (min 8 chars).", Toast.LENGTH_SHORT).show();
                return;
            }
            submitBtn.setEnabled(false);
            submitBtn.setText("Sending...");
            String diag = attachDiag.isChecked()
                    ? ("App=" + BuildConfig.VERSION_NAME + ", Device=" + Build.MANUFACTURER + " " + Build.MODEL
                    + ", SDK=" + Build.VERSION.SDK_INT
                    + ", Screen=" + Responsive.screenWidthDp(this) + "x" + Responsive.screenHeightDp(this) + "dp"
                    + ", FontScale=" + Responsive.fontScale(this)
                    + ", ABIs=" + ZxApplication.get().toolchain().getDeviceAbis())
                    : "";
            ZxApplication.get().firebase().submitBugReport(
                    catSp.getSelectedItem().toString(),
                    desc,
                    ZxApplication.get().auth().getEmail(),
                    diag,
                    (sent, msg) -> runOnUiThread(() -> {
                        submitBtn.setEnabled(true);
                        submitBtn.setText("Submit Bug Report");
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                        descEt.setText("");
                        renderHistory();
                    }));
        });
        form.addView(submitBtn);
        body.addView(form);

        body.addView(UiKit.sectionLabel(this, "Submitted Reports"));
        historyArea = new LinearLayout(this);
        historyArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(historyArea);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderHistory();
    }

    private void renderHistory() {
        historyArea.removeAllViews();
        List<ZxFirebaseManager.BugReportRecord> list = ZxApplication.get().firebase().loadLocalReports();
        if (list.isEmpty()) {
            historyArea.addView(UiKit.label(this, "No bug reports submitted yet.", 13f, UiKit.TEXT_MUTED, false));
            return;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault());
        for (ZxFirebaseManager.BugReportRecord r : list) {
            LinearLayout c = UiKit.makeCard(this, false);
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(UiKit.label(this, r.category, 14f, Color.WHITE, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            boolean sent = "SENT".equals(r.status);
            top.addView(UiKit.badge(this, sent ? "SENT" : "QUEUED", sent ? UiKit.NEON : UiKit.AMBER));
            c.addView(top);
            TextView d = UiKit.label(this, r.description, 13f, UiKit.TEXT_SECONDARY, false);
            d.setPadding(0, ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 4));
            c.addView(d);
            c.addView(UiKit.label(this, sdf.format(new Date(r.timestamp)) + " • v" + r.appVersion, 11.5f, UiKit.TEXT_MUTED, false));
            historyArea.addView(c);
        }
    }
}
