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
import com.zxdesigner.ui.BaseZxActivity;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.activity.ActivityManagerActivity;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.UiKit;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * Screen 7 — Backend Manager.
 * Selectable cards: No Backend, Firebase, Supabase, REST API, Other Supported Services.
 * Validates google-services.json package match and blocks private/service_role keys.
 */
public class BackendManagerActivity extends BaseZxActivity {
    private ZxProject project;
    private boolean wizardMode = false;
    private LinearLayout configArea;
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

        LinearLayout root = UiKit.makeRootVertical(this);
        root.addView(UiKit.makeTopBar(this, "Backend Manager",
                wizardMode ? "Step 3 of 4 • Cloud Services" : project.appName,
                wizardMode ? "Next →" : "Save", v -> {
                    save();
                    if (wizardMode) {
                        Intent i = new Intent(this, ActivityManagerActivity.class);
                        i.putExtra("project_id", project.id);
                        i.putExtra("wizard_mode", true);
                        startActivity(i);
                    } else {
                        Toast.makeText(this, "Backend settings saved!", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }));
        root.addView(UiKit.divider(this));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 16);
        body.setPadding(p, p, p, p);

        body.addView(UiKit.label(this, "Security: Never embed Firebase private credentials or Supabase service_role keys in generated APKs.", 11.5f, UiKit.AMBER, false));

        body.addView(UiKit.sectionLabel(this, "Choose Backend"));
        addOptionCard(body, ZxBackendSpec.TYPE_NONE, "No Backend", "100% offline local app with zero cloud config");
        addOptionCard(body, ZxBackendSpec.TYPE_FIREBASE, "Firebase", "Auth, Firestore, Realtime DB, Storage & Push");
        addOptionCard(body, ZxBackendSpec.TYPE_SUPABASE, "Supabase", "Project URL, public anon key, Auth, DB & Storage");
        addOptionCard(body, ZxBackendSpec.TYPE_REST, "REST API", "Connect custom JSON HTTP endpoints");
        addOptionCard(body, ZxBackendSpec.TYPE_OTHER, "Other Supported Services", "Appwrite, PocketBase, custom SDKs");

        statusBanner = new TextView(this);
        statusBanner.setVisibility(View.GONE);
        statusBanner.setTextSize(12.5f);
        int sp = ColorUtil.dp(this, 12);
        statusBanner.setPadding(sp, sp, sp, sp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = ColorUtil.dp(this, 12);
        body.addView(statusBanner, slp);

        configArea = new LinearLayout(this);
        configArea.setOrientation(LinearLayout.VERTICAL);
        body.addView(configArea);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderConfig();
    }

    private void addOptionCard(LinearLayout parent, String type, String title, String sub) {
        boolean selected = type.equals(project.backend.type);
        LinearLayout c = UiKit.makeCard(this, selected);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setOnClickListener(v -> {
            project.backend.type = type;
            save();
            recreate();
        });
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(UiKit.label(this, title, 15.5f, Color.WHITE, true));
        col.addView(UiKit.label(this, sub, 12f, UiKit.TEXT_SECONDARY, false));
        c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(UiKit.badge(this, selected ? "ACTIVE" : "SELECT", selected ? UiKit.NEON : UiKit.TEXT_MUTED));
        parent.addView(c);
    }

    private void renderConfig() {
        configArea.removeAllViews();
        statusBanner.setVisibility(View.GONE);
        ZxBackendSpec b = project.backend;

        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(UiKit.label(this, "Firebase Configuration", 16f, Color.WHITE, true));
            card.addView(UiKit.label(this, "Target package: " + project.packageName, 12f, UiKit.CYAN, false));
            if (b.firebaseValidated) {
                showStatus("✓ Validated project '" + b.firebaseProjectId + "' for " + b.firebasePackageName, true);
            }
            card.addView(UiKit.primaryButton(this, "Import google-services.json", v ->
                    jsonPicker.launch(new String[]{"application/json", "*/*"})));

            card.addView(UiKit.sectionLabel(this, "Enable Firebase Services"));
            addCheck(card, "Authentication", b.firebaseAuth, checked -> { b.firebaseAuth = checked; save(); });
            addCheck(card, "Cloud Firestore", b.firebaseFirestore, checked -> { b.firebaseFirestore = checked; save(); });
            addCheck(card, "Realtime Database", b.firebaseRealtimeDb, checked -> { b.firebaseRealtimeDb = checked; save(); });
            addCheck(card, "Cloud Storage", b.firebaseStorage, checked -> { b.firebaseStorage = checked; save(); });
            addCheck(card, "Push Notifications (FCM)", b.firebasePush, checked -> { b.firebasePush = checked; save(); });
            configArea.addView(card);
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(UiKit.label(this, "Supabase Configuration", 16f, Color.WHITE, true));
            card.addView(UiKit.label(this, "Use only your public anon/publishable key.", 12f, UiKit.TEXT_SECONDARY, false));

            EditText urlEt = UiKit.makeInput(this, "https://your-project.supabase.co", b.supabaseUrl, InputType.TYPE_TEXT_VARIATION_URI);
            EditText keyEt = UiKit.makeInput(this, "Anon / Publishable Key", b.supabaseAnonKey, 0);
            card.addView(UiKit.sectionLabel(this, "Project URL"));
            card.addView(urlEt);
            card.addView(UiKit.sectionLabel(this, "Anon / Publishable Key"));
            card.addView(keyEt);

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            TextView saveBtn = UiKit.secondaryButton(this, "Save Keys", v -> {
                String u = urlEt.getText().toString().trim();
                String k = keyEt.getText().toString().trim();
                BackendValidator.ValidationResult vr = BackendValidator.validateSupabaseKeys(u, k);
                if (!vr.ok) { showStatus(vr.message, false); return; }
                b.supabaseUrl = u;
                b.supabaseAnonKey = k;
                save();
                showStatus("✓ Saved safely (project-specific config).", true);
            });
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp1.rightMargin = ColorUtil.dp(this, 8);
            btns.addView(saveBtn, lp1);

            TextView testBtn = UiKit.primaryButton(this, "Test Connection", v -> {
                String u = urlEt.getText().toString().trim();
                String k = keyEt.getText().toString().trim();
                showStatus("Testing connection to Supabase...", true);
                new Thread(() -> {
                    BackendValidator.ValidationResult vr = BackendValidator.testSupabaseConnectionBlocking(u, k);
                    runOnUiThread(() -> {
                        b.supabaseConnected = vr.ok;
                        if (vr.ok) { b.supabaseUrl = u; b.supabaseAnonKey = k; save(); }
                        showStatus(vr.message, vr.ok);
                    });
                }).start();
            });
            btns.addView(testBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
            card.addView(btns);

            card.addView(UiKit.sectionLabel(this, "Enable Supabase Services"));
            addCheck(card, "Authentication", b.supabaseAuth, checked -> { b.supabaseAuth = checked; save(); });
            addCheck(card, "Postgres Database", b.supabaseDatabase, checked -> { b.supabaseDatabase = checked; save(); });
            addCheck(card, "Storage", b.supabaseStorage, checked -> { b.supabaseStorage = checked; save(); });
            configArea.addView(card);
        } else if (ZxBackendSpec.TYPE_REST.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(UiKit.label(this, "REST API Configuration", 16f, Color.WHITE, true));
            EditText urlEt = UiKit.makeInput(this, "https://api.example.com/v1", b.restBaseUrl, InputType.TYPE_TEXT_VARIATION_URI);
            EditText hdrEt = UiKit.makeInput(this, "Auth Header Name (e.g. Authorization)", b.restAuthHeaderName, 0);
            card.addView(urlEt);
            card.addView(hdrEt);
            card.addView(UiKit.primaryButton(this, "Save REST API Config", v -> {
                b.restBaseUrl = urlEt.getText().toString().trim();
                b.restAuthHeaderName = hdrEt.getText().toString().trim();
                b.restVerified = b.restBaseUrl.startsWith("https://");
                save();
                showStatus(b.restVerified ? "✓ HTTPS REST API endpoint saved." : "Warning: Prefer https:// for production apps.", b.restVerified);
            }));
            configArea.addView(card);
        } else if (ZxBackendSpec.TYPE_OTHER.equals(b.type)) {
            LinearLayout card = UiKit.makeCard(this, false);
            card.addView(UiKit.label(this, "Other Supported Service", 16f, Color.WHITE, true));
            EditText nameEt = UiKit.makeInput(this, "Service name (e.g. Appwrite / PocketBase)", b.otherServiceName, 0);
            EditText urlEt = UiKit.makeInput(this, "Endpoint URL", b.otherEndpointUrl, InputType.TYPE_TEXT_VARIATION_URI);
            card.addView(nameEt);
            card.addView(urlEt);
            card.addView(UiKit.primaryButton(this, "Save Service", v -> {
                b.otherServiceName = nameEt.getText().toString().trim();
                b.otherEndpointUrl = urlEt.getText().toString().trim();
                save();
                showStatus("✓ Saved custom service config.", true);
            }));
            configArea.addView(card);
        }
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
            save();
            showStatus(vr.message, vr.ok);
        } catch (Exception e) {
            showStatus("Error reading file: " + e.getMessage(), false);
        }
    }

    private interface BoolConsumer { void accept(boolean b); }

    private void addCheck(LinearLayout parent, String label, boolean initial, BoolConsumer cb) {
        CheckBox ch = new CheckBox(this);
        ch.setText(label);
        ch.setTextColor(UiKit.TEXT_PRIMARY);
        ch.setChecked(initial);
        ch.setOnCheckedChangeListener((btn, checked) -> cb.accept(checked));
        parent.addView(ch);
    }

    private void showStatus(String msg, boolean ok) {
        statusBanner.setVisibility(View.VISIBLE);
        statusBanner.setText(msg);
        statusBanner.setTextColor(ok ? UiKit.NEON : UiKit.RED);
        statusBanner.setBackground(ColorUtil.roundRect(
                ok ? Color.parseColor("#0D261A") : Color.parseColor("#2B1114"),
                ColorUtil.dp(this, 10), ColorUtil.dp(this, 1), ok ? UiKit.NEON : UiKit.RED));
    }

    private void save() {
        ZxApplication.get().projects().saveProject(project);
    }
}
