package com.zxdesigner.model;

import java.io.Serializable;
import java.util.UUID;

/**
 * Sketchware-style ready-made Component attached to a Project/Activity
 * (SharedPreferences, Intent, Timer, Dialog, RequestNetwork, FirebaseAuth, etc.).
 */
public class ZxComponentSpec implements Serializable {
    public String id = UUID.randomUUID().toString();
    public String type = "SharedPreferences";
    public String name = "prefs";
    public String description = "Local key-value storage";
    public String colorHex = "#2CA5E2";
    public boolean enabled = true;

    public ZxComponentSpec() {}

    public ZxComponentSpec(String type, String name, String description, String colorHex) {
        this.type = type;
        this.name = name;
        this.description = description;
        this.colorHex = colorHex;
    }
}
