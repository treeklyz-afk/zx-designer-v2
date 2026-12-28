package com.zxdesigner.backend;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.activity.ActivityManagerActivity;
import com.zxdesigner.codegen.CodeViewerActivity;
import com.zxdesigner.codegen.ProjectCodeGenerator;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.ui.BaseZxActivity;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * Screen 7 — Upgraded Backend Manager (v2.8).
 *
 * Features:
 * - Icon-enhanced Material 3 selectable cards (No Backend, Firebase, Supabase, REST API, Other)
 * - Auto-wires permissions, project components, helper Java code & Gradle deps on toggle
 * - Live Auto-Setup Summary card showing exact files/permissions/components added
 * - 1-tap "Auto-Setup & View Code" launching CodeViewerActivity directly on the generated helper
 * - Strict client-only key security (blocks Firebase private keys & Supabase service_role keys)
 */
public class BackendManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private boolean wizardMode = false;
    private LinearLayout configArea;
    private LinearLayout autoSummaryArea;
    private TextView statusBanner;

    private final ActivityResultLauncher<String[]> jsonPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) handleFirebaseJsonUri(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String pid = getIntent().getStringExtra("project_id");
        wizardMode = getIntent().getBooleanExtra("wizard_mode", false);
        project = ZxApplication.get().projects().loadProject(pid);
        if (project == null) { finish(); return; }
        if (project.backend == null) project.backend = new ZxBackendSpec();

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Backend Manager",
                wizardMode ? "Step 3 of 4 • Auto Cloud Setup" : project.appName + " • Auto-Code & Components",
                wizardMode ? "Next →" : "Save", v -> {
                    saveAndSync();
                    if (wizardMode) {
                        Intent i = new Intent(this, ActivityManagerActivity.class);
                        i.putExtra("project_id", project.id);
                        i.putExtra("wizard_mode", true);
                        startActivity(i);
                    } else {
                        Toast.makeText(this, "Backend synced & saved!", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 14), ph, ColorUtil.dp(this, 28));

        // Security pill banner
        LinearLayout secCard = new LinearLayout(this);
        secCard.setOrientation(LinearLayout.HORIZONTAL);
        secCard.setGravity(Gravity.CENTER_VERTICAL);
        int sp = ColorUtil.dp(this, 12);
        secCard.setPadding(sp, sp, sp, sp);
        secCard.setBackground(ColorUtil.roundRect(Color.parseColor("#1D1708"), ColorUtil.dp(this, 14),
                ColorUtil.dp(this, 1), Color.parseColor("#5C4310")));
        secCard.addView(UiKit.iconBadge(this, "🛡", UiKit.AMBER, 38));
        LinearLayout secCol = new LinearLayout(this);
        secCol.setOrientation(LinearLayout.VERTICAL);
        secCol.setPadding(ColorUtil.dp(this, 10), 0, 0, 0);
        secCol.addView(UiKit.label(this, "Auto-Backend Security Active", 12.5f, UiKit.AMBER, true));
        secCol.addView(UiKit.label(this, "Private keys & Supabase service_role keys are blocked automatically.", 11.5f, UiKit.TEXT_SECONDARY, false));
        secCard.addView(secCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sclp.bottomMargin = ColorUtil.dp(this, 10);
        body.addView(secCard, sclp);

        body.addView(UiKit.sectionLabel(this, "Choose Backend (Auto-Imports Code & Components)"));
        addOptionCard(body, ZxBackendSpec.TYPE_NONE, "○", UiKit.TEXT_SECONDARY,
                "No Backend", "Offline local app with ZxUiHelper dialogs, prefs & local auth");
        addOptionCard(body, ZxBackendSpec.TYPE_FIREBASE, "🔥", Color.parseColor("#FF9100"),
                "Firebase", "Auth, RTDB & Firestore helpers; Storage/FCM are setup scaffolding");
        addOptionCard(body, ZxBackendSpec.TYPE_SUPABASE, "⚡", UiKit.NEON,
                "Supabase", "Auto-adds GoTrue Auth, PostgREST DB & Storage (anon key)");
        addOptionCard(body, ZxBackendSpec.TYPE_REST, "🌐", UiKit.CYAN,
                "REST API", "Auto-adds ZxApiHelper GET / POST / PUT / DELETE client");
        addOptionCard(body, ZxBackendSpec.TYPE_OTHER, "🧩", UiKit.PURPLE,
                "Other Services", "Appwrite, PocketBase or any custom HTTPS endpoint");

        statusBanner = new TextView(this);
        statusBanner.setVisibility(View.GONE);
        statusBanner.setTextSize(Responsive.safeSp(this, 12.5f));
        statusBanner.setPadding(sp, sp, sp, sp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = ColorUtil.dp(this, 12);
        body.addView(statusBanner, slp);

        configArea = new LinearLayout(this);
        configArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(configArea);

        autoSummaryArea = new LinearLayout(this);
        autoSummaryArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(autoSummaryArea);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        renderConfig();
        renderAutoSummary();
    }

    private void addOptionCard(LinearLayout parent, String type, String glyph, int accent, String title, String sub) {
        boolean selected = type.equals(project.backend.type);
        LinearLayout c = UiKit.makeCard(this, selected);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        if (selected) {
            c.setBackground(ColorUtil.gradientRect(
                    Color.argb(60, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.parseColor("#0B0F15"),
                    ColorUtil.dp(this, 18), ColorUtil.dp(this, 2), accent));
        }
        c.setOnClickListener(v -> {
            project.backend.type = type;
            // Turn on practical defaults automatically so 1 tap works out of the box!
            if (ZxBackendSpec.TYPE_FIREBASE.equals(type)
                    && !project.backend.firebaseAuth && !project.backend.firebaseRealtimeDb
                    && !project.backend.firebaseFirestore && !project.backend.firebaseStorage
                    && !project.backend.firebasePush) {
                project.backend.firebaseAuth = true;
                project.backend.firebaseRealtimeDb = true;
            } else if (ZxBackendSpec.TYPE_SUPABASE.equals(type)
                    && !project.backend.supabaseAuth && !project.backend.supabaseDatabase
                    && !project.backend.supabaseStorage) {
                project.backend.supabaseAuth = true;
                project.backend.supabaseDatabase = true;
            }
            saveAndSync();
            recreate();
        });

        c.addView(UiKit.iconBadge(this, glyph, accent, 48));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ColorUtil.dp(this, 12), 0, ColorUtil.dp(this, 8), 0);
        col.addView(UiKit.label(this, title, 15.5f, Color.WHITE, true));
        col.addView(UiKit.label(this, sub, 11.8f, UiKit.TEXT_SECONDARY, false));
        c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(UiKit.badge(this, selected ? "ON ✓" : "USE", selected ? accent : UiKit.TEXT_MUTED));
        parent.addView(c);
    }

    private void renderConfig() {
        configArea.removeAllViews();
        statusBanner.setVisibility(View.GONE);
        ZxBackendSpec b = project.backend;

        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            LinearLayout hdr = makeHeaderRow("🔥", Color.parseColor("#FF9100"),
                    "Firebase Configuration", "Target package: " + project.packageName);
            card.addView(hdr);

            if (b.firebaseValidated) {
                showStatus("✓ Validated project '" + b.firebaseProjectId + "' for " + b.firebasePackageName, true);
            }
            TextView importBtn = UiKit.primaryButton(this, "📄  Import google-services.json", v ->
                    jsonPicker.launch(new String[]{"application/json", "*/*"}));
            LinearLayout.LayoutParams ilp = (LinearLayout.LayoutParams) importBtn.getLayoutParams();
            ilp.topMargin = ColorUtil.dp(this, 10);
            card.addView(importBtn);

            card.addView(UiKit.sectionLabel(this, "Enable Firebase Services (Auto-Wired)"));
            addServiceCheck(card, "🔐", "Authentication", "Email/Password login, sign up & reset", b.firebaseAuth,
                    checked -> { b.firebaseAuth = checked; saveAndSync(); renderAutoSummary(); });
            addServiceCheck(card, "⚡", "Realtime Database", "push / set / read / delete JSON paths", b.firebaseRealtimeDb,
                    checked -> { b.firebaseRealtimeDb = checked; saveAndSync(); renderAutoSummary(); });
            addServiceCheck(card, "🗂", "Cloud Firestore", "Document collections via HTTPS REST", b.firebaseFirestore,
                    checked -> { b.firebaseFirestore = checked; saveAndSync(); renderAutoSummary(); });
            addServiceCheck(card, "☁", "Cloud Storage", "Dependency/config scaffolding; upload flow is not generated yet", b.firebaseStorage,
                    checked -> { b.firebaseStorage = checked; saveAndSync(); renderAutoSummary(); });
            addServiceCheck(card, "🔔", "Push Notifications (FCM)", "Permission scaffolding; receiver/token flow is not generated yet", b.firebasePush,
                    checked -> { b.firebasePush = checked; saveAndSync(); renderAutoSummary(); });
            configArea.addView(card);
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(makeHeaderRow("⚡", UiKit.NEON,
                    "Supabase Configuration", "Use only your public anon / publishable key"));

            EditText urlEt = UiKit.makeInput(this, "https://your-project.supabase.co", b.supabaseUrl, InputType.TYPE_TEXT_VARIATION_URI);
            EditText keyEt = UiKit.makeInput(this, "Anon / Publishable Key", b.supabaseAnonKey, 0);
            card.addView(UiKit.sectionLabel(this, "Project URL"));
            card.addView(urlEt);
            card.addView(UiKit.sectionLabel(this, "Anon / Publishable Key"));
            card.addView(keyEt);

            TextView saveBtn = UiKit.secondaryButton(this, "Save Keys", v -> {
                String u = urlEt.getText().toString().trim();
                String k = keyEt.getText().toString().trim();
                BackendValidator.ValidationResult vr = BackendValidator.validateSupabaseKeys(u, k);
                if (!vr.ok) { showStatus(vr.message, false); return; }
                b.supabaseUrl = u;
                b.supabaseAnonKey = k;
                saveAndSync();
                renderAutoSummary();
                showStatus("✓ Saved safely (public anon key only).", true);
            });
            TextView testBtn = UiKit.primaryButton(this, "Test Connection", v -> {
                String u = urlEt.getText().toString().trim();
                String k = keyEt.getText().toString().trim();
                showStatus("Testing connection to Supabase...", true);
                new Thread(() -> {
                    BackendValidator.ValidationResult vr = BackendValidator.testSupabaseConnectionBlocking(u, k);
                    runOnUiThread(() -> {
                        b.supabaseConnected = vr.ok;
                        if (vr.ok) { b.supabaseUrl = u; b.supabaseAnonKey = k; saveAndSync(); renderAutoSummary(); }
                        showStatus(vr.message, vr.ok);
                    });
                }).start();
            });
            card.addView(UiKit.makeResponsivePair(this, saveBtn, testBtn, 1f, 1.25f));

            card.addView(UiKit.sectionLabel(this, "Enable Supabase Services (Auto-Wired)"));
            addServiceCheck(card, "🔐", "Authentication", "GoTrue sign in, sign up & recovery", b.supabaseAuth,
                    checked -> { b.supabaseAuth = checked; saveAndSync(); renderAutoSummary(); });
            addServiceCheck(card, "🗄", "Postgres Database", "PostgREST select / insert / delete", b.supabaseDatabase,
                    checked -> { b.supabaseDatabase = checked; saveAndSync(); renderAutoSummary(); });
            addServiceCheck(card, "☁", "Storage", "Public bucket URL helper only; upload flow is not generated yet", b.supabaseStorage,
                    checked -> { b.supabaseStorage = checked; saveAndSync(); renderAutoSummary(); });
            configArea.addView(card);
        } else if (ZxBackendSpec.TYPE_REST.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(makeHeaderRow("🌐", UiKit.CYAN,
                    "REST API Configuration", "Auto-generates ZxApiHelper GET/POST/PUT/DELETE"));
            EditText urlEt = UiKit.makeInput(this, "https://api.example.com/v1", b.restBaseUrl, InputType.TYPE_TEXT_VARIATION_URI);
            EditText hdrEt = UiKit.makeInput(this, "Auth Header Name (e.g. Authorization)", b.restAuthHeaderName, 0);
            card.addView(UiKit.sectionLabel(this, "Base URL"));
            card.addView(urlEt);
            card.addView(UiKit.sectionLabel(this, "Auth Header Name"));
            card.addView(hdrEt);
            card.addView(UiKit.primaryButton(this, "Save REST API Config", v -> {
                b.restBaseUrl = urlEt.getText().toString().trim();
                b.restAuthHeaderName = hdrEt.getText().toString().trim();
                b.restVerified = b.restBaseUrl.startsWith("https://");
                saveAndSync();
                renderAutoSummary();
                showStatus(b.restVerified ? "✓ HTTPS REST API endpoint saved & helper wired."
                        : "Warning: Prefer https:// for production apps.", b.restVerified);
            }));
            configArea.addView(card);
        } else if (ZxBackendSpec.TYPE_OTHER.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(makeHeaderRow("🧩", UiKit.PURPLE,
                    "Other Supported Service", "Appwrite, PocketBase or custom endpoint"));
            EditText nameEt = UiKit.makeInput(this, "Service name (e.g. Appwrite / PocketBase)", b.otherServiceName, 0);
            EditText urlEt = UiKit.makeInput(this, "Endpoint URL", b.otherEndpointUrl, InputType.TYPE_TEXT_VARIATION_URI);
            card.addView(UiKit.sectionLabel(this, "Service Name"));
            card.addView(nameEt);
            card.addView(UiKit.sectionLabel(this, "Endpoint URL"));
            card.addView(urlEt);
            card.addView(UiKit.primaryButton(this, "Save Service", v -> {
                b.otherServiceName = nameEt.getText().toString().trim();
                b.otherEndpointUrl = urlEt.getText().toString().trim();
                saveAndSync();
                renderAutoSummary();
                showStatus("✓ Saved custom service & helper class.", true);
            }));
            configArea.addView(card);
        }
    }

    private void renderAutoSummary() {
        autoSummaryArea.removeAllViews();
        ZxBackendSpec b = project.backend;

        // Ads System Card (Google AdMob, Unity Ads, AppLovin, Custom)
        LinearLayout adsCard = UiKit.makeCard(this, b.adsEnabled);
        adsCard.addView(makeHeaderRow("💰", UiKit.AMBER,
                "Google AdMob SDK", "Real Mobile Ads SDK in Gradle exports; local offline build routes to GitHub/Android Studio"));
        addServiceCheck(adsCard, "📢", "Enable AdMob", "Adaptive banner + interstitial/rewarded helper methods", b.adsEnabled,
                checked -> { b.adsEnabled = checked; saveAndSync(); renderAutoSummary(); });
        if (b.adsEnabled) {
            LinearLayout provRow = new LinearLayout(this);
            provRow.setOrientation(LinearLayout.HORIZONTAL);
            provRow.setPadding(0, ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 8));
                // Only expose providers with a real generated SDK implementation.
                String[] provs = new String[]{ZxBackendSpec.ADS_ADMOB};
            for (String pv : provs) {
                boolean active = pv.equals(b.adsProvider);
                TextView chip = UiKit.badge(this, pv, active ? UiKit.AMBER : UiKit.TEXT_SECONDARY);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = ColorUtil.dp(this, 6);
                chip.setOnClickListener(v -> { b.adsProvider = pv; saveAndSync(); renderAutoSummary(); });
                provRow.addView(chip, lp);
            }
            adsCard.addView(provRow);
            if (ZxBackendSpec.ADS_ADMOB.equals(b.adsProvider)) {
                adsCard.addView(UiKit.sectionLabel(this, "AdMob App ID"));
                EditText appIdEt = UiKit.makeInput(this, "ca-app-pub-################~##########", b.admobAppId, 0);
                adsCard.addView(appIdEt);
                adsCard.addView(UiKit.sectionLabel(this, "Banner Ad Unit ID"));
                EditText bannerEt = UiKit.makeInput(this, "ca-app-pub-################/##########", b.admobBannerId, 0);
                adsCard.addView(bannerEt);
                adsCard.addView(UiKit.sectionLabel(this, "Interstitial Ad Unit ID"));
                EditText interstitialEt = UiKit.makeInput(this, "ca-app-pub-################/##########", b.admobInterstitialId, 0);
                adsCard.addView(interstitialEt);
                adsCard.addView(UiKit.sectionLabel(this, "Rewarded Ad Unit ID"));
                EditText rewardedEt = UiKit.makeInput(this, "ca-app-pub-################/##########", b.admobRewardedId, 0);
                adsCard.addView(rewardedEt);
                adsCard.addView(UiKit.secondaryButton(this, "Save AdMob IDs", v -> {
                    String appId = appIdEt.getText().toString().trim();
                    String bannerId = bannerEt.getText().toString().trim();
                    String interstitialId = interstitialEt.getText().toString().trim();
                    String rewardedId = rewardedEt.getText().toString().trim();
                    BackendValidator.ValidationResult vr = BackendValidator.validateAdMobIds(appId, bannerId, interstitialId, rewardedId);
                    if (!vr.ok) { showStatus(vr.message, false); return; }
                    b.admobAppId = appId;
                    b.admobBannerId = bannerId;
                    b.admobInterstitialId = interstitialId;
                    b.admobRewardedId = rewardedId;
                    saveAndSync();
                    showStatus("✓ Saved all AdMob IDs. Test mode will use Google's test units until disabled.", true);
                }));
            } else if (ZxBackendSpec.ADS_UNITY.equals(b.adsProvider)) {
                EditText uIdEt = UiKit.makeInput(this, "Unity Game ID", b.unityGameId, 0);
                adsCard.addView(uIdEt);
                adsCard.addView(UiKit.secondaryButton(this, "Save Unity Game ID", v -> {
                    b.unityGameId = uIdEt.getText().toString().trim();
                    saveAndSync();
                    showStatus("✓ Saved Unity Ads Game ID.", true);
                }));
            }
            addServiceCheck(adsCard, "🧪", "Test Ads Mode", "Uses Google's official test App ID and test units; turn off only with your live IDs", b.adsTestMode,
                    checked -> { b.adsTestMode = checked; saveAndSync(); });
        }
        autoSummaryArea.addView(adsCard);

        // Smart Components Card (Material 3 + Auto-Auth)
        LinearLayout smartCard = UiKit.makeCard(this, false);
        smartCard.addView(makeHeaderRow("✨", UiKit.PURPLE,
                "Smart Auto-Components", "Automatically imports dependencies & connects screens"));
        addServiceCheck(smartCard, "🎨", "Material 3 Components", "Auto-adds material:1.12.0 dep & component", b.material3Enabled,
                checked -> { b.material3Enabled = checked; saveAndSync(); renderAutoSummary(); });
        addServiceCheck(smartCard, "🔐", "Auto-Detect Login → Home", "Auto-wires Auth button, SharedPrefs session & Home nav", b.autoDetectAuthScreens,
                checked -> { b.autoDetectAuthScreens = checked; saveAndSync(); });
        autoSummaryArea.addView(smartCard);

        // Auto-Setup Summary Card
        BackendCodeGenerator.BackendSummary summary = BackendCodeGenerator.describe(project);
        LinearLayout card = UiKit.makeCard(this, true);
        card.addView(makeHeaderRow("⚙", UiKit.NEON,
                "Auto-Setup Summary ✓", summary.summaryLine));

        addSummaryLine(card, "Java Helpers", joinList(summary.helperFiles));
        addSummaryLine(card, "Permissions", joinList(summary.autoPermissions));
        if (!summary.autoComponents.isEmpty()) {
            addSummaryLine(card, "Components", joinList(summary.autoComponents));
        }
        if (!summary.autoGradleDeps.isEmpty()) {
            addSummaryLine(card, "Gradle Deps", summary.autoGradleDeps.size() + " package(s) auto-added");
        }

        TextView guideBtn = UiKit.secondaryButton(this, "🧭 Open Step-by-Step Setup Guide", v -> {
            Intent i = new Intent(this, SetupGuideActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });
        ((LinearLayout.LayoutParams) guideBtn.getLayoutParams()).topMargin = ColorUtil.dp(this, 10);
        card.addView(guideBtn);

        TextView genBtn = UiKit.primaryButton(this, "⚡ Auto-Generate Code & Open Editor", v -> autoGenerateAndOpenCode());
        card.addView(genBtn);
        autoSummaryArea.addView(card);
    }

    private void autoGenerateAndOpenCode() {
        saveAndSync();
        showStatus("Generating helper classes, components & manifest...", true);
        new Thread(() -> {
            try {
                File outDir = new File(getFilesDir(), "builds/" + project.id + "/project_src");
                ProjectCodeGenerator.generateProject(getApplicationContext(), project, outDir);
                String focus = "ZxUiHelper";
                if (ZxBackendSpec.TYPE_FIREBASE.equals(project.backend.type)) focus = "ZxFirebaseHelper";
                else if (ZxBackendSpec.TYPE_SUPABASE.equals(project.backend.type)) focus = "ZxSupabaseHelper";
                else if (ZxBackendSpec.TYPE_REST.equals(project.backend.type)) focus = "ZxApiHelper";
                else if (ZxBackendSpec.TYPE_OTHER.equals(project.backend.type)) focus = "ZxServiceHelper";
                final String focusCls = focus;
                runOnUiThread(() -> {
                    Toast.makeText(this, "✓ Auto-generated " + focusCls + ".java & components!", Toast.LENGTH_SHORT).show();
                    Intent i = new Intent(this, CodeViewerActivity.class);
                    i.putExtra("project_id", project.id);
                    i.putExtra("focus_class", focusCls);
                    startActivity(i);
                });
            } catch (Exception e) {
                runOnUiThread(() -> showStatus("Auto-generate failed: " + e.getMessage(), false));
            }
        }).start();
    }

    private LinearLayout makeHeaderRow(String glyph, int color, String title, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(UiKit.iconBadge(this, glyph, color, 42));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ColorUtil.dp(this, 10), 0, 0, 0);
        col.addView(UiKit.label(this, title, 15.5f, Color.WHITE, true));
        col.addView(UiKit.label(this, subtitle, 11.8f, UiKit.TEXT_SECONDARY, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void addSummaryLine(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, ColorUtil.dp(this, 6), 0, 0);
        TextView k = UiKit.label(this, label + ": ", 12f, UiKit.TEXT_MUTED, true);
        TextView v = UiKit.label(this, value, 12f, UiKit.NEON, false);
        row.addView(k);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(row);
    }

    private void addServiceCheck(LinearLayout parent, String glyph, String label, String sub, boolean initial, BoolConsumer cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = ColorUtil.dp(this, 8);
        row.setPadding(p, p, p, p);
        row.setBackground(ColorUtil.roundRect(Color.parseColor("#0B0F15"), ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = ColorUtil.dp(this, 8);
        row.setLayoutParams(rlp);

        TextView icon = UiKit.label(this, glyph, 17f, Color.WHITE, true);
        icon.setPadding(ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 10), 0);
        row.addView(icon);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(UiKit.label(this, label, 13.5f, Color.WHITE, true));
        col.addView(UiKit.label(this, sub, 11f, UiKit.TEXT_MUTED, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        CheckBox ch = new CheckBox(this);
        ch.setChecked(initial);
        ch.setOnCheckedChangeListener((btn, checked) -> cb.accept(checked));
        row.addView(ch);
        row.setOnClickListener(v -> ch.setChecked(!ch.isChecked()));
        parent.addView(row);
    }

    private void handleFirebaseJsonUri(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri);
             BufferedReader br = new BufferedReader(new InputStreamReader(in))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            BackendValidator.ValidationResult vr = BackendValidator.validateFirebaseJson(sb.toString(), project.packageName);
            project.backend.firebaseValidated = vr.ok;
            project.backend.firebaseProjectId = vr.projectId;
            project.backend.firebaseAppId = vr.appId;
            project.backend.firebasePackageName = vr.packageName;
            if (vr.ok) {
                project.backend.firebaseJsonPath = ZxApplication.get().projects()
                        .importUriToProjectAssets(project.id, uri, "google-services.json", "CONFIG");
            }
            saveAndSync();
            renderAutoSummary();
            showStatus(vr.message, vr.ok);
        } catch (Exception e) {
            showStatus("Error reading file: " + e.getMessage(), false);
        }
    }

    private String joinList(java.util.List<String> list) {
        if (list == null || list.isEmpty()) return "None";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(" • ");
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private interface BoolConsumer { void accept(boolean b); }

    private void showStatus(String msg, boolean ok) {
        statusBanner.setVisibility(View.VISIBLE);
        statusBanner.setText(msg);
        statusBanner.setTextColor(ok ? UiKit.NEON : UiKit.RED);
        statusBanner.setBackground(ColorUtil.roundRect(
                ok ? Color.parseColor("#0D261A") : Color.parseColor("#2B1114"),
                ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), ok ? UiKit.NEON : UiKit.RED));
    }

    private void saveAndSync() {
        BackendCodeGenerator.ensurePermissionsAndComponents(project);
        ZxApplication.get().projects().saveProject(project);
        ZxApplication.get().projects().syncSourceFolder(project);
    }
}
