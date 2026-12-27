package com.zxdesigner.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ZxWidgetSpec implements Serializable {
    public String id = UUID.randomUUID().toString();
    public String type = "TEXT";
    public String category = "BASIC"; // BASIC, CARDS, PREMIUM, BACKEND, LAYOUT
    public String label = "Text";
    // Virtual canvas coordinates (dp-based inside 360x720 phone frame)
    public float x = 20f;
    public float y = 40f;
    public float width = 200f;
    public float height = 48f;
    public int zIndex = 0;
    public String groupId = "";
    public boolean locked = false;
    public boolean visible = true;
    public Map<String, String> properties = new HashMap<>();
    public ZxActionSpec action = new ZxActionSpec();

    public ZxWidgetSpec() {}

    public ZxWidgetSpec(String type, String category, String label, float x, float y, float w, float h) {
        this.type = type;
        this.category = category;
        this.label = label;
        this.x = x;
        this.y = y;
        this.width = w;
        this.height = h;
    }

    public String prop(String key, String fallback) {
        String v = properties.get(key);
        return (v != null) ? v : fallback;
    }

    public void setProp(String key, String value) {
        properties.put(key, value != null ? value : "");
    }

    public ZxWidgetSpec deepCopy() {
        ZxWidgetSpec copy = new ZxWidgetSpec();
        copy.type = this.type;
        copy.category = this.category;
        copy.label = this.label;
        copy.x = this.x + 12f;
        copy.y = this.y + 12f;
        copy.width = this.width;
        copy.height = this.height;
        copy.zIndex = this.zIndex + 1;
        copy.groupId = "";
        copy.locked = false;
        copy.visible = this.visible;
        copy.properties = new HashMap<>(this.properties);
        copy.action = this.action != null ? this.action.copy() : new ZxActionSpec();
        return copy;
    }
}
