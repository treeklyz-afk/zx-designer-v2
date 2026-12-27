package com.zxdesigner.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.ZxApplication;
import com.zxdesigner.data.AuthStore;
import com.zxdesigner.firebase.ZxFirebaseManager;
import com.zxdesigner.util.ColorUtil;
import com.zxdesigner.util.Responsive;
import com.zxdesigner.util.UiKit;

/**
 * Screen 3 — Authentication connected to Firebase Auth (project from google-services.json)
 * with seamless local offline account fallback and guest mode.
 */
public class AuthActivity extends BaseZxActivity {
    private boolean isRegisterMode = false;
    private LinearLayout formContainer;
    private TextView tabLogin, tabRegister, errorBanner;
    private boolean showPass = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isRegisterMode = "register".equalsIgnoreCase(getIntent().getStringExtra("mode"));

        LinearLayout root = UiKit.makeRootVertical(this);
        ZxFirebaseManager fb = ZxApplication.get().firebase();
        root.addView(UiKit.makeTopBar(this, "Account",
                fb.isReady() ? "Firebase Auth • " + fb.getProjectId() : "Local offline studio", null, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int ph = Responsive.padH(this);
        body.setPadding(ph, ColorUtil.dp(this, 18), ph, ColorUtil.dp(this, 24));

        // Mode Tabs
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackground(ColorUtil.roundRect(UiKit.CARD, ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.STROKE));
        int tp = ColorUtil.dp(this, 4);
        tabs.setPadding(tp, tp, tp, tp);

        tabLogin = makeTab("Login");
        tabRegister = makeTab("Create Account");
        tabLogin.setOnClickListener(v -> { isRegisterMode = false; renderForm(); });
        tabRegister.setOnClickListener(v -> { isRegisterMode = true; renderForm(); });
        tabs.addView(tabLogin, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(tabRegister, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(tabs);

        errorBanner = new TextView(this);
        errorBanner.setVisibility(View.GONE);
        errorBanner.setTextColor(UiKit.RED);
        errorBanner.setTextSize(Responsive.safeSp(this, 13.5f));
        errorBanner.setBackground(ColorUtil.roundRect(Color.parseColor("#2B1114"), ColorUtil.dp(this, 12), ColorUtil.dp(this, 1), UiKit.RED));
        int ep = ColorUtil.dp(this, 14);
        errorBanner.setPadding(ep, ep, ep, ep);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = ColorUtil.dp(this, 14);
        errorBanner.setLayoutParams(errLp);
        body.addView(errorBanner);

        formContainer = new LinearLayout(this);
        formContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = ColorUtil.dp(this, 18);
        formContainer.setLayoutParams(fLp);
        body.addView(formContainer);

        TextView guest = new TextView(this);
        guest.setText("Skip & Continue as Guest");
        guest.setTextColor(UiKit.NEON);
        guest.setGravity(Gravity.CENTER);
        guest.setTextSize(Responsive.safeSp(this, 14.5f));
        guest.setTypeface(Typeface.DEFAULT_BOLD);
        guest.setMinHeight(ColorUtil.dp(this, 50));
        guest.setOnClickListener(v -> {
            ZxApplication.get().auth().continueAsGuest();
            openHome();
        });
        body.addView(guest);

        ScrollView scroll = Responsive.wrapScrollable(this, body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        renderForm();
    }

    private TextView makeTab(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(Responsive.safeSp(this, 14f));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setMinHeight(ColorUtil.dp(this, 46));
        t.setPadding(ColorUtil.dp(this, 10), ColorUtil.dp(this, 10), ColorUtil.dp(this, 10), ColorUtil.dp(this, 10));
        return t;
    }

    private void renderForm() {
        errorBanner.setVisibility(View.GONE);
        showPass = false;
        tabLogin.setBackground(!isRegisterMode ? ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 9), 0, 0) : null);
        tabLogin.setTextColor(!isRegisterMode ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);
        tabRegister.setBackground(isRegisterMode ? ColorUtil.roundRect(UiKit.NEON, ColorUtil.dp(this, 9), 0, 0) : null);
        tabRegister.setTextColor(isRegisterMode ? UiKit.NEON_DARK : UiKit.TEXT_SECONDARY);

        formContainer.removeAllViews();
        AuthStore localAuth = ZxApplication.get().auth();
        ZxFirebaseManager fb = ZxApplication.get().firebase();

        if (!isRegisterMode) {
            formContainer.addView(UiKit.label(this, "Sign in to your workspace", 20f, Color.WHITE, true));
            TextView sub = UiKit.label(this,
                    fb.isReady() ? "Uses Firebase Auth (" + fb.getProjectId() + ") with local fallback." : "Your projects are saved locally & offline.",
                    13f, UiKit.TEXT_SECONDARY, false);
            sub.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 16));
            formContainer.addView(sub);

            EditText emailEt = UiKit.makeInput(this, "Email address", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText passEt = UiKit.makeInput(this, "Password", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            formContainer.addView(emailEt);
            formContainer.addView(passEt);

            LinearLayout helpers = new LinearLayout(this);
            helpers.setOrientation(Responsive.shouldStackButtons(this) ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            helpers.setPadding(0, 0, 0, ColorUtil.dp(this, 14));
            TextView toggle = UiKit.label(this, "Show password", 13f, UiKit.CYAN, true);
            toggle.setPadding(0, ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 6));
            toggle.setOnClickListener(v -> {
                showPass = !showPass;
                passEt.setInputType(showPass
                        ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                        : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
                passEt.setSelection(passEt.getText().length());
                toggle.setText(showPass ? "Hide password" : "Show password");
            });
            helpers.addView(toggle, new LinearLayout.LayoutParams(
                    Responsive.shouldStackButtons(this) ? ViewGroup.LayoutParams.WRAP_CONTENT : 0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Responsive.shouldStackButtons(this) ? 0f : 1f));

            TextView forgot = UiKit.label(this, "Forgot password?", 13f, UiKit.TEXT_SECONDARY, false);
            forgot.setPadding(0, ColorUtil.dp(this, 6), 0, ColorUtil.dp(this, 6));
            forgot.setOnClickListener(v -> showForgotPasswordDialog(emailEt.getText().toString()));
            helpers.addView(forgot);
            formContainer.addView(helpers);

            TextView loginBtn = UiKit.primaryButton(this, "Login", null);
            loginBtn.setOnClickListener(v -> {
                String em = emailEt.getText().toString().trim();
                String pw = passEt.getText().toString();
                if (!Patterns.EMAIL_ADDRESS.matcher(em).matches()) { showError("Enter a valid email address."); return; }
                if (pw.isEmpty()) { showError("Enter your password."); return; }

                if (fb.isReady()) {
                    loginBtn.setEnabled(false);
                    loginBtn.setText("Signing in...");
                    fb.login(em, pw, (ok, msg, name, email) -> runOnUiThread(() -> {
                        loginBtn.setEnabled(true);
                        loginBtn.setText("Login");
                        if (ok) {
                            localAuth.setCloudSession(name, email);
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                            openHome();
                        } else {
                            // Try local offline account before surfacing error
                            AuthStore.AuthResult localRes = localAuth.login(em, pw);
                            if (localRes.success) {
                                Toast.makeText(this, "Signed in offline!", Toast.LENGTH_SHORT).show();
                                openHome();
                            } else {
                                showError(msg);
                            }
                        }
                    }));
                } else {
                    AuthStore.AuthResult res = localAuth.login(em, pw);
                    if (res.success) { Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show(); openHome(); }
                    else showError(res.message);
                }
            });
            formContainer.addView(loginBtn);
        } else {
            formContainer.addView(UiKit.label(this, "Create your ZX account", 20f, Color.WHITE, true));
            TextView sub = UiKit.label(this,
                    fb.isReady() ? "Registers in Firebase Auth (" + fb.getProjectId() + ") & locally." : "Stored securely with salted SHA-256 on device.",
                    13f, UiKit.TEXT_SECONDARY, false);
            sub.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 16));
            formContainer.addView(sub);

            EditText nameEt = UiKit.makeInput(this, "Full name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            EditText emailEt = UiKit.makeInput(this, "Email address", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText passEt = UiKit.makeInput(this, "Password (min 6 chars)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            EditText confirmEt = UiKit.makeInput(this, "Confirm password", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            formContainer.addView(nameEt);
            formContainer.addView(emailEt);
            formContainer.addView(passEt);
            formContainer.addView(confirmEt);

            TextView toggle = UiKit.label(this, "Show passwords", 13f, UiKit.CYAN, true);
            toggle.setPadding(0, ColorUtil.dp(this, 4), 0, ColorUtil.dp(this, 12));
            toggle.setOnClickListener(v -> {
                showPass = !showPass;
                int mode = showPass
                        ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                        : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                passEt.setInputType(mode);
                confirmEt.setInputType(mode);
                toggle.setText(showPass ? "Hide passwords" : "Show passwords");
            });
            formContainer.addView(toggle);

            TextView regBtn = UiKit.primaryButton(this, "Create Account", null);
            regBtn.setOnClickListener(v -> {
                String nm = nameEt.getText().toString().trim();
                String em = emailEt.getText().toString().trim();
                String pw = passEt.getText().toString();
                String cf = confirmEt.getText().toString();
                if (nm.length() < 2) { showError("Enter your full name."); return; }
                if (!Patterns.EMAIL_ADDRESS.matcher(em).matches()) { showError("Enter a valid email address."); return; }
                if (pw.length() < 6) { showError("Password must be at least 6 characters."); return; }
                if (!pw.equals(cf)) { showError("Passwords do not match."); return; }

                if (fb.isReady()) {
                    regBtn.setEnabled(false);
                    regBtn.setText("Creating account...");
                    fb.register(nm, em, pw, (ok, msg, name, email) -> runOnUiThread(() -> {
                        regBtn.setEnabled(true);
                        regBtn.setText("Create Account");
                        if (ok) {
                            localAuth.register(nm, em, pw, cf); // mirror for offline access
                            localAuth.setCloudSession(name, email);
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                            openHome();
                        } else {
                            showError(msg);
                        }
                    }));
                } else {
                    AuthStore.AuthResult res = localAuth.register(nm, em, pw, cf);
                    if (res.success) { Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show(); openHome(); }
                    else showError(res.message);
                }
            });
            formContainer.addView(regBtn);
        }
    }

    private void showForgotPasswordDialog(String prefillEmail) {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = ColorUtil.dp(this, 18);
        ll.setPadding(p, p, p, p);
        EditText email = UiKit.makeInput(this, "Registered email", prefillEmail, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        ll.addView(email);

        new AlertDialog.Builder(this)
                .setTitle("Reset Password")
                .setMessage("Sends a Firebase password reset email.")
                .setView(ll)
                .setPositiveButton("Send Email", (d, w) -> {
                    String em = email.getText().toString().trim();
                    if (!Patterns.EMAIL_ADDRESS.matcher(em).matches()) { showError("Enter a valid email."); return; }
                    ZxApplication.get().firebase().sendPasswordReset(em, (ok, msg, n, e) ->
                            runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show()));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showError(String msg) {
        errorBanner.setText(msg);
        errorBanner.setVisibility(View.VISIBLE);
    }

    private void openHome() {
        Intent i = new Intent(this, HomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }
}
