package com.zxdesigner.backend;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.activity.ActivityManagerActivity;
import com.zxdesigner.builder.BuildApkActivity;
import com.zxdesigner.logic.LogicBlockActivity;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.ui.PermissionManagerActivity;
import com.zxdesigner.ui.SnippetManagerActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

/**
 * Interactive Step-by-Step Backend, Auth, Database & Ads Setup Guide (v3.0.1-alpha).
 * Explains exactly where to tap and provides 1-tap navigation straight to every screen
 * plus copyable database snippets tailored to the active project backend.
 */
public class SetupGuideActivity extends BaseZxActivity {
    private ZxProject project;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        if (project.backend == null) project.backend = new ZxBackendSpec();

        boolean isSb = ZxBackendSpec.TYPE_SUPABASE.equals(project.backend.type);

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Setup Guide",
                project.appName + " • " + project.backend.displayLabel(), null, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 28));

        // Hero Banner
        LinearLayout hero = UiKit.makeCard(this, true);
        hero.addView(UiKit.badge(this, "🧭 INTERACTIVE GUIDE", UiKit.NEON));
        TextView hTitle = UiKit.label(this, "Backend & Database Setup", 19f, Color.WHITE, true);
        hTitle.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 4));
        hero.addView(hTitle);
        hero.addView(UiKit.label(this,
                "Har step me button dabao — app aapko seedha sahi screen pe le jaayega aur code/permissions auto set ho jaayenge!",
                12.5f, UiKit.TEXT_SECONDARY, false));
        body.addView(hero);

        // Step 1
        addStepCard(body, "1", "⚡", Color.parseColor("#FF9100"),
                "Enable Backend, Ads & Material 3",
                "Backend Manager me sirf Firebase / Supabase / Ads ON karo. App automatically SharedPreferences (prefs), permissions, Gradle deps & helper classes add kar dega.",
                !ZxBackendSpec.TYPE_NONE.equals(project.backend.type),
                "Open Backend Manager ›", null,
                () -> open(BackendManagerActivity.class));

        // Step 2
        addStepCard(body, "2", "🔐", UiKit.NEON,
                "Auto-Wire Login & Home Screen",
                "Login/Register screen ka button auto-detect hota hai: email & password EditText read karke login/signup karta hai, session SharedPrefs (prefs) me save karta hai, aur HomeActivity open karta hai!",
                project.backend.autoDetectAuthScreens,
                "Open Activity Manager ›", null,
                () -> open(ActivityManagerActivity.class));

        // Step 3 — Database code in ANY new screen
        String dbSnippet = isSb
                ? "ZxSupabaseHelper.select(this, \"products\", \"select=*\", (ok, res) -> {\n    ZxUiHelper.showDialog(this, \"Rows\", res, \"OK\", null);\n});"
                : "ZxFirebaseHelper.dbPush(this, \"orders\", \"{\\\"item\\\":\\\"Shoes\\\"}\", (ok, res) -> {\n    ZxUiHelper.toast(this, ok ? \"Saved!\" : res);\n});";
        addStepCard(body, "3", "🗄", UiKit.CYAN,
                "Use Database in Any New Screen",
                "Nayi screen banake uske Logic Blocks me 'ADD_SOURCE_DIRECTLY' ya Snippets Manager se ye snippet 1-tap me add karo:",
                true,
                "Open Snippets Manager ›", dbSnippet,
                () -> open(SnippetManagerActivity.class));

        // Step 4 — SharedPreferences & Components
        addStepCard(body, "4", "💾", UiKit.PURPLE,
                "Check SharedPreferences & Components",
                "Login session, user email, ya settings save karne ke liye 'prefs' component auto add ho chuka hai. Logic Studio ke COMPONENTS tab me sab dikhega.",
                true,
                "Open Logic Studio ›", null,
                () -> open(LogicBlockActivity.class));

        // Step 5 — Permissions
        addStepCard(body, "5", "🛡", UiKit.AMBER,
                "Verify Permissions (96 Available)",
                "INTERNET, ACCESS_NETWORK_STATE, AD_ID, POST_NOTIFICATIONS auto add hote hain. Extra permissions (Camera, Storage, Location) yahan se ON karo.",
                project.permissions != null && project.permissions.contains("android.permission.INTERNET"),
                "Open Permissions Manager ›", null,
                () -> open(PermissionManagerActivity.class));

        // Step 6 — Build APK
        addStepCard(body, "6", "🚀", UiKit.NEON,
                "Build & Verify APK (Auto-Fixer ON)",
                "Build dabate hi Auto-Fixer sab check karega, compile karega, aur agar koi error ho to Error Log screen + RED line Code Editor khulega.",
                false,
                "Build APK Now ›", null,
                () -> open(BuildApkActivity.class));

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void addStepCard(LinearLayout parent, String num, String glyph, int accent,
                             String title, String desc, boolean done,
                             String btnLabel, String codeSnippet, Runnable click) {
        LinearLayout card = UiKit.makeCard(this, done);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(UiKit.iconBadge(this, glyph, accent, 42));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ColorUtil.dp(this, 10), 0, ColorUtil.dp(this, 8), 0);
        col.addView(UiKit.label(this, "STEP " + num + " • " + title, 14.5f, Color.WHITE, true));
        head.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(UiKit.badge(this, done ? "READY ✓" : "NEXT", done ? UiKit.NEON : UiKit.TEXT_MUTED));
        card.addView(head);

        TextView dTv = UiKit.label(this, desc, 12f, UiKit.TEXT_SECONDARY, false);
        dTv.setPadding(0, ColorUtil.dp(this, 8), 0, ColorUtil.dp(this, 8));
        card.addView(dTv);

        if (codeSnippet != null && !codeSnippet.isEmpty()) {
            TextView codeBox = new TextView(this);
            codeBox.setTypeface(Typeface.MONOSPACE);
            codeBox.setTextSize(Responsive.safeSp(this, 10.5f));
            codeBox.setTextColor(UiKit.NEON);
            codeBox.setTextIsSelectable(true);
            codeBox.setText(codeSnippet);
            codeBox.setBackground(ColorUtil.roundRect(Color.parseColor("#040608"),
                    ColorUtil.dp(this, 10), ColorUtil.dp(this, 1), UiKit.STROKE));
            int cp = ColorUtil.dp(this, 10);
            codeBox.setPadding(cp, cp, cp, cp);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = ColorUtil.dp(this, 10);
            card.addView(codeBox, clp);

            card.addView(UiKit.makeResponsivePair(this,
                    UiKit.secondaryButton(this, "Copy Code", v ->
                            UiKit.copyToClipboard(this, "DB Snippet", codeSnippet)),
                    UiKit.primaryButton(this, btnLabel, v -> click.run()), 0.9f, 1.3f));
        } else {
            card.addView(UiKit.primaryButton(this, btnLabel, v -> click.run()));
        }
        parent.addView(card);
    }

    private void open(Class<?> cls) {
        Intent i = new Intent(this, cls);
        i.putExtra("project_id", project.id);
        startActivity(i);
    }
}
