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
 * Validates Firebase google-services.json, Supabase public credentials, and enforces
 * security rules (never embed Firebase private keys or Supabase service_role keys in APKs).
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
        // Security check: refuse Firebase Admin service account private keys
        if (rawJson.contains("private_key") || rawJson.contains("service_account")) {
            return new ValidationResult(false,
                    "SECURITY BLOCK: This looks like a Firebase Admin private key! Never embed private credentials in an APK. Use the client google-services.json file instead.");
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
            String matchedAppId = "";
            String matchedPkg = "";
            for (JsonElement el : clients) {
                JsonObject client = el.getAsJsonObject();
                if (!client.has("client_info")) continue;
                JsonObject ci = client.getAsJsonObject("client_info");
                String appId = ci.has("mobilesdk_app_id") ? ci.get("mobilesdk_app_id").getAsString() : "";
                String pkg = "";
                if (ci.has("android_client_info")) {
                    JsonObject aci = ci.getAsJsonObject("android_client_info");
                    pkg = aci.has("package_name") ? aci.get("package_name").getAsString() : "";
                }
                if (pkg.equals(expectedPackageName)) {
                    matchedAppId = appId;
                    matchedPkg = pkg;
                    break;
                }
                if (matchedPkg.isEmpty()) {
                    matchedAppId = appId;
                    matchedPkg = pkg;
                }
            }
            if (!matchedPkg.equals(expectedPackageName)) {
                return new ValidationResult(false,
                        "Package mismatch! Project uses '" + expectedPackageName + "' but google-services.json has '" + matchedPkg + "'.",
                        projectId, matchedAppId, matchedPkg);
            }
            return new ValidationResult(true,
                    "Validated Firebase project '" + projectId + "' for " + matchedPkg,
                    projectId, matchedAppId, matchedPkg);
        } catch (Exception e) {
            return new ValidationResult(false, "Failed to parse JSON: " + e.getMessage());
        }
    }

    public static ValidationResult validateSupabaseKeys(String url, String anonKey) {
        if (url == null || !url.trim().startsWith("https://")) {
            return new ValidationResult(false, "Supabase Project URL must start with https://");
        }
        if (anonKey == null || anonKey.trim().length() < 20) {
            return new ValidationResult(false, "Enter a valid Supabase anon or publishable key.");
        }
        String lower = anonKey.toLowerCase();
        if (lower.contains("service_role")) {
            return new ValidationResult(false,
                    "SECURITY BLOCK: Never embed a Supabase service_role key in an APK! Use the public anon/publishable key only.");
        }
        // Check JWT payload if it's a 3-part JWT
        String[] parts = anonKey.trim().split("\\.");
        if (parts.length == 3) {
            try {
                byte[] decoded = android.util.Base64.decode(parts[1], android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
                String payload = new String(decoded);
                if (payload.contains("\"service_role\"")) {
                    return new ValidationResult(false,
                            "SECURITY BLOCK: Decoded JWT contains role='service_role'. Never embed this key in a client APK.");
                }
            } catch (Exception ignored) {}
        }
        return new ValidationResult(true, "Supabase credentials look safe for client APK use.");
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
                return new ValidationResult(false, "Reachable, but key was rejected (HTTP " + code + "). Check anon/publishable key.");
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
