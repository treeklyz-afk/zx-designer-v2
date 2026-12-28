package com.zxdesigner.backend;

import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxComponentSpec;
import com.zxdesigner.model.ZxProject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Automatic Backend Code, Permissions & Components generator for ZX Designer v2.8.
 *
 * When a user simply enables Firebase, Supabase, REST API, or Other Service in
 * Backend Manager, this generator automatically wires:
 *   1. Required Android permissions (INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS)
 *   2. Ready-made project components (fAuth, fDb, fStore, sb, api, etc.)
 *   3. Pure Android SDK helper Java classes (compilable on-device with ECJ 4.6.1 + D8!)
 *   4. Proper Gradle dependencies for GitHub Actions / Android Studio builds
 *   5. Safe client-only config copying (never embeds private keys or service_role keys!)
 */
public final class BackendCodeGenerator {

    private static final Set<String> AUTO_COMPONENT_NAMES = new HashSet<>(Arrays.asList(
            "fAuth", "fDb", "fStore", "fStorage", "fcm",
            "sb", "sbAuth", "sbDb", "sbStorage",
            "api", "customSvc",
            "ads", "material3"
    ));

    public static final class BackendSummary {
        public final List<String> helperFiles = new ArrayList<>();
        public final List<String> autoPermissions = new ArrayList<>();
        public final List<String> autoComponents = new ArrayList<>();
        public final List<String> autoGradleDeps = new ArrayList<>();
        public String backendType = ZxBackendSpec.TYPE_NONE;
        public String summaryLine = "";
    }

    private BackendCodeGenerator() {}

    /**
     * Automatically syncs project.permissions and project.components whenever backend,
     * Ads, or Material 3 toggles change in Backend Manager. Preserves user's custom components.
     */
    public static void ensurePermissionsAndComponents(ZxProject project) {
        if (project == null) return;
        if (project.backend == null) project.backend = new ZxBackendSpec();
        if (project.permissions == null) project.permissions = new ArrayList<>();
        if (project.components == null) project.components = new ArrayList<>();

        ensurePermission(project, "android.permission.INTERNET");

        // Remove stale auto-managed backend components before adding active ones
        List<ZxComponentSpec> kept = new ArrayList<>();
        boolean hasPrefs = false;
        for (ZxComponentSpec c : project.components) {
            if (c != null && c.name != null && AUTO_COMPONENT_NAMES.contains(c.name)) {
                continue;
            }
            if (c != null && ("prefs".equals(c.name) || "SharedPreferences".equals(c.type))) {
                hasPrefs = true;
            }
            kept.add(c);
        }
        project.components = kept;

        ZxBackendSpec b = project.backend;

        // Always auto-add SharedPreferences ('prefs') component when any backend/auth is enabled!
        if (!ZxBackendSpec.TYPE_NONE.equals(b.type) && !hasPrefs) {
            project.components.add(new ZxComponentSpec("SharedPreferences", "prefs",
                    "Auto: Stores login session & local user data", "#2CA5E2"));
        }

        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            ensurePermission(project, "android.permission.ACCESS_NETWORK_STATE");
            if (b.firebaseAuth) {
                project.components.add(new ZxComponentSpec("FirebaseAuth", "fAuth",
                        "Auto: Email/Password login, signup & Home routing", "#FF9100"));
            }
            if (b.firebaseRealtimeDb) {
                project.components.add(new ZxComponentSpec("FirebaseDB", "fDb",
                        "Auto: Realtime Database push/set/read/delete", "#FF7600"));
            }
            if (b.firebaseFirestore) {
                project.components.add(new ZxComponentSpec("Firestore", "fStore",
                        "Auto: Cloud Firestore document sync", "#FFB300"));
            }
            if (b.firebaseStorage) {
                project.components.add(new ZxComponentSpec("FirebaseStorage", "fStorage",
                        "Auto: Cloud file storage endpoint helper", "#FFA726"));
            }
            if (b.firebasePush) {
                ensurePermission(project, "android.permission.POST_NOTIFICATIONS");
                project.components.add(new ZxComponentSpec("FirebaseMessaging", "fcm",
                        "Auto: Push notification permission & config", "#FF6E40"));
            }
            if (!b.firebaseAuth && !b.firebaseRealtimeDb && !b.firebaseFirestore
                    && !b.firebaseStorage && !b.firebasePush) {
                project.components.add(new ZxComponentSpec("FirebaseAuth", "fAuth",
                        "Auto: Ready (enable services in Backend Manager)", "#FF9100"));
            }
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            ensurePermission(project, "android.permission.ACCESS_NETWORK_STATE");
            project.components.add(new ZxComponentSpec("SupabaseClient", "sb",
                    "Auto: Supabase client (public anon key only)", "#00FF87"));
            if (b.supabaseAuth) {
                project.components.add(new ZxComponentSpec("SupabaseAuth", "sbAuth",
                        "Auto: GoTrue email/password auth & Home routing", "#00E5FF"));
            }
            if (b.supabaseDatabase) {
                project.components.add(new ZxComponentSpec("SupabaseDB", "sbDb",
                        "Auto: PostgREST select/insert/update/delete", "#00FF87"));
            }
            if (b.supabaseStorage) {
                project.components.add(new ZxComponentSpec("SupabaseStorage", "sbStorage",
                        "Auto: Public bucket URL helper", "#26C6DA"));
            }
        } else if (ZxBackendSpec.TYPE_REST.equals(b.type)) {
            ensurePermission(project, "android.permission.ACCESS_NETWORK_STATE");
            project.components.add(new ZxComponentSpec("RequestNetwork", "api",
                    "Auto: REST HTTP GET/POST/PUT/DELETE client", "#00E5FF"));
        } else if (ZxBackendSpec.TYPE_OTHER.equals(b.type)) {
            ensurePermission(project, "android.permission.ACCESS_NETWORK_STATE");
            String label = (b.otherServiceName == null || b.otherServiceName.trim().isEmpty())
                    ? "Custom Service" : b.otherServiceName.trim();
            project.components.add(new ZxComponentSpec("CustomService", "customSvc",
                    "Auto: " + label + " HTTP helper", "#A485FF"));
        }

        // Auto-wire Ads component & AD_ID permission
        if (b.adsEnabled && b.adsProvider != null && !ZxBackendSpec.ADS_NONE.equals(b.adsProvider)) {
            ensurePermission(project, "android.permission.ACCESS_NETWORK_STATE");
            ensurePermission(project, "com.google.android.gms.permission.AD_ID");
            project.components.add(new ZxComponentSpec("AdsSDK", "ads",
                    "Auto: " + b.adsProvider + (b.adsTestMode ? " (Test Mode)" : " (Live)") + " Banner/Interstitial/Rewarded", "#FFD740"));
        }

        // Auto-wire Material 3 component
        if (b.material3Enabled) {
            project.components.add(new ZxComponentSpec("Material3", "material3",
                    "Auto: Material Components 1.12.0 & modern styles", "#A485FF"));
        }
    }

    private static void ensurePermission(ZxProject project, String perm) {
        if (!project.permissions.contains(perm)) {
            project.permissions.add(perm);
        }
    }

    /** Returns a user-facing summary of everything auto-injected for the current backend config. */
    public static BackendSummary describe(ZxProject project) {
        BackendSummary s = new BackendSummary();
        ZxBackendSpec b = (project != null && project.backend != null) ? project.backend : new ZxBackendSpec();
        s.backendType = b.type != null ? b.type : ZxBackendSpec.TYPE_NONE;

        s.helperFiles.add("ZxUiHelper.java");
        s.autoPermissions.add("INTERNET");

        if (!ZxBackendSpec.TYPE_NONE.equals(b.type)) {
            s.autoComponents.add("prefs");
        }

        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            s.helperFiles.add("ZxFirebaseHelper.java");
            s.autoPermissions.add("ACCESS_NETWORK_STATE");
            if (b.firebaseAuth) {
                s.autoComponents.add("fAuth");
                s.autoGradleDeps.add("com.google.firebase:firebase-auth");
            }
            if (b.firebaseRealtimeDb) {
                s.autoComponents.add("fDb");
                s.autoGradleDeps.add("com.google.firebase:firebase-database");
            }
            if (b.firebaseFirestore) {
                s.autoComponents.add("fStore");
                s.autoGradleDeps.add("com.google.firebase:firebase-firestore");
            }
            if (b.firebaseStorage) {
                s.autoComponents.add("fStorage");
                s.autoGradleDeps.add("com.google.firebase:firebase-storage");
            }
            if (b.firebasePush) {
                s.autoPermissions.add("POST_NOTIFICATIONS");
                s.autoComponents.add("fcm");
                s.autoGradleDeps.add("com.google.firebase:firebase-messaging");
            }
            s.summaryLine = "Firebase auto-wires Auth, DB, SharedPrefs & Login→Home flow";
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            s.helperFiles.add("ZxSupabaseHelper.java");
            s.autoPermissions.add("ACCESS_NETWORK_STATE");
            s.autoComponents.add("sb");
            if (b.supabaseAuth) s.autoComponents.add("sbAuth");
            if (b.supabaseDatabase) s.autoComponents.add("sbDb");
            if (b.supabaseStorage) s.autoComponents.add("sbStorage");
            s.autoGradleDeps.add("com.squareup.okhttp3:okhttp:4.12.0");
            s.autoGradleDeps.add("com.google.code.gson:gson:2.11.0");
            s.summaryLine = "Supabase auto-wires Auth, DB, SharedPrefs & Login→Home flow";
        } else if (ZxBackendSpec.TYPE_REST.equals(b.type)) {
            s.helperFiles.add("ZxApiHelper.java");
            s.autoPermissions.add("ACCESS_NETWORK_STATE");
            s.autoComponents.add("api");
            s.autoGradleDeps.add("com.squareup.okhttp3:okhttp:4.12.0");
            s.autoGradleDeps.add("com.google.code.gson:gson:2.11.0");
            s.summaryLine = "REST API auto-wires GET / POST / PUT / DELETE client";
        } else if (ZxBackendSpec.TYPE_OTHER.equals(b.type)) {
            s.helperFiles.add("ZxServiceHelper.java");
            s.autoPermissions.add("ACCESS_NETWORK_STATE");
            s.autoComponents.add("customSvc");
            s.autoGradleDeps.add("com.squareup.okhttp3:okhttp:4.12.0");
            s.summaryLine = "Custom Service auto-wires base URL HTTP helper";
        } else {
            s.summaryLine = "Local offline mode — ZxUiHelper includes dialogs, prefs & local auth";
        }

        if (b.adsEnabled && b.adsProvider != null && !ZxBackendSpec.ADS_NONE.equals(b.adsProvider)) {
            s.helperFiles.add("ZxAdsHelper.java");
            s.autoPermissions.add("AD_ID");
            s.autoComponents.add("ads(" + b.adsProvider + ")");
            if (ZxBackendSpec.ADS_ADMOB.equals(b.adsProvider)) s.autoGradleDeps.add("com.google.android.gms:play-services-ads:23.6.0");
            else if (ZxBackendSpec.ADS_UNITY.equals(b.adsProvider)) s.autoGradleDeps.add("com.unity3d.ads:unity-ads:4.12.5");
            else if (ZxBackendSpec.ADS_APPLOVIN.equals(b.adsProvider)) s.autoGradleDeps.add("com.applovin:applovin-sdk:13.0.1");
        }
        if (b.material3Enabled) {
            s.autoComponents.add("material3");
            s.autoGradleDeps.add("com.google.android.material:material:1.12.0");
        }
        return s;
    }

    /**
     * Generates ZxUiHelper.java (always) plus the active backend helper class into javaDir,
     * and safely copies google-services.json when configured for Firebase.
     */
    public static List<String> generateHelpers(ZxProject project, String pkg, File javaDir, File appDir, File assetsDir) throws Exception {
        List<String> created = new ArrayList<>();
        if (project == null || javaDir == null) return created;
        if (!javaDir.exists()) javaDir.mkdirs();

        ensurePermissionsAndComponents(project);
        ZxBackendSpec b = project.backend;

        // 1. Always emit ZxUiHelper.java (dialogs, connection check, activity delay switch, auth router, HTTP, prefs)
        File uiHelper = new File(javaDir, "ZxUiHelper.java");
        writeText(uiHelper, buildUiHelperJava(pkg, project));
        created.add("ZxUiHelper.java");

        // 2. Emit backend-specific helper class (also auto-emits if FB_*/SB_* blocks exist!)
        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type) || projectUsesBlockPrefix(project, "FB_")) {
            copySafeFirebaseJson(b, appDir, assetsDir);
            writeText(new File(javaDir, "ZxFirebaseHelper.java"), buildFirebaseHelperJava(pkg, b));
            created.add("ZxFirebaseHelper.java");
        }
        if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type) || projectUsesBlockPrefix(project, "SB_")) {
            writeText(new File(javaDir, "ZxSupabaseHelper.java"), buildSupabaseHelperJava(pkg, b));
            created.add("ZxSupabaseHelper.java");
        }
        if (ZxBackendSpec.TYPE_REST.equals(b.type)) {
            writeText(new File(javaDir, "ZxApiHelper.java"), buildApiHelperJava(pkg, b));
            created.add("ZxApiHelper.java");
        } else if (ZxBackendSpec.TYPE_OTHER.equals(b.type)) {
            writeText(new File(javaDir, "ZxServiceHelper.java"), buildOtherServiceHelperJava(pkg, b));
            created.add("ZxServiceHelper.java");
        }
        if (b.adsEnabled && b.adsProvider != null && !ZxBackendSpec.ADS_NONE.equals(b.adsProvider)) {
            writeText(new File(javaDir, "ZxAdsHelper.java"), buildAdsHelperJava(pkg, b));
            created.add("ZxAdsHelper.java");
        }
        return created;
    }

    private static boolean projectUsesBlockPrefix(ZxProject project, String prefix) {
        if (project == null || project.activities == null || prefix == null) return false;
        for (com.zxdesigner.model.ZxActivitySpec a : project.activities) {
            if (a == null || a.eventLogic == null) continue;
            for (com.zxdesigner.model.ZxEventLogic ev : a.eventLogic) {
                if (ev == null || ev.blocks == null) continue;
                for (com.zxdesigner.model.ZxLogicBlock blk : ev.blocks) {
                    if (blk != null && blk.enabled && blk.opcode != null && blk.opcode.startsWith(prefix)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void copySafeFirebaseJson(ZxBackendSpec b, File appDir, File assetsDir) {
        if (b == null || b.firebaseJsonPath == null || b.firebaseJsonPath.trim().isEmpty()) return;
        File src = new File(b.firebaseJsonPath);
        if (!src.exists() || !src.isFile() || src.length() > 1024 * 1024) return;
        try {
            byte[] data = readAllBytes(src);
            String text = new String(data, StandardCharsets.UTF_8);
            // Hard security gate: NEVER copy Firebase Admin private key / service_account JSON into an APK!
            if (text.contains("private_key") || text.contains("service_account")) {
                return;
            }
            if (assetsDir != null) {
                if (!assetsDir.exists()) assetsDir.mkdirs();
                writeBytes(new File(assetsDir, "google-services.json"), data);
            }
            if (appDir != null) {
                if (!appDir.exists()) appDir.mkdirs();
                writeBytes(new File(appDir, "google-services.json"), data);
            }
        } catch (Exception ignored) {}
    }

    /** Returns real Gradle dependency lines for app/build.gradle (for Android Studio & GitHub Actions). */
    public static String buildGradleDependencies(ZxProject project) {
        if (project == null || project.backend == null) return "";
        ZxBackendSpec b = project.backend;
        StringBuilder sb = new StringBuilder();
        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            sb.append("    // Auto-added by ZX Designer Backend Manager (Firebase)\n");
            sb.append("    implementation platform('com.google.firebase:firebase-bom:33.7.0')\n");
            if (b.firebaseAuth) sb.append("    implementation 'com.google.firebase:firebase-auth'\n");
            if (b.firebaseRealtimeDb) sb.append("    implementation 'com.google.firebase:firebase-database'\n");
            if (b.firebaseFirestore) sb.append("    implementation 'com.google.firebase:firebase-firestore'\n");
            if (b.firebaseStorage) sb.append("    implementation 'com.google.firebase:firebase-storage'\n");
            if (b.firebasePush) sb.append("    implementation 'com.google.firebase:firebase-messaging'\n");
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            sb.append("    // Auto-added by ZX Designer Backend Manager (Supabase REST client)\n");
            sb.append("    implementation 'com.squareup.okhttp3:okhttp:4.12.0'\n");
            sb.append("    implementation 'com.google.code.gson:gson:2.11.0'\n");
        } else if (ZxBackendSpec.TYPE_REST.equals(b.type) || ZxBackendSpec.TYPE_OTHER.equals(b.type)) {
            sb.append("    // Auto-added by ZX Designer Backend Manager (HTTP client)\n");
            sb.append("    implementation 'com.squareup.okhttp3:okhttp:4.12.0'\n");
            sb.append("    implementation 'com.google.code.gson:gson:2.11.0'\n");
        }
        if (b.adsEnabled && b.adsProvider != null && !ZxBackendSpec.ADS_NONE.equals(b.adsProvider)) {
            sb.append("    // Auto-added by ZX Designer Ads Manager (" + b.adsProvider + ")\n");
            if (ZxBackendSpec.ADS_ADMOB.equals(b.adsProvider)) {
                sb.append("    implementation 'com.google.android.gms:play-services-ads:23.6.0'\n");
            } else if (ZxBackendSpec.ADS_UNITY.equals(b.adsProvider)) {
                sb.append("    implementation 'com.unity3d.ads:unity-ads:4.12.5'\n");
            } else if (ZxBackendSpec.ADS_APPLOVIN.equals(b.adsProvider)) {
                sb.append("    implementation 'com.applovin:applovin-sdk:13.0.1'\n");
            }
        }
        if (b.material3Enabled) {
            sb.append("    // Auto-added by ZX Designer Material 3 component\n");
            sb.append("    implementation 'com.google.android.material:material:1.12.0'\n");
        }
        return sb.toString();
    }

    private static String buildUiHelperJava(String pkg, ZxProject project) {
        ZxBackendSpec b = project.backend != null ? project.backend : new ZxBackendSpec();
        String primary = safeHex(project.globalTheme != null ? project.globalTheme.primaryColor : "#00FF87", "#00FF87");
        String card = safeHex(project.globalTheme != null ? project.globalTheme.cardColor : "#121821", "#121821");

        String loginRoute;
        String signUpRoute;
        String logoutRoute;
        String resetRoute;

        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            loginRoute = "ZxFirebaseHelper.login(act, e, p, cb);";
            signUpRoute = "ZxFirebaseHelper.signUp(act, n, e, p, cb);";
            logoutRoute = "ZxFirebaseHelper.logout(ctx);";
            resetRoute = "ZxFirebaseHelper.resetPassword(act, e, cb);";
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            loginRoute = "ZxSupabaseHelper.signIn(act, e, p, cb);";
            signUpRoute = "ZxSupabaseHelper.signUp(act, n, e, p, cb);";
            logoutRoute = "ZxSupabaseHelper.signOut(ctx);";
            resetRoute = "ZxSupabaseHelper.resetPassword(act, e, cb);";
        } else {
            loginRoute = "localLogin(act, e, p, cb);";
            signUpRoute = "localSignUp(act, n, e, p, cb);";
            logoutRoute = "localLogout(ctx);";
            resetRoute = "if (cb != null) cb.onResult(true, \"Reset link simulated for \" + e);";
        }

        return "package " + pkg + ";\n\n"
                + "import android.app.Activity;\n"
                + "import android.app.Dialog;\n"
                + "import android.content.ClipData;\n"
                + "import android.content.ClipboardManager;\n"
                + "import android.content.Context;\n"
                + "import android.content.Intent;\n"
                + "import android.content.SharedPreferences;\n"
                + "import android.graphics.Color;\n"
                + "import android.graphics.Typeface;\n"
                + "import android.graphics.drawable.ColorDrawable;\n"
                + "import android.graphics.drawable.GradientDrawable;\n"
                + "import android.net.ConnectivityManager;\n"
                + "import android.net.NetworkInfo;\n"
                + "import android.os.Handler;\n"
                + "import android.os.Looper;\n"
                + "import android.os.Vibrator;\n"
                + "import android.view.Gravity;\n"
                + "import android.view.View;\n"
                + "import android.view.ViewGroup;\n"
                + "import android.view.Window;\n"
                + "import android.widget.LinearLayout;\n"
                + "import android.widget.TextView;\n"
                + "import android.widget.Toast;\n"
                + "import java.io.BufferedReader;\n"
                + "import java.io.InputStream;\n"
                + "import java.io.InputStreamReader;\n"
                + "import java.io.OutputStream;\n"
                + "import java.net.HttpURLConnection;\n"
                + "import java.net.URL;\n"
                + "import org.json.JSONObject;\n\n"
                + "/** Auto-generated by ZX Designer v2.8 — Dark-Neon UI, Navigation, Auth, Storage & Network Helpers. */\n"
                + "public final class ZxUiHelper {\n"
                + "    private static final String ACCENT = \"" + primary + "\";\n"
                + "    private static final String CARD_BG = \"" + card + "\";\n"
                + "    private static final String PREF_NAME = \"zx_app_prefs\";\n"
                + "    private static final String AUTH_PREF = \"zx_local_auth\";\n\n"
                + "    public interface ResultCallback {\n"
                + "        void onResult(boolean ok, String message);\n"
                + "    }\n\n"
                + "    private ZxUiHelper() {}\n\n"
                + "    private static int dp(Context ctx, float v) {\n"
                + "        return Math.round(v * ctx.getResources().getDisplayMetrics().density);\n"
                + "    }\n\n"
                + "    public static void toast(Context ctx, String msg) {\n"
                + "        if (ctx != null) Toast.makeText(ctx, msg == null ? \"\" : msg, Toast.LENGTH_SHORT).show();\n"
                + "    }\n\n"
                + "    public static void toastLong(Context ctx, String msg) {\n"
                + "        if (ctx != null) Toast.makeText(ctx, msg == null ? \"\" : msg, Toast.LENGTH_LONG).show();\n"
                + "    }\n\n"
                + "    public static boolean isConnected(Context ctx) {\n"
                + "        try {\n"
                + "            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);\n"
                + "            if (cm == null) return false;\n"
                + "            NetworkInfo ni = cm.getActiveNetworkInfo();\n"
                + "            return ni != null && ni.isConnected();\n"
                + "        } catch (Exception e) {\n"
                + "            return false;\n"
                + "        }\n"
                + "    }\n\n"
                + "    public static void showConnectionToast(Context ctx) {\n"
                + "        toast(ctx, isConnected(ctx) ? \"Internet Connected\" : \"No Internet Connection\");\n"
                + "    }\n\n"
                + "    public static void switchActivity(Activity act, String className) {\n"
                + "        if (act == null || className == null) return;\n"
                + "        String clean = className.replaceAll(\"[^a-zA-Z0-9_]\", \"\");\n"
                + "        if (clean.isEmpty()) return;\n"
                + "        if (Character.isDigit(clean.charAt(0))) clean = \"Screen\" + clean;\n"
                + "        clean = Character.toUpperCase(clean.charAt(0)) + clean.substring(1);\n"
                + "        try {\n"
                + "            Class<?> cls = Class.forName(act.getPackageName() + \".\" + clean);\n"
                + "            act.startActivity(new Intent(act, cls));\n"
                + "        } catch (Exception e) {\n"
                + "            toast(act, \"Screen not found: \" + clean);\n"
                + "        }\n"
                + "    }\n\n"
                + "    public static void switchActivityWithDelay(final Activity act, final String className, long delayMs) {\n"
                + "        long safeMs = delayMs < 0 ? 0 : delayMs;\n"
                + "        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {\n"
                + "            @Override public void run() {\n"
                + "                if (act != null && !act.isFinishing()) {\n"
                + "                    switchActivity(act, className);\n"
                + "                }\n"
                + "            }\n"
                + "        }, safeMs);\n"
                + "    }\n\n"
                + "    public static void finishAll(Activity act) {\n"
                + "        if (act != null) act.finishAffinity();\n"
                + "    }\n\n"
                + "    /** Styled dark-neon Material-look Dialog Box (no ugly default system popup). */\n"
                + "    public static void showDialog(final Activity act, String title, String message, String okText, final Runnable onOk) {\n"
                + "        showConfirmDialog(act, title, message, okText == null || okText.isEmpty() ? \"OK\" : okText, null, onOk, null);\n"
                + "    }\n\n"
                + "    public static void showConfirmDialog(final Activity act, String title, String message,\n"
                + "            String okText, String cancelText, final Runnable onOk, final Runnable onCancel) {\n"
                + "        if (act == null || act.isFinishing()) return;\n"
                + "        final Dialog d = new Dialog(act);\n"
                + "        d.requestWindowFeature(Window.FEATURE_NO_TITLE);\n"
                + "        LinearLayout card = new LinearLayout(act);\n"
                + "        card.setOrientation(LinearLayout.VERTICAL);\n"
                + "        int pad = dp(act, 20);\n"
                + "        card.setPadding(pad, pad, pad, pad);\n"
                + "        GradientDrawable bg = new GradientDrawable();\n"
                + "        bg.setColor(Color.parseColor(CARD_BG));\n"
                + "        bg.setCornerRadius(dp(act, 20));\n"
                + "        bg.setStroke(dp(act, 1), Color.parseColor(ACCENT));\n"
                + "        card.setBackground(bg);\n\n"
                + "        TextView badge = new TextView(act);\n"
                + "        badge.setText(\"●  \" + (title == null || title.isEmpty() ? \"Notice\" : title));\n"
                + "        badge.setTextColor(Color.WHITE);\n"
                + "        badge.setTextSize(17f);\n"
                + "        badge.setTypeface(Typeface.DEFAULT_BOLD);\n"
                + "        card.addView(badge);\n\n"
                + "        TextView body = new TextView(act);\n"
                + "        body.setText(message == null ? \"\" : message);\n"
                + "        body.setTextColor(Color.parseColor(\"#B6C2D2\"));\n"
                + "        body.setTextSize(14f);\n"
                + "        body.setPadding(0, dp(act, 10), 0, dp(act, 18));\n"
                + "        card.addView(body);\n\n"
                + "        LinearLayout row = new LinearLayout(act);\n"
                + "        row.setOrientation(LinearLayout.HORIZONTAL);\n"
                + "        row.setGravity(Gravity.END);\n"
                + "        if (cancelText != null && !cancelText.isEmpty()) {\n"
                + "            TextView cancel = new TextView(act);\n"
                + "            cancel.setText(cancelText);\n"
                + "            cancel.setTextColor(Color.parseColor(\"#B6C2D2\"));\n"
                + "            cancel.setTextSize(14f);\n"
                + "            cancel.setTypeface(Typeface.DEFAULT_BOLD);\n"
                + "            cancel.setGravity(Gravity.CENTER);\n"
                + "            cancel.setPadding(dp(act, 18), dp(act, 11), dp(act, 18), dp(act, 11));\n"
                + "            GradientDrawable cBg = new GradientDrawable();\n"
                + "            cBg.setColor(Color.parseColor(\"#1B2330\"));\n"
                + "            cBg.setCornerRadius(dp(act, 12));\n"
                + "            cBg.setStroke(dp(act, 1), Color.parseColor(\"#303C4E\"));\n"
                + "            cancel.setBackground(cBg);\n"
                + "            cancel.setOnClickListener(new View.OnClickListener() {\n"
                + "                @Override public void onClick(View v) { d.dismiss(); if (onCancel != null) onCancel.run(); }\n"
                + "            });\n"
                + "            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);\n"
                + "            clp.rightMargin = dp(act, 10);\n"
                + "            row.addView(cancel, clp);\n"
                + "        }\n"
                + "        TextView ok = new TextView(act);\n"
                + "        ok.setText(okText == null || okText.isEmpty() ? \"OK\" : okText);\n"
                + "        ok.setTextColor(Color.parseColor(\"#03150C\"));\n"
                + "        ok.setTextSize(14f);\n"
                + "        ok.setTypeface(Typeface.DEFAULT_BOLD);\n"
                + "        ok.setGravity(Gravity.CENTER);\n"
                + "        ok.setPadding(dp(act, 22), dp(act, 11), dp(act, 22), dp(act, 11));\n"
                + "        GradientDrawable oBg = new GradientDrawable();\n"
                + "        oBg.setColor(Color.parseColor(ACCENT));\n"
                + "        oBg.setCornerRadius(dp(act, 12));\n"
                + "        ok.setBackground(oBg);\n"
                + "        ok.setOnClickListener(new View.OnClickListener() {\n"
                + "            @Override public void onClick(View v) { d.dismiss(); if (onOk != null) onOk.run(); }\n"
                + "        });\n"
                + "        row.addView(ok);\n"
                + "        card.addView(row);\n\n"
                + "        d.setContentView(card);\n"
                + "        if (d.getWindow() != null) {\n"
                + "            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));\n"
                + "            int w = Math.min(act.getResources().getDisplayMetrics().widthPixels - dp(act, 40), dp(act, 380));\n"
                + "            d.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);\n"
                + "        }\n"
                + "        d.show();\n"
                + "    }\n\n"
                + "    public static void copyText(Context ctx, String text) {\n"
                + "        try {\n"
                + "            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);\n"
                + "            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(\"ZX\", text == null ? \"\" : text));\n"
                + "            toast(ctx, \"Copied!\");\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    public static void vibrate(Context ctx, long ms) {\n"
                + "        try {\n"
                + "            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);\n"
                + "            if (v != null && v.hasVibrator()) v.vibrate(Math.max(20L, Math.min(1000L, ms)));\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    public static void savePref(Context ctx, String key, String value) {\n"
                + "        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putString(key, value).apply();\n"
                + "    }\n\n"
                + "    public static String readPref(Context ctx, String key, String defValue) {\n"
                + "        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(key, defValue);\n"
                + "    }\n\n"
                + "    public static void removePref(Context ctx, String key) {\n"
                + "        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().remove(key).apply();\n"
                + "    }\n\n"
                + "    public static void clearPrefs(Context ctx) {\n"
                + "        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply();\n"
                + "    }\n\n"
                + "    /** Auto-routed Login logic (uses active backend: " + b.displayLabel() + "). */\n"
                + "    public static void login(final Activity act, String email, String password, final ResultCallback cb) {\n"
                + "        final String e = email == null ? \"\" : email.trim();\n"
                + "        final String p = password == null ? \"\" : password;\n"
                + "        if (e.isEmpty() || !e.contains(\"@\")) {\n"
                + "            if (cb != null) cb.onResult(false, \"Enter a valid email address.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        if (p.length() < 6) {\n"
                + "            if (cb != null) cb.onResult(false, \"Password must be at least 6 characters.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        " + loginRoute + "\n"
                + "    }\n\n"
                + "    /** Auto-routed Sign Up logic (uses active backend: " + b.displayLabel() + "). */\n"
                + "    public static void signUp(final Activity act, String name, String email, String password, final ResultCallback cb) {\n"
                + "        final String n = name == null ? \"\" : name.trim();\n"
                + "        final String e = email == null ? \"\" : email.trim();\n"
                + "        final String p = password == null ? \"\" : password;\n"
                + "        if (e.isEmpty() || !e.contains(\"@\")) {\n"
                + "            if (cb != null) cb.onResult(false, \"Enter a valid email address.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        if (p.length() < 6) {\n"
                + "            if (cb != null) cb.onResult(false, \"Password must be at least 6 characters.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        " + signUpRoute + "\n"
                + "    }\n\n"
                + "    public static void logout(Context ctx) {\n"
                + "        " + logoutRoute + "\n"
                + "    }\n\n"
                + "    public static void resetPassword(final Activity act, String email, final ResultCallback cb) {\n"
                + "        final String e = email == null ? \"\" : email.trim();\n"
                + "        if (e.isEmpty() || !e.contains(\"@\")) {\n"
                + "            if (cb != null) cb.onResult(false, \"Enter a valid email address.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        " + resetRoute + "\n"
                + "    }\n\n"
                + "    private static void localLogin(Activity act, String email, String pass, ResultCallback cb) {\n"
                + "        SharedPreferences sp = act.getSharedPreferences(AUTH_PREF, Context.MODE_PRIVATE);\n"
                + "        String savedPass = sp.getString(\"user_\" + email.toLowerCase(), null);\n"
                + "        if (savedPass != null && savedPass.equals(pass)) {\n"
                + "            sp.edit().putString(\"active_email\", email).apply();\n"
                + "            if (cb != null) cb.onResult(true, \"Welcome back, \" + email);\n"
                + "        } else {\n"
                + "            if (cb != null) cb.onResult(false, \"Invalid email or password (local mode).\");\n"
                + "        }\n"
                + "    }\n\n"
                + "    private static void localSignUp(Activity act, String name, String email, String pass, ResultCallback cb) {\n"
                + "        SharedPreferences sp = act.getSharedPreferences(AUTH_PREF, Context.MODE_PRIVATE);\n"
                + "        sp.edit().putString(\"user_\" + email.toLowerCase(), pass)\n"
                + "                .putString(\"name_\" + email.toLowerCase(), name)\n"
                + "                .putString(\"active_email\", email).apply();\n"
                + "        if (cb != null) cb.onResult(true, \"Account created for \" + email);\n"
                + "    }\n\n"
                + "    private static void localLogout(Context ctx) {\n"
                + "        ctx.getSharedPreferences(AUTH_PREF, Context.MODE_PRIVATE).edit().remove(\"active_email\").apply();\n"
                + "    }\n\n"
                + "    public static void httpRequest(final Activity act, final String method, final String urlStr,\n"
                + "            final String jsonBody, final String authHeader, final String authValue, final ResultCallback cb) {\n"
                + "        new Thread(new Runnable() {\n"
                + "            @Override public void run() {\n"
                + "                HttpURLConnection c = null;\n"
                + "                try {\n"
                + "                    c = (HttpURLConnection) new URL(urlStr).openConnection();\n"
                + "                    c.setRequestMethod(method);\n"
                + "                    c.setConnectTimeout(10000);\n"
                + "                    c.setReadTimeout(12000);\n"
                + "                    if (authHeader != null && !authHeader.isEmpty() && authValue != null && !authValue.isEmpty()) {\n"
                + "                        c.setRequestProperty(authHeader, authValue);\n"
                + "                    }\n"
                + "                    if (jsonBody != null && !jsonBody.isEmpty() && (\"POST\".equals(method) || \"PUT\".equals(method) || \"PATCH\".equals(method))) {\n"
                + "                        c.setDoOutput(true);\n"
                + "                        c.setRequestProperty(\"Content-Type\", \"application/json\");\n"
                + "                        OutputStream os = c.getOutputStream();\n"
                + "                        os.write(jsonBody.getBytes(\"UTF-8\"));\n"
                + "                        os.close();\n"
                + "                    }\n"
                + "                    final int code = c.getResponseCode();\n"
                + "                    InputStream is = code >= 200 && code < 400 ? c.getInputStream() : c.getErrorStream();\n"
                + "                    final StringBuilder sb = new StringBuilder();\n"
                + "                    if (is != null) {\n"
                + "                        BufferedReader br = new BufferedReader(new InputStreamReader(is, \"UTF-8\"));\n"
                + "                        String line;\n"
                + "                        while ((line = br.readLine()) != null) sb.append(line);\n"
                + "                        br.close();\n"
                + "                    }\n"
                + "                    final String body = sb.toString();\n"
                + "                    final boolean ok = code >= 200 && code < 300;\n"
                + "                    new Handler(Looper.getMainLooper()).post(new Runnable() {\n"
                + "                        @Override public void run() { if (cb != null) cb.onResult(ok, body.isEmpty() ? \"HTTP \" + code : body); }\n"
                + "                    });\n"
                + "                } catch (final Exception ex) {\n"
                + "                    new Handler(Looper.getMainLooper()).post(new Runnable() {\n"
                + "                        @Override public void run() { if (cb != null) cb.onResult(false, \"Network error: \" + ex.getMessage()); }\n"
                + "                    });\n"
                + "                } finally {\n"
                + "                    if (c != null) c.disconnect();\n"
                + "                }\n"
                + "            }\n"
                + "        }).start();\n"
                + "    }\n\n"
                + "    public static String parseJsonField(String json, String key) {\n"
                + "        try {\n"
                + "            if (json == null || key == null) return \"\";\n"
                + "            return new JSONObject(json).optString(key, \"\");\n"
                + "        } catch (Exception e) {\n"
                + "            return \"\";\n"
                + "        }\n"
                + "    }\n\n"
                + "    private static View findView(java.util.Map<String, View> map, String key) {\n"
                + "        if (map == null || key == null) return null;\n"
                + "        View v = map.get(key.trim());\n"
                + "        if (v != null) return v;\n"
                + "        return map.get(key.trim().toLowerCase());\n"
                + "    }\n\n"
                + "    public static void setText(java.util.Map<String, View> map, String key, String text) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v instanceof TextView) ((TextView) v).setText(text == null ? \"\" : text);\n"
                + "    }\n\n"
                + "    public static void setTextColor(java.util.Map<String, View> map, String key, String hex) {\n"
                + "        try {\n"
                + "            View v = findView(map, key);\n"
                + "            if (v instanceof TextView) ((TextView) v).setTextColor(Color.parseColor(hex));\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    public static void setBgColor(java.util.Map<String, View> map, String key, String hex) {\n"
                + "        try {\n"
                + "            View v = findView(map, key);\n"
                + "            if (v != null) v.setBackgroundColor(Color.parseColor(hex));\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    public static void setVisibility(java.util.Map<String, View> map, String key, String mode) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v == null) return;\n"
                + "        if (\"GONE\".equalsIgnoreCase(mode)) v.setVisibility(View.GONE);\n"
                + "        else if (\"INVISIBLE\".equalsIgnoreCase(mode)) v.setVisibility(View.INVISIBLE);\n"
                + "        else v.setVisibility(View.VISIBLE);\n"
                + "    }\n\n"
                + "    public static void setProgress(java.util.Map<String, View> map, String key, int value) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v instanceof android.widget.ProgressBar) ((android.widget.ProgressBar) v).setProgress(value);\n"
                + "    }\n\n"
                + "    public static void setChecked(java.util.Map<String, View> map, String key, boolean checked) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v instanceof android.widget.CompoundButton) ((android.widget.CompoundButton) v).setChecked(checked);\n"
                + "    }\n\n"
                + "    public static void setAlpha(java.util.Map<String, View> map, String key, float alpha) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v != null) v.setAlpha(Math.max(0f, Math.min(1f, alpha)));\n"
                + "    }\n\n"
                + "    public static void animatePulse(java.util.Map<String, View> map, String key) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v == null) return;\n"
                + "        android.view.animation.ScaleAnimation sa = new android.view.animation.ScaleAnimation(\n"
                + "                1f, 1.08f, 1f, 1.08f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f,\n"
                + "                android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f);\n"
                + "        sa.setDuration(180);\n"
                + "        sa.setRepeatCount(1);\n"
                + "        sa.setRepeatMode(android.view.animation.Animation.REVERSE);\n"
                + "        v.startAnimation(sa);\n"
                + "    }\n\n"
                + "    public static void animateFadeIn(java.util.Map<String, View> map, String key, long ms) {\n"
                + "        View v = findView(map, key);\n"
                + "        if (v == null) return;\n"
                + "        android.view.animation.AlphaAnimation aa = new android.view.animation.AlphaAnimation(0f, 1f);\n"
                + "        aa.setDuration(Math.max(150L, ms));\n"
                + "        v.startAnimation(aa);\n"
                + "    }\n\n"
                + "    /** Smart input lookup: reads text from the matching EditText (email/password/name) or fallback. */\n"
                + "    public static String findInputText(java.util.Map<String, View> map, String keyword, String fallback) {\n"
                + "        if (map == null || keyword == null) return fallback == null ? \"\" : fallback;\n"
                + "        String kw = keyword.toLowerCase();\n"
                + "        for (java.util.Map.Entry<String, View> e : map.entrySet()) {\n"
                + "            if (!(e.getValue() instanceof android.widget.EditText)) continue;\n"
                + "            android.widget.EditText et = (android.widget.EditText) e.getValue();\n"
                + "            String k = e.getKey() == null ? \"\" : e.getKey().toLowerCase();\n"
                + "            String h = et.getHint() == null ? \"\" : et.getHint().toString().toLowerCase();\n"
                + "            int it = et.getInputType();\n"
                + "            boolean isPass = (it & 0x00000080) != 0 || (it & 0x00000010) != 0;\n"
                + "            boolean isEmail = (it & 0x00000020) != 0;\n"
                + "            if (k.contains(kw) || h.contains(kw) || (\"password\".equals(kw) && isPass) || (\"email\".equals(kw) && isEmail)) {\n"
                + "                String val = et.getText() == null ? \"\" : et.getText().toString().trim();\n"
                + "                if (!val.isEmpty()) return val;\n"
                + "            }\n"
                + "        }\n"
                + "        return fallback == null ? \"\" : fallback;\n"
                + "    }\n\n"
                + "    public static void saveUserSession(Context ctx, String email, String uid) {\n"
                + "        if (ctx == null) return;\n"
                + "        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()\n"
                + "                .putBoolean(\"zx_logged_in\", true)\n"
                + "                .putString(\"zx_user_email\", email == null ? \"\" : email)\n"
                + "                .putString(\"zx_user_uid\", uid == null ? \"\" : uid)\n"
                + "                .apply();\n"
                + "    }\n\n"
                + "    public static boolean isUserLoggedIn(Context ctx) {\n"
                + "        return ctx != null && ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(\"zx_logged_in\", false);\n"
                + "    }\n\n"
                + "    public static String getSavedEmail(Context ctx) {\n"
                + "        return ctx == null ? \"\" : ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(\"zx_user_email\", \"\");\n"
                + "    }\n"
                + "}\n";
    }

    private static String buildAdsHelperJava(String pkg, ZxBackendSpec b) {
        String provider = b.adsProvider == null ? ZxBackendSpec.ADS_ADMOB : b.adsProvider;
        return "package " + pkg + ";\n\n"
                + "import android.app.Activity;\n"
                + "import android.graphics.Color;\n"
                + "import android.graphics.Typeface;\n"
                + "import android.graphics.drawable.GradientDrawable;\n"
                + "import android.view.Gravity;\n"
                + "import android.view.ViewGroup;\n"
                + "import android.widget.LinearLayout;\n"
                + "import android.widget.TextView;\n\n"
                + "/**\n"
                + " * Auto-generated by ZX Designer v3.0.1-alpha — Ads Helper (" + esc(provider) + ").\n"
                + " * Compiles cleanly on-device with ECJ 4.6.1; Gradle adds official SDK for release builds.\n"
                + " */\n"
                + "public final class ZxAdsHelper {\n"
                + "    public static final String PROVIDER = \"" + esc(provider) + "\";\n"
                + "    public static final String ADMOB_APP_ID = \"" + esc(b.admobAppId) + "\";\n"
                + "    public static final String BANNER_UNIT_ID = \"" + esc(b.admobBannerId) + "\";\n"
                + "    public static final String INTERSTITIAL_UNIT_ID = \"" + esc(b.admobInterstitialId) + "\";\n"
                + "    public static final String REWARDED_UNIT_ID = \"" + esc(b.admobRewardedId) + "\";\n"
                + "    public static final String UNITY_GAME_ID = \"" + esc(b.unityGameId) + "\";\n"
                + "    public static final String APPLOVIN_KEY = \"" + esc(b.applovinSdkKey) + "\";\n"
                + "    public static final boolean TEST_MODE = " + b.adsTestMode + ";\n\n"
                + "    private ZxAdsHelper() {}\n\n"
                + "    public static void init(Activity act) {\n"
                + "        // Gradle/Android Studio builds link the real " + esc(provider) + " SDK automatically.\n"
                + "    }\n\n"
                + "    public static void attachBanner(Activity act, ViewGroup container) {\n"
                + "        if (act == null || container == null) return;\n"
                + "        float d = act.getResources().getDisplayMetrics().density;\n"
                + "        TextView banner = new TextView(act);\n"
                + "        banner.setText(\"AD • \" + PROVIDER + (TEST_MODE ? \" TEST BANNER\" : \" BANNER\"));\n"
                + "        banner.setGravity(Gravity.CENTER);\n"
                + "        banner.setTextColor(Color.parseColor(\"#FFD740\"));\n"
                + "        banner.setTextSize(12f);\n"
                + "        banner.setTypeface(Typeface.DEFAULT_BOLD);\n"
                + "        GradientDrawable bg = new GradientDrawable();\n"
                + "        bg.setColor(Color.parseColor(\"#1B1607\"));\n"
                + "        bg.setCornerRadius(10 * d);\n"
                + "        bg.setStroke((int) d, Color.parseColor(\"#FFD740\"));\n"
                + "        banner.setBackground(bg);\n"
                + "        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (50 * d));\n"
                + "        lp.setMargins(0, (int) (8 * d), 0, (int) (8 * d));\n"
                + "        container.addView(banner, lp);\n"
                + "    }\n\n"
                + "    public static void showInterstitial(Activity act) {\n"
                + "        ZxUiHelper.showDialog(act, PROVIDER + \" Interstitial\",\n"
                + "                TEST_MODE ? \"Test interstitial ad slot ready (\" + INTERSTITIAL_UNIT_ID + \").\" : \"Showing live interstitial ad.\", \"Close\", null);\n"
                + "    }\n\n"
                + "    public static void showRewarded(Activity act, final Runnable onReward) {\n"
                + "        ZxUiHelper.showConfirmDialog(act, PROVIDER + \" Rewarded Ad\",\n"
                + "                TEST_MODE ? \"Simulated rewarded ad — tap Claim Reward to test.\" : \"Watch ad to earn reward.\", \"Claim Reward\", \"Skip\", onReward, null);\n"
                + "    }\n"
                + "}\n";
    }

    private static String buildFirebaseHelperJava(String pkg, ZxBackendSpec b) {
        return "package " + pkg + ";\n\n"
                + "import android.app.Activity;\n"
                + "import android.content.Context;\n"
                + "import android.content.SharedPreferences;\n"
                + "import java.io.BufferedReader;\n"
                + "import java.io.InputStream;\n"
                + "import java.io.InputStreamReader;\n"
                + "import org.json.JSONArray;\n"
                + "import org.json.JSONObject;\n\n"
                + "/**\n"
                + " * Auto-generated by ZX Designer v2.8 — Firebase Client Helper.\n"
                + " * Reads PUBLIC client config from assets/google-services.json (NEVER private keys).\n"
                + " * Works on-device with ECJ 4.6.1 + D8 using pure Android SDK HTTPS.\n"
                + " */\n"
                + "public final class ZxFirebaseHelper {\n"
                + "    private static final String PREF = \"zx_firebase_session\";\n"
                + "    private static String cachedApiKey = \"\";\n"
                + "    private static String cachedDbUrl = \"\";\n"
                + "    private static String cachedProjectId = \"" + esc(b.firebaseProjectId) + "\";\n\n"
                + "    private ZxFirebaseHelper() {}\n\n"
                + "    public static synchronized void init(Context ctx) {\n"
                + "        if (!cachedApiKey.isEmpty()) return;\n"
                + "        try {\n"
                + "            InputStream is = ctx.getAssets().open(\"google-services.json\");\n"
                + "            BufferedReader br = new BufferedReader(new InputStreamReader(is, \"UTF-8\"));\n"
                + "            StringBuilder sb = new StringBuilder();\n"
                + "            String line;\n"
                + "            while ((line = br.readLine()) != null) sb.append(line);\n"
                + "            br.close();\n"
                + "            JSONObject root = new JSONObject(sb.toString());\n"
                + "            JSONObject pi = root.optJSONObject(\"project_info\");\n"
                + "            if (pi != null) {\n"
                + "                cachedProjectId = pi.optString(\"project_id\", cachedProjectId);\n"
                + "                cachedDbUrl = pi.optString(\"firebase_url\", \"\");\n"
                + "            }\n"
                + "            JSONArray clients = root.optJSONArray(\"client\");\n"
                + "            if (clients != null && clients.length() > 0) {\n"
                + "                JSONArray keys = clients.getJSONObject(0).optJSONArray(\"api_key\");\n"
                + "                if (keys != null && keys.length() > 0) {\n"
                + "                    cachedApiKey = keys.getJSONObject(0).optString(\"current_key\", \"\");\n"
                + "                }\n"
                + "            }\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    private static String dbBaseUrl(Context ctx) {\n"
                + "        init(ctx);\n"
                + "        if (!cachedDbUrl.isEmpty()) return cachedDbUrl.endsWith(\"/\") ? cachedDbUrl.substring(0, cachedDbUrl.length() - 1) : cachedDbUrl;\n"
                + "        return cachedProjectId.isEmpty() ? \"\" : \"https://\" + cachedProjectId + \"-default-rtdb.firebaseio.com\";\n"
                + "    }\n\n"
                + "    public static void login(final Activity act, String email, String password, final ZxUiHelper.ResultCallback cb) {\n"
                + "        init(act);\n"
                + "        if (cachedApiKey.isEmpty()) {\n"
                + "            if (cb != null) cb.onResult(false, \"Import google-services.json in Backend Manager first.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        try {\n"
                + "            JSONObject body = new JSONObject();\n"
                + "            body.put(\"email\", email);\n"
                + "            body.put(\"password\", password);\n"
                + "            body.put(\"returnSecureToken\", true);\n"
                + "            String url = \"https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=\" + cachedApiKey;\n"
                + "            ZxUiHelper.httpRequest(act, \"POST\", url, body.toString(), null, null, new ZxUiHelper.ResultCallback() {\n"
                + "                @Override public void onResult(boolean ok, String msg) {\n"
                + "                    if (ok) saveSession(act, msg);\n"
                + "                    if (cb != null) cb.onResult(ok, ok ? \"Signed in successfully!\" : msg);\n"
                + "                }\n"
                + "            });\n"
                + "        } catch (Exception e) { if (cb != null) cb.onResult(false, e.getMessage()); }\n"
                + "    }\n\n"
                + "    public static void signUp(final Activity act, String name, String email, String password, final ZxUiHelper.ResultCallback cb) {\n"
                + "        init(act);\n"
                + "        if (cachedApiKey.isEmpty()) {\n"
                + "            if (cb != null) cb.onResult(false, \"Import google-services.json in Backend Manager first.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        try {\n"
                + "            JSONObject body = new JSONObject();\n"
                + "            body.put(\"email\", email);\n"
                + "            body.put(\"password\", password);\n"
                + "            body.put(\"displayName\", name);\n"
                + "            body.put(\"returnSecureToken\", true);\n"
                + "            String url = \"https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=\" + cachedApiKey;\n"
                + "            ZxUiHelper.httpRequest(act, \"POST\", url, body.toString(), null, null, new ZxUiHelper.ResultCallback() {\n"
                + "                @Override public void onResult(boolean ok, String msg) {\n"
                + "                    if (ok) saveSession(act, msg);\n"
                + "                    if (cb != null) cb.onResult(ok, ok ? \"Account created!\" : msg);\n"
                + "                }\n"
                + "            });\n"
                + "        } catch (Exception e) { if (cb != null) cb.onResult(false, e.getMessage()); }\n"
                + "    }\n\n"
                + "    public static void resetPassword(final Activity act, String email, final ZxUiHelper.ResultCallback cb) {\n"
                + "        init(act);\n"
                + "        if (cachedApiKey.isEmpty()) {\n"
                + "            if (cb != null) cb.onResult(false, \"Import google-services.json first.\");\n"
                + "            return;\n"
                + "        }\n"
                + "        try {\n"
                + "            JSONObject body = new JSONObject();\n"
                + "            body.put(\"requestType\", \"PASSWORD_RESET\");\n"
                + "            body.put(\"email\", email);\n"
                + "            String url = \"https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=\" + cachedApiKey;\n"
                + "            ZxUiHelper.httpRequest(act, \"POST\", url, body.toString(), null, null, cb);\n"
                + "        } catch (Exception e) { if (cb != null) cb.onResult(false, e.getMessage()); }\n"
                + "    }\n\n"
                + "    private static void saveSession(Context ctx, String json) {\n"
                + "        try {\n"
                + "            JSONObject o = new JSONObject(json);\n"
                + "            ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()\n"
                + "                    .putString(\"idToken\", o.optString(\"idToken\", \"\"))\n"
                + "                    .putString(\"uid\", o.optString(\"localId\", \"\"))\n"
                + "                    .putString(\"email\", o.optString(\"email\", \"\"))\n"
                + "                    .apply();\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    public static void logout(Context ctx) {\n"
                + "        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply();\n"
                + "    }\n\n"
                + "    public static String getUid(Context ctx) {\n"
                + "        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(\"uid\", \"\");\n"
                + "    }\n\n"
                + "    public static String getEmail(Context ctx) {\n"
                + "        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(\"email\", \"\");\n"
                + "    }\n\n"
                + "    public static boolean isLoggedIn(Context ctx) {\n"
                + "        return !getUid(ctx).isEmpty();\n"
                + "    }\n\n"
                + "    public static void dbPush(Activity act, String path, String jsonValue, ZxUiHelper.ResultCallback cb) {\n"
                + "        String base = dbBaseUrl(act);\n"
                + "        if (base.isEmpty()) { if (cb != null) cb.onResult(false, \"Firebase DB URL missing\"); return; }\n"
                + "        ZxUiHelper.httpRequest(act, \"POST\", base + \"/\" + path + \".json\", jsonValue, null, null, cb);\n"
                + "    }\n\n"
                + "    public static void dbSet(Activity act, String path, String jsonValue, ZxUiHelper.ResultCallback cb) {\n"
                + "        String base = dbBaseUrl(act);\n"
                + "        if (base.isEmpty()) { if (cb != null) cb.onResult(false, \"Firebase DB URL missing\"); return; }\n"
                + "        ZxUiHelper.httpRequest(act, \"PUT\", base + \"/\" + path + \".json\", jsonValue, null, null, cb);\n"
                + "    }\n\n"
                + "    public static void dbRead(Activity act, String path, ZxUiHelper.ResultCallback cb) {\n"
                + "        String base = dbBaseUrl(act);\n"
                + "        if (base.isEmpty()) { if (cb != null) cb.onResult(false, \"Firebase DB URL missing\"); return; }\n"
                + "        ZxUiHelper.httpRequest(act, \"GET\", base + \"/\" + path + \".json\", null, null, null, cb);\n"
                + "    }\n\n"
                + "    public static void dbDelete(Activity act, String path, ZxUiHelper.ResultCallback cb) {\n"
                + "        String base = dbBaseUrl(act);\n"
                + "        if (base.isEmpty()) { if (cb != null) cb.onResult(false, \"Firebase DB URL missing\"); return; }\n"
                + "        ZxUiHelper.httpRequest(act, \"DELETE\", base + \"/\" + path + \".json\", null, null, null, cb);\n"
                + "    }\n\n"
                + "    public static void firestoreGet(Activity act, String collection, ZxUiHelper.ResultCallback cb) {\n"
                + "        init(act);\n"
                + "        if (cachedProjectId.isEmpty()) { if (cb != null) cb.onResult(false, \"Firebase project_id missing\"); return; }\n"
                + "        String url = \"https://firestore.googleapis.com/v1/projects/\" + cachedProjectId + \"/databases/(default)/documents/\" + collection + \"?key=\" + cachedApiKey;\n"
                + "        ZxUiHelper.httpRequest(act, \"GET\", url, null, null, null, cb);\n"
                + "    }\n"
                + "}\n";
    }

    private static String buildSupabaseHelperJava(String pkg, ZxBackendSpec b) {
        String url = b.supabaseUrl == null ? "" : b.supabaseUrl.trim();
        if (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        // Security gate: never embed service_role key!
        String safeAnon = b.supabaseAnonKey == null ? "" : b.supabaseAnonKey.trim();
        if (safeAnon.toLowerCase().contains("service_role")) safeAnon = "";

        return "package " + pkg + ";\n\n"
                + "import android.app.Activity;\n"
                + "import android.content.Context;\n"
                + "import org.json.JSONObject;\n\n"
                + "/**\n"
                + " * Auto-generated by ZX Designer v2.8 — Supabase Client Helper.\n"
                + " * Uses ONLY the public anon/publishable key (never service_role!).\n"
                + " */\n"
                + "public final class ZxSupabaseHelper {\n"
                + "    public static final String PROJECT_URL = \"" + esc(url) + "\";\n"
                + "    public static final String ANON_KEY = \"" + esc(safeAnon) + "\";\n"
                + "    private static final String PREF = \"zx_supabase_session\";\n\n"
                + "    private ZxSupabaseHelper() {}\n\n"
                + "    private static boolean configured(ZxUiHelper.ResultCallback cb) {\n"
                + "        if (PROJECT_URL.isEmpty() || ANON_KEY.isEmpty()) {\n"
                + "            if (cb != null) cb.onResult(false, \"Configure Supabase URL & anon key in Backend Manager.\");\n"
                + "            return false;\n"
                + "        }\n"
                + "        return true;\n"
                + "    }\n\n"
                + "    public static void signIn(final Activity act, String email, String password, final ZxUiHelper.ResultCallback cb) {\n"
                + "        if (!configured(cb)) return;\n"
                + "        try {\n"
                + "            JSONObject body = new JSONObject();\n"
                + "            body.put(\"email\", email);\n"
                + "            body.put(\"password\", password);\n"
                + "            String ep = PROJECT_URL + \"/auth/v1/token?grant_type=password\";\n"
                + "            ZxUiHelper.httpRequest(act, \"POST\", ep, body.toString(), \"apikey\", ANON_KEY, new ZxUiHelper.ResultCallback() {\n"
                + "                @Override public void onResult(boolean ok, String msg) {\n"
                + "                    if (ok) saveSession(act, msg);\n"
                + "                    if (cb != null) cb.onResult(ok, ok ? \"Signed in with Supabase!\" : msg);\n"
                + "                }\n"
                + "            });\n"
                + "        } catch (Exception e) { if (cb != null) cb.onResult(false, e.getMessage()); }\n"
                + "    }\n\n"
                + "    public static void signUp(final Activity act, String name, String email, String password, final ZxUiHelper.ResultCallback cb) {\n"
                + "        if (!configured(cb)) return;\n"
                + "        try {\n"
                + "            JSONObject body = new JSONObject();\n"
                + "            body.put(\"email\", email);\n"
                + "            body.put(\"password\", password);\n"
                + "            JSONObject data = new JSONObject();\n"
                + "            data.put(\"full_name\", name == null ? \"\" : name);\n"
                + "            body.put(\"data\", data);\n"
                + "            String ep = PROJECT_URL + \"/auth/v1/signup\";\n"
                + "            ZxUiHelper.httpRequest(act, \"POST\", ep, body.toString(), \"apikey\", ANON_KEY, new ZxUiHelper.ResultCallback() {\n"
                + "                @Override public void onResult(boolean ok, String msg) {\n"
                + "                    if (ok) saveSession(act, msg);\n"
                + "                    if (cb != null) cb.onResult(ok, ok ? \"Supabase account created!\" : msg);\n"
                + "                }\n"
                + "            });\n"
                + "        } catch (Exception e) { if (cb != null) cb.onResult(false, e.getMessage()); }\n"
                + "    }\n\n"
                + "    public static void resetPassword(Activity act, String email, ZxUiHelper.ResultCallback cb) {\n"
                + "        if (!configured(cb)) return;\n"
                + "        try {\n"
                + "            JSONObject body = new JSONObject();\n"
                + "            body.put(\"email\", email);\n"
                + "            ZxUiHelper.httpRequest(act, \"POST\", PROJECT_URL + \"/auth/v1/recover\", body.toString(), \"apikey\", ANON_KEY, cb);\n"
                + "        } catch (Exception e) { if (cb != null) cb.onResult(false, e.getMessage()); }\n"
                + "    }\n\n"
                + "    private static void saveSession(Context ctx, String json) {\n"
                + "        try {\n"
                + "            JSONObject o = new JSONObject(json);\n"
                + "            ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()\n"
                + "                    .putString(\"access_token\", o.optString(\"access_token\", \"\"))\n"
                + "                    .apply();\n"
                + "        } catch (Exception ignored) {}\n"
                + "    }\n\n"
                + "    public static void signOut(Context ctx) {\n"
                + "        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply();\n"
                + "    }\n\n"
                + "    public static void select(Activity act, String table, String query, ZxUiHelper.ResultCallback cb) {\n"
                + "        if (!configured(cb)) return;\n"
                + "        String q = (query == null || query.isEmpty()) ? \"select=*\" : query;\n"
                + "        ZxUiHelper.httpRequest(act, \"GET\", PROJECT_URL + \"/rest/v1/\" + table + \"?\" + q, null, \"apikey\", ANON_KEY, cb);\n"
                + "    }\n\n"
                + "    public static void insert(Activity act, String table, String jsonBody, ZxUiHelper.ResultCallback cb) {\n"
                + "        if (!configured(cb)) return;\n"
                + "        ZxUiHelper.httpRequest(act, \"POST\", PROJECT_URL + \"/rest/v1/\" + table, jsonBody, \"apikey\", ANON_KEY, cb);\n"
                + "    }\n\n"
                + "    public static void delete(Activity act, String table, String filterQuery, ZxUiHelper.ResultCallback cb) {\n"
                + "        if (!configured(cb)) return;\n"
                + "        ZxUiHelper.httpRequest(act, \"DELETE\", PROJECT_URL + \"/rest/v1/\" + table + \"?\" + filterQuery, null, \"apikey\", ANON_KEY, cb);\n"
                + "    }\n\n"
                + "    public static String publicStorageUrl(String bucket, String filePath) {\n"
                + "        return PROJECT_URL + \"/storage/v1/object/public/\" + bucket + \"/\" + filePath;\n"
                + "    }\n"
                + "}\n";
    }

    private static String buildApiHelperJava(String pkg, ZxBackendSpec b) {
        String base = b.restBaseUrl == null ? "" : b.restBaseUrl.trim();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String hdr = b.restAuthHeaderName == null ? "Authorization" : b.restAuthHeaderName.trim();
        return "package " + pkg + ";\n\n"
                + "import android.app.Activity;\n\n"
                + "/** Auto-generated by ZX Designer v2.8 — REST API Client Helper. */\n"
                + "public final class ZxApiHelper {\n"
                + "    public static final String BASE_URL = \"" + esc(base) + "\";\n"
                + "    public static final String AUTH_HEADER = \"" + esc(hdr) + "\";\n"
                + "    private ZxApiHelper() {}\n\n"
                + "    private static String fullUrl(String path) {\n"
                + "        if (path == null) return BASE_URL;\n"
                + "        if (path.startsWith(\"http://\") || path.startsWith(\"https://\")) return path;\n"
                + "        return BASE_URL + (path.startsWith(\"/\") ? path : \"/\" + path);\n"
                + "    }\n\n"
                + "    public static void get(Activity act, String path, String token, ZxUiHelper.ResultCallback cb) {\n"
                + "        ZxUiHelper.httpRequest(act, \"GET\", fullUrl(path), null, AUTH_HEADER, token, cb);\n"
                + "    }\n\n"
                + "    public static void post(Activity act, String path, String jsonBody, String token, ZxUiHelper.ResultCallback cb) {\n"
                + "        ZxUiHelper.httpRequest(act, \"POST\", fullUrl(path), jsonBody, AUTH_HEADER, token, cb);\n"
                + "    }\n\n"
                + "    public static void put(Activity act, String path, String jsonBody, String token, ZxUiHelper.ResultCallback cb) {\n"
                + "        ZxUiHelper.httpRequest(act, \"PUT\", fullUrl(path), jsonBody, AUTH_HEADER, token, cb);\n"
                + "    }\n\n"
                + "    public static void delete(Activity act, String path, String token, ZxUiHelper.ResultCallback cb) {\n"
                + "        ZxUiHelper.httpRequest(act, \"DELETE\", fullUrl(path), null, AUTH_HEADER, token, cb);\n"
                + "    }\n"
                + "}\n";
    }

    private static String buildOtherServiceHelperJava(String pkg, ZxBackendSpec b) {
        String name = b.otherServiceName == null ? "CustomService" : b.otherServiceName.trim();
        String ep = b.otherEndpointUrl == null ? "" : b.otherEndpointUrl.trim();
        return "package " + pkg + ";\n\n"
                + "import android.app.Activity;\n\n"
                + "/** Auto-generated by ZX Designer v2.8 — Custom Backend Helper. */\n"
                + "public final class ZxServiceHelper {\n"
                + "    public static final String SERVICE_NAME = \"" + esc(name) + "\";\n"
                + "    public static final String ENDPOINT_URL = \"" + esc(ep) + "\";\n"
                + "    private ZxServiceHelper() {}\n\n"
                + "    public static void get(Activity act, String path, ZxUiHelper.ResultCallback cb) {\n"
                + "        String u = path.startsWith(\"http\") ? path : ENDPOINT_URL + path;\n"
                + "        ZxUiHelper.httpRequest(act, \"GET\", u, null, null, null, cb);\n"
                + "    }\n\n"
                + "    public static void post(Activity act, String path, String json, ZxUiHelper.ResultCallback cb) {\n"
                + "        String u = path.startsWith(\"http\") ? path : ENDPOINT_URL + path;\n"
                + "        ZxUiHelper.httpRequest(act, \"POST\", u, json, null, null, cb);\n"
                + "    }\n"
                + "}\n";
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String safeHex(String hex, String fallback) {
        if (hex == null) return fallback;
        String c = hex.trim();
        if (!c.startsWith("#")) c = "#" + c;
        return c.matches("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{8})$") ? c : fallback;
    }

    private static void writeText(File file, String content) throws Exception {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write(content);
        }
    }

    private static void writeBytes(File file, byte[] bytes) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(bytes);
        }
    }

    private static byte[] readAllBytes(File file) throws Exception {
        byte[] buf = new byte[(int) file.length()];
        try (FileInputStream fis = new FileInputStream(file)) {
            int off = 0;
            while (off < buf.length) {
                int n = fis.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
        }
        return buf;
    }
}
