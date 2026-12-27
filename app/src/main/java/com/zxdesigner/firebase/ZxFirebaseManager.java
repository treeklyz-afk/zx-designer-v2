package com.zxdesigner.firebase;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.zxdesigner.BuildConfig;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Connects ZX Designer to Firebase (project parsed directly from assets/google-services.json).
 * Provides:
 * - Email/Password Auth (Create Account, Login, Password Reset) with offline guest fallback
 * - In-App Update Checker (RTDB path: zx_designer/app_update)
 * - Bug Report Submission (RTDB path: zx_designer/bug_reports) with local history queue
 */
public class ZxFirebaseManager {
    private static final String PREFS = "zx_bug_reports_local";
    private static final String KEY_REPORTS = "reports_json";

    public static class UpdateInfo {
        public int latestVersionCode;
        public String latestVersionName = "";
        public String releaseNotes = "";
        public String downloadUrl = "";
        public boolean forceUpdate = false;
        public boolean hasUpdate = false;
    }

    public static class BugReportRecord {
        public String id;
        public String category;
        public String description;
        public String userEmail;
        public String appVersion;
        public String device;
        public String status; // SENT, QUEUED_OFFLINE
        public long timestamp;
    }

    public interface AuthCallback {
        void onComplete(boolean success, String message, String displayName, String email);
    }

    public interface UpdateCallback {
        void onResult(boolean reachable, UpdateInfo info, String message);
    }

    public interface ReportCallback {
        void onResult(boolean sentToCloud, String message);
    }

    private final Context context;
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();
    private boolean initialized = false;
    private boolean exactPackageMatched = false;
    private String projectId = "";
    private String databaseUrl = "";
    private String registeredPackages = "";
    private String initStatus = "Not initialized";

    public ZxFirebaseManager(Context ctx) {
        this.context = ctx.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        initFromGoogleServicesAsset();
    }

    private void initFromGoogleServicesAsset() {
        try {
            if (!FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp app = FirebaseApp.getInstance();
                projectId = app.getOptions().getProjectId() != null ? app.getOptions().getProjectId() : "";
                databaseUrl = app.getOptions().getDatabaseUrl() != null ? app.getOptions().getDatabaseUrl() : "";
                initialized = true;
                exactPackageMatched = true;
                initStatus = "Connected natively (" + projectId + ")";
                return;
            }

            try (InputStream in = context.getAssets().open("google-services.json");
                 InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                JsonObject pi = root.getAsJsonObject("project_info");
                projectId = pi.has("project_id") ? pi.get("project_id").getAsString() : "";
                databaseUrl = pi.has("firebase_url") ? pi.get("firebase_url").getAsString() : "";
                String projectNum = pi.has("project_number") ? pi.get("project_number").getAsString() : "";
                String bucket = pi.has("storage_bucket") ? pi.get("storage_bucket").getAsString() : "";

                JsonArray clients = root.getAsJsonArray("client");
                JsonObject chosen = null;
                StringBuilder pkgs = new StringBuilder();
                for (JsonElement el : clients) {
                    JsonObject c = el.getAsJsonObject();
                    String pkg = c.getAsJsonObject("client_info")
                            .getAsJsonObject("android_client_info")
                            .get("package_name").getAsString();
                    if (pkgs.length() > 0) pkgs.append(", ");
                    pkgs.append(pkg);
                    if (context.getPackageName().equals(pkg)) {
                        chosen = c;
                        exactPackageMatched = true;
                    } else if (chosen == null) {
                        chosen = c;
                    }
                }
                registeredPackages = pkgs.toString();
                if (chosen == null) {
                    initStatus = "No client entry found in google-services.json";
                    return;
                }
                String appId = chosen.getAsJsonObject("client_info").get("mobilesdk_app_id").getAsString();
                String apiKey = chosen.getAsJsonArray("api_key").get(0).getAsJsonObject().get("current_key").getAsString();

                FirebaseOptions.Builder fb = new FirebaseOptions.Builder()
                        .setProjectId(projectId)
                        .setApplicationId(appId)
                        .setApiKey(apiKey)
                        .setGcmSenderId(projectNum)
                        .setStorageBucket(bucket);
                if (!databaseUrl.isEmpty()) fb.setDatabaseUrl(databaseUrl);

                FirebaseApp.initializeApp(context, fb.build());
                initialized = true;
                initStatus = exactPackageMatched
                        ? "Connected to " + projectId + " (exact package match)"
                        : "Connected to " + projectId + " (add '" + context.getPackageName() + "' in Firebase Console for full OAuth/plugin support)";
            }
        } catch (Exception e) {
            initialized = false;
            initStatus = "Offline / init error: " + e.getMessage();
        }
    }

    public boolean isReady() { return initialized; }
    public boolean isExactPackageMatched() { return exactPackageMatched; }
    public String getProjectId() { return projectId; }
    public String getDatabaseUrl() { return databaseUrl; }
    public String getRegisteredPackages() { return registeredPackages; }
    public String getInitStatus() { return initStatus; }

    public FirebaseUser currentUser() {
        if (!initialized) return null;
        try { return FirebaseAuth.getInstance().getCurrentUser(); }
        catch (Exception e) { return null; }
    }

    public void login(String email, String password, AuthCallback cb) {
        if (!initialized) {
            cb.onComplete(false, "Firebase not available offline.", "", email);
            return;
        }
        try {
            FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
                            String name = (u != null && u.getDisplayName() != null && !u.getDisplayName().isEmpty())
                                    ? u.getDisplayName() : email.split("@")[0];
                            cb.onComplete(true, "Signed in with Firebase!", name, u != null ? u.getEmail() : email);
                        } else {
                            String err = task.getException() != null ? task.getException().getMessage() : "Login failed.";
                            cb.onComplete(false, err, "", email);
                        }
                    });
        } catch (Exception e) {
            cb.onComplete(false, e.getMessage(), "", email);
        }
    }

    public void register(String fullName, String email, String password, AuthCallback cb) {
        if (!initialized) {
            cb.onComplete(false, "Firebase not available offline.", fullName, email);
            return;
        }
        try {
            FirebaseAuth.getInstance().createUserWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
                            if (u != null && fullName != null && !fullName.trim().isEmpty()) {
                                u.updateProfile(new UserProfileChangeRequest.Builder()
                                        .setDisplayName(fullName.trim()).build());
                            }
                            cb.onComplete(true, "Firebase account created!", fullName.trim(), u != null ? u.getEmail() : email);
                        } else {
                            String err = task.getException() != null ? task.getException().getMessage() : "Registration failed.";
                            cb.onComplete(false, err, fullName, email);
                        }
                    });
        } catch (Exception e) {
            cb.onComplete(false, e.getMessage(), fullName, email);
        }
    }

    public void sendPasswordReset(String email, AuthCallback cb) {
        if (!initialized) {
            cb.onComplete(false, "Firebase not available offline.", "", email);
            return;
        }
        try {
            FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim())
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            cb.onComplete(true, "Password reset email sent to " + email, "", email);
                        } else {
                            String err = task.getException() != null ? task.getException().getMessage() : "Reset failed.";
                            cb.onComplete(false, err, "", email);
                        }
                    });
        } catch (Exception e) {
            cb.onComplete(false, e.getMessage(), "", email);
        }
    }

    public void signOut() {
        if (!initialized) return;
        try { FirebaseAuth.getInstance().signOut(); } catch (Exception ignored) {}
    }

    public void checkForUpdates(UpdateCallback cb) {
        if (!initialized || databaseUrl.isEmpty()) {
            cb.onResult(false, null, "Firebase Realtime Database not configured.");
            return;
        }
        try {
            DatabaseReference ref = FirebaseDatabase.getInstance(databaseUrl)
                    .getReference("zx_designer/app_update");
            ref.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snap) {
                    if (!snap.exists()) {
                        UpdateInfo upToDate = new UpdateInfo();
                        upToDate.latestVersionCode = BuildConfig.VERSION_CODE;
                        upToDate.latestVersionName = BuildConfig.VERSION_NAME;
                        upToDate.hasUpdate = false;
                        cb.onResult(true, upToDate, "You're on the latest version (v" + BuildConfig.VERSION_NAME + ").");
                        return;
                    }
                    UpdateInfo info = new UpdateInfo();
                    Long vc = snap.child("latestVersionCode").getValue(Long.class);
                    info.latestVersionCode = vc != null ? vc.intValue() : BuildConfig.VERSION_CODE;
                    String vn = snap.child("latestVersionName").getValue(String.class);
                    info.latestVersionName = vn != null ? vn : BuildConfig.VERSION_NAME;
                    String rn = snap.child("releaseNotes").getValue(String.class);
                    info.releaseNotes = rn != null ? rn : "Performance improvements and bug fixes.";
                    String url = snap.child("downloadUrl").getValue(String.class);
                    info.downloadUrl = url != null ? url : "";
                    Boolean force = snap.child("forceUpdate").getValue(Boolean.class);
                    info.forceUpdate = Boolean.TRUE.equals(force);
                    info.hasUpdate = info.latestVersionCode > BuildConfig.VERSION_CODE;
                    cb.onResult(true, info, info.hasUpdate
                            ? "New update available: v" + info.latestVersionName
                            : "You're up to date (v" + BuildConfig.VERSION_NAME + ").");
                }

                @Override
                public void onCancelled(DatabaseError error) {
                    cb.onResult(false, null, "Update check blocked: " + error.getMessage());
                }
            });
        } catch (Exception e) {
            cb.onResult(false, null, "Update check failed: " + e.getMessage());
        }
    }

    public void submitBugReport(String category, String description, String userEmail, String diagnostics, ReportCallback cb) {
        BugReportRecord rec = new BugReportRecord();
        rec.id = "bug_" + System.currentTimeMillis();
        rec.category = category;
        rec.description = description;
        rec.userEmail = userEmail;
        rec.appVersion = BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")";
        rec.device = Build.MANUFACTURER + " " + Build.MODEL + " (Android " + Build.VERSION.RELEASE + " / SDK " + Build.VERSION.SDK_INT + ")";
        rec.timestamp = System.currentTimeMillis();

        if (!initialized || databaseUrl.isEmpty()) {
            rec.status = "QUEUED_OFFLINE";
            saveLocalReport(rec);
            cb.onResult(false, "Saved locally (offline). Export or retry when online.");
            return;
        }

        try {
            DatabaseReference ref = FirebaseDatabase.getInstance(databaseUrl)
                    .getReference("zx_designer/bug_reports").push();
            rec.id = ref.getKey() != null ? ref.getKey() : rec.id;

            Map<String, Object> payload = new HashMap<>();
            payload.put("id", rec.id);
            payload.put("category", rec.category);
            payload.put("description", rec.description);
            payload.put("userEmail", rec.userEmail);
            payload.put("appVersion", rec.appVersion);
            payload.put("device", rec.device);
            payload.put("diagnostics", diagnostics != null ? diagnostics : "");
            payload.put("timestamp", rec.timestamp);

            ref.setValue(payload).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    rec.status = "SENT";
                    saveLocalReport(rec);
                    cb.onResult(true, "Bug report sent to Firebase! ID: " + rec.id);
                } else {
                    rec.status = "QUEUED_OFFLINE";
                    saveLocalReport(rec);
                    String err = task.getException() != null ? task.getException().getMessage() : "Upload failed";
                    cb.onResult(false, "Saved locally (" + err + ").");
                }
            });
        } catch (Exception e) {
            rec.status = "QUEUED_OFFLINE";
            saveLocalReport(rec);
            cb.onResult(false, "Saved locally: " + e.getMessage());
        }
    }

    public List<BugReportRecord> loadLocalReports() {
        String raw = prefs.getString(KEY_REPORTS, "[]");
        Type t = new TypeToken<ArrayList<BugReportRecord>>() {}.getType();
        List<BugReportRecord> list = gson.fromJson(raw, t);
        return list != null ? list : new ArrayList<>();
    }

    private void saveLocalReport(BugReportRecord rec) {
        List<BugReportRecord> all = loadLocalReports();
        all.add(0, rec);
        if (all.size() > 30) all = all.subList(0, 30);
        prefs.edit().putString(KEY_REPORTS, gson.toJson(all)).apply();
    }
}
