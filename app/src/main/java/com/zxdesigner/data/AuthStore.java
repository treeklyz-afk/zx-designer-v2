package com.zxdesigner.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Patterns;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/**
 * Local offline authentication store. Cloud auth is never required for local-only editing.
 * Passwords are stored as salted SHA-256 hashes.
 */
public class AuthStore {
    private static final String PREFS = "zx_auth_store";
    private static final String KEY_USERS = "users_json";
    private static final String KEY_SESSION_EMAIL = "session_email";
    private static final String KEY_SESSION_NAME = "session_name";
    private static final String KEY_IS_GUEST = "session_guest";

    public static class UserRecord {
        public String fullName;
        public String email;
        public String salt;
        public String passwordHash;
        public long createdAt;
    }

    public static class AuthResult {
        public final boolean success;
        public final String message;
        public AuthResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public AuthStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private Map<String, UserRecord> loadUsers() {
        String raw = prefs.getString(KEY_USERS, "{}");
        Type t = new TypeToken<HashMap<String, UserRecord>>() {}.getType();
        Map<String, UserRecord> map = gson.fromJson(raw, t);
        return map != null ? map : new HashMap<>();
    }

    private void saveUsers(Map<String, UserRecord> map) {
        prefs.edit().putString(KEY_USERS, gson.toJson(map)).apply();
    }

    public AuthResult register(String fullName, String email, String password, String confirmPassword) {
        if (fullName == null || fullName.trim().length() < 2) {
            return new AuthResult(false, "Please enter your full name (min 2 characters).");
        }
        String normEmail = email == null ? "" : email.trim().toLowerCase();
        if (normEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(normEmail).matches()) {
            return new AuthResult(false, "Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            return new AuthResult(false, "Password must be at least 6 characters.");
        }
        if (!password.equals(confirmPassword)) {
            return new AuthResult(false, "Passwords do not match.");
        }
        Map<String, UserRecord> users = loadUsers();
        if (users.containsKey(normEmail)) {
            return new AuthResult(false, "An account with this email already exists.");
        }
        UserRecord rec = new UserRecord();
        rec.fullName = fullName.trim();
        rec.email = normEmail;
        rec.salt = generateSalt();
        rec.passwordHash = hash(password, rec.salt);
        rec.createdAt = System.currentTimeMillis();
        users.put(normEmail, rec);
        saveUsers(users);

        prefs.edit()
                .putString(KEY_SESSION_EMAIL, normEmail)
                .putString(KEY_SESSION_NAME, rec.fullName)
                .putBoolean(KEY_IS_GUEST, false)
                .apply();
        return new AuthResult(true, "Account created successfully.");
    }

    public AuthResult login(String email, String password) {
        String normEmail = email == null ? "" : email.trim().toLowerCase();
        if (normEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(normEmail).matches()) {
            return new AuthResult(false, "Please enter a valid email address.");
        }
        if (password == null || password.isEmpty()) {
            return new AuthResult(false, "Please enter your password.");
        }
        Map<String, UserRecord> users = loadUsers();
        UserRecord rec = users.get(normEmail);
        if (rec == null || !rec.passwordHash.equals(hash(password, rec.salt))) {
            return new AuthResult(false, "Invalid email or password.");
        }
        prefs.edit()
                .putString(KEY_SESSION_EMAIL, normEmail)
                .putString(KEY_SESSION_NAME, rec.fullName)
                .putBoolean(KEY_IS_GUEST, false)
                .apply();
        return new AuthResult(true, "Welcome back, " + rec.fullName + "!");
    }

    public AuthResult resetPasswordLocal(String email, String newPassword) {
        String normEmail = email == null ? "" : email.trim().toLowerCase();
        if (normEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(normEmail).matches()) {
            return new AuthResult(false, "Enter a valid registered email address.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            return new AuthResult(false, "New password must be at least 6 characters.");
        }
        Map<String, UserRecord> users = loadUsers();
        UserRecord rec = users.get(normEmail);
        if (rec == null) {
            return new AuthResult(false, "No local account found for that email.");
        }
        rec.salt = generateSalt();
        rec.passwordHash = hash(newPassword, rec.salt);
        users.put(normEmail, rec);
        saveUsers(users);
        return new AuthResult(true, "Password updated for local account.");
    }

    public void continueAsGuest() {
        prefs.edit()
                .putString(KEY_SESSION_EMAIL, "guest@local")
                .putString(KEY_SESSION_NAME, "Guest Builder")
                .putBoolean(KEY_IS_GUEST, true)
                .apply();
    }

    public void setCloudSession(String displayName, String email) {
        prefs.edit()
                .putString(KEY_SESSION_EMAIL, email != null ? email : "")
                .putString(KEY_SESSION_NAME, (displayName != null && !displayName.isEmpty()) ? displayName : "ZX Creator")
                .putBoolean(KEY_IS_GUEST, false)
                .apply();
    }

    public boolean isSignedIn() {
        return !prefs.getString(KEY_SESSION_EMAIL, "").isEmpty();
    }

    public boolean isGuest() {
        return prefs.getBoolean(KEY_IS_GUEST, true);
    }

    public String getDisplayName() {
        return prefs.getString(KEY_SESSION_NAME, "Guest Builder");
    }

    public String getEmail() {
        return prefs.getString(KEY_SESSION_EMAIL, "guest@local");
    }

    public void signOut() {
        prefs.edit()
                .remove(KEY_SESSION_EMAIL)
                .remove(KEY_SESSION_NAME)
                .remove(KEY_IS_GUEST)
                .apply();
    }

    private String generateSalt() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return toHex(bytes);
    }

    private String hash(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + password).getBytes(StandardCharsets.UTF_8));
            return toHex(digest);
        } catch (Exception e) {
            return Integer.toHexString((salt + password).hashCode());
        }
    }

    private String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
