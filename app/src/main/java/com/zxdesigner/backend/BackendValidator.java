package com.zxdesigner.backend;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxProject;

import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Validates Firebase client configuration and public Supabase credentials.
 * Private service-account and Supabase secret/service_role keys must never be
 * embedded in a generated Android application.
 */
public final class BackendValidator {
    public static class ValidationResult {
        public final boolean ok;
        public final String message;
        public final String projectId;
        public final String appId;
        public final String packageName;

        public ValidationResult(boolean ok, String message) {
            this(ok, message, "", "", "");
        }

        public ValidationResult(boolean ok, String message, String projectId, String appId, String packageName) {
            this.ok = ok;
            this.message = message;
            this.projectId = projectId;
            this.appId = appId;
            this.packageName = packageName;
        }
    }

    private BackendValidator() {}

    public static ValidationResult validateFirebaseJson(String rawJson, String expectedPackageName) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new ValidationResult(false, "google-services.json is empty.");
        }
        if (rawJson.contains("private_key") || rawJson.contains("service_account")) {
            return new ValidationResult(false,
                    "SECURITY BLOCK: This looks like a Firebase Admin private key! Use the Android client google-services.json file instead.");
        }
        try {
            JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
            if (!root.has("project_info") || !root.has("client")) {
                return new ValidationResult(false, "Invalid google-services.json: missing project_info or client section.");
            }
            JsonObject projInfo = root.getAsJsonObject("project_info");
            String projectId = projInfo.has("project_id") ? projInfo.get("project_id").getAsString() : "";
            if (projectId.isEmpty()) {
                return new ValidationResult(false, "Missing project_id in google-services.json.");
            }

            JsonArray clients = root.getAsJsonArray("client");
            for (JsonElement el : clients) {
                JsonObject client = el.getAsJsonObject();
                JsonObject ci = client.has("client_info") ? client.getAsJsonObject("client_info") : null;
                if (ci == null) continue;
                JsonObject androidInfo = ci.has("android_client_info") ? ci.getAsJsonObject("android_client_info") : null;
                String pkg = androidInfo != null && androidInfo.has("package_name")
                        ? androidInfo.get("package_name").getAsString() : "";
                if (!pkg.equals(expectedPackageName)) continue;
                String appId = ci.has("mobilesdk_app_id") ? ci.get("mobilesdk_app_id").getAsString() : "";
                if (appId.isEmpty()) {
                    return new ValidationResult(false, "Matching Firebase Android client is missing mobilesdk_app_id.", projectId, "", pkg);
                }
                return new ValidationResult(true,
                        "Validated Firebase project '" + projectId + "' for " + pkg,
                        projectId, appId, pkg);
            }
            return new ValidationResult(false,
                    "No Firebase Android client matches the exact package name '" + expectedPackageName + "'. Register this app package in Firebase Console and download its google-services.json.",
                    projectId, "", "");
        } catch (Exception e) {
            return new ValidationResult(false, "Failed to parse JSON: " + e.getMessage());
        }
    }

    public static ValidationResult validateSupabaseKeys(String url, String publicKey) {
        if (url == null || url.trim().isEmpty()) {
            return new ValidationResult(false, "Enter your Supabase Project URL.");
        }
        try {
            URL parsed = new URL(url.trim());
            if (!"https".equalsIgnoreCase(parsed.getProtocol()) || parsed.getHost().isEmpty()
                    || parsed.getUserInfo() != null || parsed.getQuery() != null || parsed.getRef() != null
                    || (parsed.getPath() != null && !parsed.getPath().isEmpty() && !"/".equals(parsed.getPath()))) {
                return new ValidationResult(false, "Supabase Project URL must be an HTTPS project root URL without credentials, query, or path.");
            }
        } catch (Exception e) {
            return new ValidationResult(false, "Enter a valid HTTPS Supabase Project URL.");
        }
        if (publicKey == null || publicKey.trim().length() < 20) {
            return new ValidationResult(false, "Enter a valid Supabase public anon / publishable key.");
        }

        String key = publicKey.trim();
        String lower = key.toLowerCase();
        if (lower.contains("service_role") || lower.startsWith("sb_secret_")) {
            return new ValidationResult(false,
                    "SECURITY BLOCK: A Supabase secret/service_role key cannot be embedded in an Android app. Use a public publishable key or legacy anon JWT.");
        }
        if (key.startsWith("sb_publishable_")) {
            return new ValidationResult(true, "Supabase URL and public publishable key look valid for client use.");
        }

        String[] parts = key.split("\\.");
        if (parts.length == 3) {
            try {
                byte[] decoded = android.util.Base64.decode(parts[1], android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
                JsonObject payload = JsonParser.parseString(new String(decoded, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                String role = payload.has("role") ? payload.get("role").getAsString() : "";
                if ("anon".equals(role)) {
                    return new ValidationResult(true, "Supabase URL and legacy anon key look valid for client use.");
                }
                if ("service_role".equals(role) || "secret".equals(role)) {
                    return new ValidationResult(false, "SECURITY BLOCK: Never embed a Supabase service_role/secret JWT in a client APK.");
                }
            } catch (Exception ignored) {
                // An invalid JWT is rejected below rather than treated as a public key.
            }
        }
        return new ValidationResult(false,
                "Unrecognized Supabase key. Use a current sb_publishable_ key or a legacy anon JWT with role=anon.");
    }

    public static ValidationResult validateAdMobIds(String appId, String bannerId, String interstitialId, String rewardedId) {
        if (appId == null || !appId.trim().matches("ca-app-pub-[0-9]{16}~[0-9]{10}")) {
            return new ValidationResult(false, "AdMob App ID must look like ca-app-pub-################~##########.");
        }
        String unitPattern = "ca-app-pub-[0-9]{16}/[0-9]{10}";
        if (bannerId == null || !bannerId.trim().matches(unitPattern)
                || interstitialId == null || !interstitialId.trim().matches(unitPattern)
                || rewardedId == null || !rewardedId.trim().matches(unitPattern)) {
            return new ValidationResult(false, "Banner, interstitial, and rewarded IDs must each be valid AdMob ad-unit IDs.");
        }
        return new ValidationResult(true, "AdMob IDs look valid.");
    }

    public static ValidationResult testSupabaseConnectionBlocking(String url, String anonKey) {
        ValidationResult safety = validateSupabaseKeys(url, anonKey);
        if (!safety.ok) return safety;
        try {
            String endpoint = url.trim();
            if (endpoint.endsWith("/")) endpoint = endpoint.substring(0, endpoint.length() - 1);
            URL u = new URL(endpoint + "/rest/v1/");
            HttpURLConnection conn = (HttpURLConnection) u.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("apikey", anonKey.trim());
            conn.setRequestProperty("Authorization", "Bearer " + anonKey.trim());
            int code = conn.getResponseCode();
            conn.disconnect();
            if (code >= 200 && code < 400) {
                return new ValidationResult(true, "Connected! HTTP " + code + " from Supabase REST API.");
            } else if (code == 401 || code == 403) {
                return new ValidationResult(false, "Reachable, but key was rejected (HTTP " + code + "). Check the public anon/publishable key.");
            } else {
                return new ValidationResult(false, "Unexpected response: HTTP " + code);
            }
        } catch (Exception e) {
            return new ValidationResult(false, "Connection failed: " + e.getMessage());
        }
    }

    public static ValidationResult checkProjectBackendSafety(ZxProject project) {
        ZxBackendSpec b = project.backend;
        if (b == null || ZxBackendSpec.TYPE_NONE.equals(b.type)) {
            return new ValidationResult(true, "No backend configured.");
        }
        if (ZxBackendSpec.TYPE_SUPABASE.equals(b.type)) {
            return validateSupabaseKeys(b.supabaseUrl, b.supabaseAnonKey);
        }
        if (ZxBackendSpec.TYPE_FIREBASE.equals(b.type)) {
            if (!b.firebaseValidated) {
                return new ValidationResult(false, "Firebase selected, but google-services.json has not been validated yet.");
            }
            if (!b.firebasePackageName.equals(project.packageName)) {
                return new ValidationResult(false, "Firebase package name mismatch.");
            }
            return new ValidationResult(true, "Firebase verified for " + b.firebasePackageName);
        }
        return new ValidationResult(true, "Backend configured: " + b.displayLabel());
    }
}
