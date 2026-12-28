package com.zxruntime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
public final class ZxSnippetCatalog {
    private static final List<ZxSnippetEntry> ALL = new ArrayList<ZxSnippetEntry>();
    static {
        ALL.add(new ZxSnippetEntry("Firebase Login Logic", "Firebase", "Sign in with email/password using auto-wired ZxFirebaseHelper.", "import android.app.Activity;\nimport android.widget.Toast;", "ZxFirebaseHelper.login(this, email, password, (ok, msg) -> {\n    if (ok) {\n        ZxUiHelper.showDialog(this, \"Welcome!\", msg, \"Continue\", () -> ZxUiHelper.switchActivity(this, \"HomeActivity\"));\n    } else {\n        ZxUiHelper.showDialog(this, \"Login Failed\", msg, \"Retry\", null);\n    }\n});"));
        ALL.add(new ZxSnippetEntry("Firebase Sign Up Logic", "Firebase", "Create a new Firebase Auth account with validation.", "import android.app.Activity;", "ZxFirebaseHelper.signUp(this, fullName, email, password, (ok, msg) -> {\n    ZxUiHelper.showDialog(this, ok ? \"Account Created\" : \"Sign Up Error\", msg, \"OK\", null);\n});"));
        ALL.add(new ZxSnippetEntry("Firebase RTDB Push", "Firebase", "Push a new JSON node to Firebase Realtime Database.", "import org.json.JSONObject;", "ZxFirebaseHelper.dbPush(this, \"messages\", \"{\\\"text\\\":\\\"Hello ZX!\\\"}\", (ok, res) -> {\n    ZxUiHelper.toast(this, ok ? \"Saved!\" : res);\n});"));
        ALL.add(new ZxSnippetEntry("Firebase RTDB Read", "Firebase", "Read JSON data from Realtime Database path.", "", "ZxFirebaseHelper.dbRead(this, \"users/profile\", (ok, res) -> {\n    ZxUiHelper.showDialog(this, \"Database Data\", res, \"OK\", null);\n});"));
        ALL.add(new ZxSnippetEntry("Firebase Reset Password", "Firebase", "Send password reset email via Identity Toolkit.", "", "ZxFirebaseHelper.resetPassword(this, email, (ok, msg) -> ZxUiHelper.toast(this, msg));"));
        ALL.add(new ZxSnippetEntry("Firebase Firestore GET", "Firebase", "Fetch documents from a Cloud Firestore collection.", "", "ZxFirebaseHelper.firestoreGet(this, \"products\", (ok, res) -> ZxUiHelper.showDialog(this, \"Products\", res, \"OK\", null));"));
        ALL.add(new ZxSnippetEntry("Firebase Logout", "Firebase", "Clear active Firebase session & return to Welcome/Login.", "", "ZxFirebaseHelper.logout(this);\nZxUiHelper.switchActivity(this, \"LoginActivity\");\nfinish();"));
        ALL.add(new ZxSnippetEntry("Supabase Sign In", "Supabase", "Authenticate using GoTrue public anon key.", "", "ZxSupabaseHelper.signIn(this, email, password, (ok, msg) -> {\n    if (ok) ZxUiHelper.switchActivity(this, \"HomeActivity\");\n    else ZxUiHelper.showDialog(this, \"Login Error\", msg, \"OK\", null);\n});"));
        ALL.add(new ZxSnippetEntry("Supabase Sign Up", "Supabase", "Register user in Supabase Auth.", "", "ZxSupabaseHelper.signUp(this, name, email, password, (ok, msg) -> {\n    ZxUiHelper.showDialog(this, ok ? \"Success\" : \"Error\", msg, \"OK\", null);\n});"));
        ALL.add(new ZxSnippetEntry("Supabase Select Rows", "Supabase", "Query rows from Postgres via PostgREST.", "", "ZxSupabaseHelper.select(this, \"products\", \"select=*&limit=20\", (ok, res) -> {\n    ZxUiHelper.showDialog(this, \"Rows\", res, \"OK\", null);\n});"));
        ALL.add(new ZxSnippetEntry("Supabase Insert Row", "Supabase", "Insert a JSON record into a Supabase table.", "", "ZxSupabaseHelper.insert(this, \"notes\", \"{\\\"title\\\":\\\"My Note\\\"}\", (ok, res) -> {\n    ZxUiHelper.toast(this, ok ? \"Inserted!\" : res);\n});"));
        ALL.add(new ZxSnippetEntry("Supabase Delete Row", "Supabase", "Delete matching record by filter query.", "", "ZxSupabaseHelper.delete(this, \"notes\", \"id=eq.1\", (ok, res) -> ZxUiHelper.toast(this, ok ? \"Deleted\" : res));"));
        ALL.add(new ZxSnippetEntry("Supabase Storage Public URL", "Supabase", "Build a public file URL for a Supabase bucket.", "", "String url = ZxSupabaseHelper.publicStorageUrl(\"avatars\", \"user_1.png\");\nZxUiHelper.toast(this, url);"));
        ALL.add(new ZxSnippetEntry("REST API GET Request", "Network", "Fetch JSON from any HTTPS endpoint using ZxUiHelper.", "import java.net.HttpURLConnection;\nimport java.net.URL;", "ZxUiHelper.httpRequest(this, \"GET\", \"https://api.example.com/v1/items\", null, null, null, (ok, res) -> {\n    ZxUiHelper.showDialog(this, ok ? \"API Response\" : \"Error\", res, \"OK\", null);\n});"));
        ALL.add(new ZxSnippetEntry("REST API POST JSON", "Network", "POST JSON payload with Bearer token header.", "import org.json.JSONObject;", "ZxApiHelper.post(this, \"/orders\", \"{\\\"item\\\":\\\"Pro\\\",\\\"qty\\\":1}\", \"Bearer YOUR_TOKEN\", (ok, res) -> {\n    ZxUiHelper.toast(this, ok ? \"Order Created!\" : res);\n});"));
        ALL.add(new ZxSnippetEntry("Check Internet Connection", "Network", "Real ConnectivityManager check before network call.", "import android.net.ConnectivityManager;\nimport android.net.NetworkInfo;", "if (!ZxUiHelper.isConnected(this)) {\n    ZxUiHelper.showDialog(this, \"No Internet\", \"Turn on Wi-Fi or mobile data.\", \"OK\", null);\n    return;\n}"));
        ALL.add(new ZxSnippetEntry("Parse JSON Field", "Network", "Safely extract a String key from JSON response.", "import org.json.JSONObject;", "String title = ZxUiHelper.parseJsonField(jsonResponse, \"title\");\nZxUiHelper.toast(this, title);"));
        ALL.add(new ZxSnippetEntry("Dark-Neon Dialog Box", "UI & Dialog", "Show styled dark-neon popup dialog.", "import android.app.Dialog;\nimport android.graphics.drawable.GradientDrawable;", "ZxUiHelper.showDialog(this, \"ZX Notice\", \"Everything is synced and ready!\", \"Awesome\", null);"));
        ALL.add(new ZxSnippetEntry("Confirm Dialog (OK / Cancel)", "UI & Dialog", "Ask confirmation before destructive action.", "", "ZxUiHelper.showConfirmDialog(this, \"Delete Item?\", \"This cannot be undone.\", \"Delete\", \"Cancel\", () -> {\n    ZxUiHelper.toast(this, \"Deleted\");\n}, null);"));
        ALL.add(new ZxSnippetEntry("Switch Activity with Delay", "Navigation", "Open target Activity after X milliseconds (Splash timer).", "import android.content.Intent;\nimport android.os.Handler;\nimport android.os.Looper;", "ZxUiHelper.switchActivityWithDelay(this, \"HomeActivity\", 2000L);"));
        ALL.add(new ZxSnippetEntry("Finish Affinity (Close App)", "Navigation", "Close current activity and entire back stack.", "", "ZxUiHelper.finishAll(this);"));
        ALL.add(new ZxSnippetEntry("Open External URL", "Navigation", "Launch link in Chrome / default browser.", "import android.content.Intent;\nimport android.net.Uri;", "try {\n    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(\"https://github.com/treeklyz-afk/zx-designer-v2\")));\n} catch (Exception e) {\n    ZxUiHelper.toast(this, \"Cannot open link\");\n}"));
        ALL.add(new ZxSnippetEntry("Share Text Intent", "Navigation", "Open Android system share sheet.", "import android.content.Intent;", "Intent s = new Intent(Intent.ACTION_SEND);\ns.setType(\"text/plain\");\ns.putExtra(Intent.EXTRA_TEXT, \"Check out my app built with ZX Designer!\");\nstartActivity(Intent.createChooser(s, \"Share via\"));"));
        ALL.add(new ZxSnippetEntry("Dial Phone Number", "Navigation", "Open dialer prefilled with phone number.", "import android.content.Intent;\nimport android.net.Uri;", "startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(\"tel:+919999999999\")));"));
        ALL.add(new ZxSnippetEntry("Send Email Intent", "Navigation", "Open email composer with recipient.", "import android.content.Intent;\nimport android.net.Uri;", "startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse(\"mailto:support@example.com\")));"));
        ALL.add(new ZxSnippetEntry("Request Runtime Permission", "Permissions", "Check & request Android 6+ dangerous permission.", "import android.content.pm.PackageManager;\nimport android.os.Build;", "if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {\n    requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 101);\n}"));
        ALL.add(new ZxSnippetEntry("Request Notification Permission", "Permissions", "Android 13+ POST_NOTIFICATIONS runtime request.", "import android.os.Build;", "if (Build.VERSION.SDK_INT >= 33) {\n    requestPermissions(new String[]{\"android.permission.POST_NOTIFICATIONS\"}, 102);\n}"));
        ALL.add(new ZxSnippetEntry("Save SharedPref", "Storage", "Persist key-value string locally.", "import android.content.SharedPreferences;", "ZxUiHelper.savePref(this, \"username\", \"ZX User\");"));
        ALL.add(new ZxSnippetEntry("Read SharedPref", "Storage", "Read stored string with default fallback.", "import android.content.SharedPreferences;", "String user = ZxUiHelper.readPref(this, \"username\", \"Guest\");\nZxUiHelper.toast(this, \"Hi \" + user);"));
        ALL.add(new ZxSnippetEntry("Copy to Clipboard", "Utils", "Copy text to Android system clipboard.", "import android.content.ClipboardManager;\nimport android.content.ClipData;", "ZxUiHelper.copyText(this, \"Copied text here\");"));
        ALL.add(new ZxSnippetEntry("Vibrate Device", "Utils", "Short haptic vibration pulse.", "import android.os.Vibrator;", "ZxUiHelper.vibrate(this, 80L);"));
        ALL.add(new ZxSnippetEntry("Pulse View Animation", "Animation", "Scale bounce feedback animation on any view.", "import android.view.animation.ScaleAnimation;", "ZxUiHelper.animatePulse(zxViews, \"w0\");"));
        ALL.add(new ZxSnippetEntry("Fade In View Animation", "Animation", "Smooth 0→1 alpha reveal animation.", "import android.view.animation.AlphaAnimation;", "ZxUiHelper.animateFadeIn(zxViews, \"w0\", 450L);"));
        ALL.add(new ZxSnippetEntry("Standard Activity Imports", "Imports", "Essential imports for every native Android Activity.", "import android.app.Activity;\nimport android.content.Intent;\nimport android.graphics.Color;\nimport android.net.Uri;\nimport android.os.Bundle;\nimport android.os.Handler;\nimport android.os.Looper;\nimport android.view.View;\nimport android.widget.Button;\nimport android.widget.EditText;\nimport android.widget.LinearLayout;\nimport android.widget.TextView;\nimport android.widget.Toast;", "// Paste imports at top of your .java Activity file"));
        ALL.add(new ZxSnippetEntry("Networking & JSON Imports", "Imports", "Imports for HttpURLConnection + org.json parsing.", "import java.io.BufferedReader;\nimport java.io.InputStreamReader;\nimport java.io.OutputStream;\nimport java.net.HttpURLConnection;\nimport java.net.URL;\nimport org.json.JSONArray;\nimport org.json.JSONObject;", "// Paste imports at top of your .java file"));
        ALL.add(new ZxSnippetEntry("Firebase Gradle Imports", "Imports", "Official Firebase BoM + Auth/DB/Firestore/Storage/FCM dependencies.", "// build.gradle (Module :app)", "implementation platform('com.google.firebase:firebase-bom:33.7.0')\nimplementation 'com.google.firebase:firebase-auth'\nimplementation 'com.google.firebase:firebase-database'\nimplementation 'com.google.firebase:firebase-firestore'\nimplementation 'com.google.firebase:firebase-storage'\nimplementation 'com.google.firebase:firebase-messaging'"));
        ALL.add(new ZxSnippetEntry("Material 3 & OkHttp Imports", "Imports", "Material Components, OkHttp, Gson, RecyclerView.", "// build.gradle (Module :app)", "implementation 'com.google.android.material:material:1.12.0'\nimplementation 'androidx.appcompat:appcompat:1.7.0'\nimplementation 'androidx.recyclerview:recyclerview:1.3.2'\nimplementation 'com.squareup.okhttp3:okhttp:4.12.0'\nimplementation 'com.google.code.gson:gson:2.11.0'"));
    }
    private ZxSnippetCatalog() {}
    public static List<ZxSnippetEntry> all() { return Collections.unmodifiableList(ALL); }
    public static List<String> categories() {
        List<String> out = new ArrayList<String>();
        for (ZxSnippetEntry e : ALL) {
            if (!out.contains(e.category)) out.add(e.category);
        }
        return out;
    }
    public static List<ZxSnippetEntry> filter(String query, String category) {
        String q = query == null ? "" : query.trim().toLowerCase();
        String c = category == null ? "All" : category;
        List<ZxSnippetEntry> out = new ArrayList<ZxSnippetEntry>();
        for (ZxSnippetEntry e : ALL) {
            if (!"All".equalsIgnoreCase(c) && !c.equalsIgnoreCase(e.category)) continue;
            if (!q.isEmpty() && !e.title.toLowerCase().contains(q) && !e.description.toLowerCase().contains(q) && !e.code.toLowerCase().contains(q)) continue;
            out.add(e);
        }
        return out;
    }
}
