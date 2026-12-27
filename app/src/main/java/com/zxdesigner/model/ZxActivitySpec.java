package com.zxdesigner.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ZxActivitySpec implements Serializable {
    public static final String TYPE_BLANK = "Blank";
    public static final String TYPE_SPLASH = "Splash";
    public static final String TYPE_LOGIN = "Login";
    public static final String TYPE_REGISTER = "Register";
    public static final String TYPE_DASHBOARD = "Dashboard";
    public static final String TYPE_SETTINGS = "Settings";
    public static final String TYPE_PROFILE = "Profile";
    public static final String TYPE_CUSTOM = "Custom";

    public String id = UUID.randomUUID().toString();
    public String name = "HomeActivity";
    public String displayTitle = "Home";
    public String type = TYPE_DASHBOARD;
    public String layoutMode = "FREE_CANVAS"; // FREE_CANVAS, VERTICAL, SCROLL
    public boolean enabled = true;
    public boolean included = true;
    public boolean isStartActivity = false;
    public boolean useCustomTheme = false;
    public ZxThemeSpec themeOverride = new ZxThemeSpec();
    public String defaultNavTargetId = "";
    public List<ZxWidgetSpec> widgets = new ArrayList<>();
    public List<ZxEventLogic> eventLogic = new ArrayList<>();

    public ZxActivitySpec() {}

    public ZxActivitySpec(String name, String displayTitle, String type, boolean isStart) {
        this.name = name;
        this.displayTitle = displayTitle;
        this.type = type;
        this.isStartActivity = isStart;
    }

    public ZxEventLogic getOrCreateEvent(String eventName, String displayName) {
        if (eventLogic == null) eventLogic = new ArrayList<>();
        for (ZxEventLogic e : eventLogic) {
            if (eventName.equals(e.eventName)) return e;
        }
        ZxEventLogic created = new ZxEventLogic(eventName, displayName);
        eventLogic.add(created);
        return created;
    }

    public int totalLogicBlockCount() {
        if (eventLogic == null) return 0;
        int c = 0;
        for (ZxEventLogic e : eventLogic) {
            if (e.blocks != null) c += e.blocks.size();
        }
        return c;
    }

    public ZxWidgetSpec findWidgetById(String widgetId) {
        if (widgetId == null) return null;
        for (ZxWidgetSpec w : widgets) {
            if (widgetId.equals(w.id)) return w;
        }
        return null;
    }

    public ZxActivitySpec deepCopy(String newName) {
        ZxActivitySpec copy = new ZxActivitySpec();
        copy.name = newName;
        copy.displayTitle = this.displayTitle + " Copy";
        copy.type = this.type;
        copy.layoutMode = this.layoutMode;
        copy.enabled = this.enabled;
        copy.included = this.included;
        copy.isStartActivity = false;
        copy.useCustomTheme = this.useCustomTheme;
        copy.themeOverride = this.themeOverride.copy();
        copy.defaultNavTargetId = this.defaultNavTargetId;
        for (ZxWidgetSpec w : this.widgets) {
            copy.widgets.add(w.deepCopy());
        }
        return copy;
    }
}
