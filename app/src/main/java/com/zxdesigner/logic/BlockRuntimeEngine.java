package com.zxdesigner.logic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.ScaleAnimation;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxEventLogic;
import com.zxdesigner.model.ZxLogicBlock;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxdesigner.util.ColorUtil;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * REAL-TIME Sketchware-style Block Runtime Interpreter for Live Screen Preview!
 * Executes onCreate, onResume, onClick:<widgetId>, and onSwitch:<widgetId> blocks live
 * against real preview Views, variables, lists, SharedPreferences, animations, dialogs,
 * screen navigation, timers, clipboard, vibrator, and HTTP GET requests!
 */
public class BlockRuntimeEngine {
    public interface RuntimeHost {
        void navigateToActivity(String activityIdOrName);
        void goBack();
        void logConsole(String message, boolean isError);
    }

    private final Activity activity;
    private final ZxProject project;
    private final RuntimeHost host;
    private final SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, String> vars = new HashMap<>();
    private final Map<String, List<String>> lists = new HashMap<>();
    private final Map<String, View> viewByWidgetId = new HashMap<>();
    private final Map<String, View> viewByLabel = new HashMap<>();

    public BlockRuntimeEngine(Activity activity, ZxProject project, RuntimeHost host) {
        this.activity = activity;
        this.project = project;
        this.host = host;
        this.prefs = activity.getSharedPreferences("zx_preview_prefs_" + project.id, Context.MODE_PRIVATE);
    }

    public void resetViews() {
        viewByWidgetId.clear();
        viewByLabel.clear();
    }

    public void bindView(ZxWidgetSpec spec, View view) {
        viewByWidgetId.put(spec.id, view);
        if (spec.label != null && !spec.label.isEmpty()) {
            viewByLabel.put(spec.label.trim().toLowerCase(), view);
        }
    }

    public int executeEvent(ZxActivitySpec screen, String eventName) {
        if (screen == null || screen.eventLogic == null) return 0;
        int executed = 0;
        for (ZxEventLogic ev : screen.eventLogic) {
            if (!eventName.equals(ev.eventName) || ev.blocks == null) continue;
            host.logConsole("▶ Event: " + ev.displayName + " (" + ev.blocks.size() + " blocks)", false);
            for (ZxLogicBlock b : ev.blocks) {
                if (!b.enabled) continue;
                executed++;
                runBlock(b);
            }
        }
        return executed;
    }

    private void runBlock(ZxLogicBlock b) {
        String p1 = interpolate(b.param1);
        String p2 = interpolate(b.param2);
        try {
            switch (b.opcode) {
                case "SHOW_TOAST":
                case "SHOW_SNACKBAR":
                    Toast.makeText(activity, p1, Toast.LENGTH_SHORT).show();
                    host.logConsole("  Toast: " + p1, false);
                    break;
                case "SHOW_TOAST_LONG":
                    Toast.makeText(activity, p1, Toast.LENGTH_LONG).show();
                    host.logConsole("  LongToast: " + p1, false);
                    break;
                case "ADD_SOURCE_DIRECTLY":
                    host.logConsole("  Java: " + (p1.isEmpty() ? "(empty)" : p1), false);
                    Toast.makeText(activity, "Custom Java runs in built APK", Toast.LENGTH_SHORT).show();
                    break;
                case "SHOW_DIALOG":
                case "SHOW_CONFIRM":
                case "SHOW_CONFIRM_DIALOG": {
                    boolean confirm = "SHOW_CONFIRM".equals(b.opcode) || "SHOW_CONFIRM_DIALOG".equals(b.opcode);
                    showDarkNeonDialog(p1.isEmpty() ? "ZX Dialog" : p1, p2, confirm);
                    host.logConsole("  Dialog: " + p1, false);
                    break;
                }
                case "CHECK_CONNECTION": {
                    boolean online = isOnline();
                    String msg = online ? (p1.isEmpty() ? "Internet Connected ✓" : p1)
                            : (p2.isEmpty() ? "No Internet Connection" : p2);
                    if (online) Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                    else showDarkNeonDialog("Offline", msg, false);
                    host.logConsole("  Connection: " + (online ? "ONLINE" : "OFFLINE"), !online);
                    break;
                }
                case "LOGIN_IN_LOGIC": {
                    if (p1.isEmpty() || !p1.contains("@") || p2.length() < 6) {
                        showDarkNeonDialog("Login Failed", "Enter valid email & 6+ char password.", false);
                        host.logConsole("  Login validation failed", true);
                    } else {
                        String backend = project.backend != null ? project.backend.displayLabel() : "Local";
                        showDarkNeonDialog("Login Success", "Signed in via " + backend + " (" + p1 + ")", false);
                        host.logConsole("  Login OK via " + backend + ": " + p1, false);
                    }
                    break;
                }
                case "SIGN_UP_LOGIC": {
                    if (p1.isEmpty() || !p1.contains("@") || p2.length() < 6) {
                        showDarkNeonDialog("Sign Up Failed", "Enter valid email & 6+ char password.", false);
                        host.logConsole("  SignUp validation failed", true);
                    } else {
                        String backend = project.backend != null ? project.backend.displayLabel() : "Local";
                        showDarkNeonDialog("Account Created", "Registered via " + backend + " (" + p1 + ")", false);
                        host.logConsole("  SignUp OK via " + backend + ": " + p1, false);
                    }
                    break;
                }
                case "RESET_PASSWORD_LOGIC":
                    showDarkNeonDialog("Reset Password", "Reset link ready for " + p1, false);
                    host.logConsole("  ResetPassword → " + p1, false);
                    break;
                case "LOGOUT_LOGIC":
                    Toast.makeText(activity, p1.isEmpty() ? "Logged out" : p1, Toast.LENGTH_SHORT).show();
                    host.logConsole("  Logged out", false);
                    break;
                case "COPY_CLIPBOARD": {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("ZX", p1));
                    Toast.makeText(activity, "Copied!", Toast.LENGTH_SHORT).show();
                    host.logConsole("  Copied: " + p1, false);
                    break;
                }
                case "VIBRATE": {
                    long ms = 80;
                    try { ms = Math.min(1000, Math.max(20, Long.parseLong(p1))); } catch (Exception ignored) {}
                    Vibrator v = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
                    if (v != null && v.hasVibrator()) v.vibrate(ms);
                    host.logConsole("  Vibrate " + ms + "ms", false);
                    break;
                }
                case "DEVICE_INFO":
                    String di = Build.MANUFACTURER + " " + Build.MODEL + " • Android " + Build.VERSION.RELEASE;
                    Toast.makeText(activity, di, Toast.LENGTH_SHORT).show();
                    host.logConsole("  Device: " + di, false);
                    break;
                case "SWITCH_ACTIVITY":
                case "OPEN_SCREEN":
                    host.logConsole("  SwitchActivity → " + p1, false);
                    host.navigateToActivity(p1);
                    break;
                case "SWITCH_ACTIVITY_DELAY": {
                    long delay = (long) Math.max(0, parseDouble(p2, 1500));
                    host.logConsole("  SwitchActivity(" + delay + "ms) → " + p1, false);
                    handler.postDelayed(() -> {
                        if (!activity.isFinishing()) host.navigateToActivity(p1);
                    }, delay);
                    break;
                }
                case "FINISH_AFFINITY":
                    host.logConsole("  finishAffinity() — closes app in APK", false);
                    host.goBack();
                    break;
                case "GO_BACK":
                    host.logConsole("  GoBack (finish)", false);
                    host.goBack();
                    break;
                case "OPEN_URL":
                    activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(p1)));
                    host.logConsole("  OpenURL: " + p1, false);
                    break;
                case "SHARE_TEXT": {
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("text/plain");
                    s.putExtra(Intent.EXTRA_TEXT, p1);
                    activity.startActivity(Intent.createChooser(s, "Share"));
                    host.logConsole("  Share: " + p1, false);
                    break;
                }
                case "DIAL_PHONE":
                    activity.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + p1)));
                    break;
                case "SEND_EMAIL":
                    activity.startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + p1)));
                    break;
                case "SET_STRING":
                    vars.put(b.param1, p2);
                    host.logConsole("  var " + b.param1 + " = \"" + p2 + "\"", false);
                    break;
                case "SET_NUMBER":
                case "SET_BOOLEAN":
                    vars.put(b.param1, p2);
                    host.logConsole("  var " + b.param1 + " = " + p2, false);
                    break;
                case "ADD_NUMBER": {
                    double cur = parseDouble(vars.get(b.param1), 0);
                    double next = cur + parseDouble(p2, 1);
                    vars.put(b.param1, String.valueOf(next));
                    host.logConsole("  " + b.param1 + " = " + next, false);
                    break;
                }
                case "SUB_NUMBER": {
                    double cur = parseDouble(vars.get(b.param1), 0);
                    double next = cur - parseDouble(p2, 1);
                    vars.put(b.param1, String.valueOf(next));
                    host.logConsole("  " + b.param1 + " = " + next, false);
                    break;
                }
                case "JOIN_STRINGS": {
                    String cur = vars.getOrDefault(b.param1, "");
                    vars.put(b.param1, cur + p2);
                    host.logConsole("  " + b.param1 + " = \"" + vars.get(b.param1) + "\"", false);
                    break;
                }
                case "OP_RANDOM": {
                    int min = (int) parseDouble(p1, 1);
                    int max = Math.max(min + 1, (int) parseDouble(p2, 100));
                    int val = min + new Random().nextInt(max - min + 1);
                    Toast.makeText(activity, String.valueOf(val), Toast.LENGTH_SHORT).show();
                    host.logConsole("  Random: " + val, false);
                    break;
                }
                case "SAVE_PREF":
                    prefs.edit().putString(p1, p2).apply();
                    host.logConsole("  Pref saved: " + p1 + "=" + p2, false);
                    break;
                case "READ_PREF": {
                    String val = prefs.getString(p1, p2);
                    Toast.makeText(activity, val, Toast.LENGTH_SHORT).show();
                    host.logConsole("  Pref read: " + p1 + " → " + val, false);
                    break;
                }
                case "REMOVE_PREF":
                    prefs.edit().remove(p1).apply();
                    break;
                case "CLEAR_PREFS":
                    prefs.edit().clear().apply();
                    break;
                case "LIST_ADD": {
                    List<String> l = lists.computeIfAbsent(b.param1, k -> new ArrayList<>());
                    l.add(p2);
                    host.logConsole("  List " + b.param1 + " size=" + l.size(), false);
                    break;
                }
                case "LIST_CLEAR":
                    lists.remove(b.param1);
                    break;
                case "LIST_SIZE": {
                    int sz = lists.containsKey(b.param1) ? lists.get(b.param1).size() : 0;
                    Toast.makeText(activity, "Size: " + sz, Toast.LENGTH_SHORT).show();
                    break;
                }
                case "DELAY_MS": {
                    long ms = (long) Math.max(100, parseDouble(p1, 500));
                    handler.postDelayed(() -> {
                        if (!activity.isFinishing()) {
                            Toast.makeText(activity, p2, Toast.LENGTH_SHORT).show();
                            host.logConsole("  Delayed(" + ms + "ms): " + p2, false);
                        }
                    }, ms);
                    break;
                }
                case "SET_TEXT": {
                    View v = findView(b.param1);
                    if (v instanceof TextView) { ((TextView) v).setText(p2); host.logConsole("  setText(" + b.param1 + ")", false); }
                    else if (v instanceof Button) { ((Button) v).setText(p2); }
                    else host.logConsole("  View not found: " + b.param1, true);
                    break;
                }
                case "SET_TEXT_COLOR": {
                    View v = findView(b.param1);
                    if (v instanceof TextView) ((TextView) v).setTextColor(ColorUtil.parseSafe(p2, Color.WHITE));
                    break;
                }
                case "SET_BG_COLOR": {
                    View v = findView(b.param1);
                    if (v != null) v.setBackgroundColor(ColorUtil.parseSafe(p2, Color.parseColor("#14241C")));
                    break;
                }
                case "SET_VISIBILITY": {
                    View v = findView(b.param1);
                    if (v != null) {
                        if ("GONE".equalsIgnoreCase(p2)) v.setVisibility(View.GONE);
                        else if ("INVISIBLE".equalsIgnoreCase(p2)) v.setVisibility(View.INVISIBLE);
                        else v.setVisibility(View.VISIBLE);
                    }
                    break;
                }
                case "TOGGLE_VISIBILITY": {
                    View v = findView(b.param1);
                    if (v != null) v.setVisibility(v.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                    break;
                }
                case "SET_ALPHA": {
                    View v = findView(b.param1);
                    if (v != null) v.setAlpha((float) Math.max(0.0, Math.min(1.0, parseDouble(p2, 1.0))));
                    break;
                }
                case "SET_PROGRESS": {
                    View v = findView(b.param1);
                    if (v instanceof ProgressBar) ((ProgressBar) v).setProgress((int) parseDouble(p2, 50));
                    break;
                }
                case "SET_CHECKED": {
                    View v = findView(b.param1);
                    if (v instanceof Switch) ((Switch) v).setChecked("true".equalsIgnoreCase(p2));
                    break;
                }
                case "ANIMATE_PULSE":
                case "ANIMATE_BOUNCE": {
                    View v = findView(b.param1);
                    if (v != null) {
                        ScaleAnimation sa = new ScaleAnimation(1f, 1.08f, 1f, 1.08f,
                                ScaleAnimation.RELATIVE_TO_SELF, 0.5f, ScaleAnimation.RELATIVE_TO_SELF, 0.5f);
                        sa.setDuration(180);
                        sa.setRepeatCount(1);
                        sa.setRepeatMode(ScaleAnimation.REVERSE);
                        v.startAnimation(sa);
                    }
                    break;
                }
                case "ANIMATE_FADE_IN": {
                    View v = findView(b.param1);
                    if (v != null) {
                        AlphaAnimation aa = new AlphaAnimation(0f, 1f);
                        aa.setDuration((long) Math.max(150, parseDouble(p2, 350)));
                        v.startAnimation(aa);
                    }
                    break;
                }
                case "HTTP_GET": {
                    host.logConsole("  HTTP GET " + p1, false);
                    new Thread(() -> {
                        try {
                            HttpURLConnection c = (HttpURLConnection) new URL(p1).openConnection();
                            c.setConnectTimeout(5000);
                            int code = c.getResponseCode();
                            c.disconnect();
                            handler.post(() -> {
                                Toast.makeText(activity, "HTTP " + code, Toast.LENGTH_SHORT).show();
                                host.logConsole("  HTTP Response: " + code, false);
                            });
                        } catch (Exception ex) {
                            handler.post(() -> host.logConsole("  HTTP error: " + ex.getMessage(), true));
                        }
                    }).start();
                    break;
                }
                case "LOG_DEBUG":
                    host.logConsole("[" + p1 + "] " + p2, false);
                    break;
                case "LOG_ERROR":
                    host.logConsole("[" + p1 + "] " + p2, true);
                    break;
                default:
                    host.logConsole("  Executed: " + b.summary(), false);
                    break;
            }
        } catch (Exception e) {
            host.logConsole("  ERROR (" + b.opcode + "): " + e.getMessage(), true);
        }
    }

    private View findView(String key) {
        if (key == null || key.trim().isEmpty()) return null;
        if (viewByWidgetId.containsKey(key)) return viewByWidgetId.get(key);
        return viewByLabel.get(key.trim().toLowerCase());
    }

    private String interpolate(String raw) {
        if (raw == null) return "";
        String out = raw;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            out = out.replace("{" + e.getKey() + "}", e.getValue());
        }
        return out;
    }

    private double parseDouble(String s, double fb) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return fb; }
    }

    private void showDarkNeonDialog(String title, String message, boolean confirm) {
        if (activity == null || activity.isFinishing()) return;
        final android.app.Dialog d = new android.app.Dialog(activity);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        android.widget.LinearLayout card = new android.widget.LinearLayout(activity);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = ColorUtil.dp(activity, 20);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(ColorUtil.roundRect(Color.parseColor("#111720"),
                ColorUtil.dp(activity, 20), ColorUtil.dp(activity, 1), Color.parseColor("#00FF87")));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText("●  " + title);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(17f);
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        card.addView(tvTitle);

        TextView tvMsg = new TextView(activity);
        tvMsg.setText(message == null ? "" : message);
        tvMsg.setTextColor(Color.parseColor("#B6C2D2"));
        tvMsg.setTextSize(14f);
        tvMsg.setPadding(0, ColorUtil.dp(activity, 10), 0, ColorUtil.dp(activity, 18));
        card.addView(tvMsg);

        android.widget.LinearLayout row = new android.widget.LinearLayout(activity);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.END);
        if (confirm) {
            TextView cancel = new TextView(activity);
            cancel.setText("Cancel");
            cancel.setTextColor(Color.parseColor("#B6C2D2"));
            cancel.setTextSize(13.5f);
            cancel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            cancel.setPadding(ColorUtil.dp(activity, 16), ColorUtil.dp(activity, 10), ColorUtil.dp(activity, 16), ColorUtil.dp(activity, 10));
            cancel.setBackground(ColorUtil.roundRect(Color.parseColor("#1B2330"),
                    ColorUtil.dp(activity, 12), ColorUtil.dp(activity, 1), Color.parseColor("#303C4E")));
            cancel.setOnClickListener(v -> { d.dismiss(); host.logConsole("  Dialog: Cancel clicked", false); });
            android.widget.LinearLayout.LayoutParams clp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = ColorUtil.dp(activity, 10);
            row.addView(cancel, clp);
        }
        TextView ok = new TextView(activity);
        ok.setText(confirm ? "Confirm" : "OK");
        ok.setTextColor(Color.parseColor("#03150C"));
        ok.setTextSize(13.5f);
        ok.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        ok.setPadding(ColorUtil.dp(activity, 20), ColorUtil.dp(activity, 10), ColorUtil.dp(activity, 20), ColorUtil.dp(activity, 10));
        ok.setBackground(ColorUtil.roundRect(Color.parseColor("#00FF87"), ColorUtil.dp(activity, 12), 0, 0));
        ok.setOnClickListener(v -> {
            d.dismiss();
            if (confirm) Toast.makeText(activity, "Confirmed!", Toast.LENGTH_SHORT).show();
            host.logConsole("  Dialog: OK clicked", false);
        });
        row.addView(ok);
        card.addView(row);

        d.setContentView(card);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int w = Math.min(activity.getResources().getDisplayMetrics().widthPixels - ColorUtil.dp(activity, 40), ColorUtil.dp(activity, 360));
            d.getWindow().setLayout(w, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private boolean isOnline() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    activity.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    public void cleanup() {
        handler.removeCallbacksAndMessages(null);
    }
}
