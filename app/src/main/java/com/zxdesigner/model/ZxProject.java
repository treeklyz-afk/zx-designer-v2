package com.zxdesigner.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Root JSON-serializable schema for a ZX Designer project.
 * Persists all app metadata, global theme, backend integrations, activities,
 * widgets, assets, libraries, API endpoints, permissions, and build metadata.
 */
public class ZxProject implements Serializable {
    public static final String FRAMEWORK_NATIVE_JAVA = "NATIVE_JAVA";
    public static final String FRAMEWORK_JETPACK_COMPOSE = "JETPACK_COMPOSE";

    public String id = UUID.randomUUID().toString();
    public String schemaVersion = "2.1";
    public String projectFramework = FRAMEWORK_NATIVE_JAVA;
    public String appName = "My ZX App";
    public String packageName = "com.example.myzxapp";
    public String versionName = "1.0.0";
    public int versionCode = 1;
    public String description = "Built visually with ZX Designer v2";
    public String iconPath = "";
    public String templateName = "Blank";
    public long createdAt = System.currentTimeMillis();
    public long updatedAt = System.currentTimeMillis();
    public long lastOpenedAt = System.currentTimeMillis();

    public ZxThemeSpec globalTheme = new ZxThemeSpec();
    public ZxBackendSpec backend = new ZxBackendSpec();
    public List<ZxActivitySpec> activities = new ArrayList<>();
    public List<ZxAssetSpec> assets = new ArrayList<>();
    public List<ZxLibrarySpec> libraries = new ArrayList<>();
    public List<ZxApiEndpointSpec> apis = new ArrayList<>();
    public List<ZxComponentSpec> components = new ArrayList<>();
    public List<String> permissions = new ArrayList<>();
    public java.util.Map<String, String> customStrings = new java.util.LinkedHashMap<>();

    public ZxProject() {
        permissions.add("android.permission.INTERNET");
        components.add(new ZxComponentSpec("SharedPreferences", "prefs", "Local key-value storage", "#2CA5E2"));
        components.add(new ZxComponentSpec("Intent", "intent", "Screen & external navigation", "#6C5CE7"));
        components.add(new ZxComponentSpec("Dialog", "dialog", "Alerts & confirmation popups", "#00E5FF"));
    }

    public ZxActivitySpec findActivityById(String activityId) {
        if (activityId == null) return null;
        for (ZxActivitySpec a : activities) {
            if (activityId.equals(a.id)) return a;
        }
        return null;
    }

    public ZxActivitySpec findStartActivity() {
        for (ZxActivitySpec a : activities) {
            if (a.isStartActivity && a.enabled && a.included) return a;
        }
        for (ZxActivitySpec a : activities) {
            if (a.enabled && a.included) return a;
        }
        return activities.isEmpty() ? null : activities.get(0);
    }

    public int totalWidgetCount() {
        int count = 0;
        for (ZxActivitySpec a : activities) {
            if (a.widgets != null) count += a.widgets.size();
        }
        return count;
    }

    public void touch() {
        this.updatedAt = System.currentTimeMillis();
        this.lastOpenedAt = this.updatedAt;
    }
}
