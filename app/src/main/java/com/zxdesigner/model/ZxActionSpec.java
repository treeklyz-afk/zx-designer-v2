package com.zxdesigner.model;

import java.io.Serializable;

public class ZxActionSpec implements Serializable {
    public static final String NONE = "NONE";
    public static final String OPEN_ACTIVITY = "OPEN_ACTIVITY";
    public static final String OPEN_URL = "OPEN_URL";
    public static final String OPEN_EXTERNAL_APP = "OPEN_EXTERNAL_APP";
    public static final String OPEN_LOGIN = "OPEN_LOGIN";
    public static final String OPEN_PROFILE = "OPEN_PROFILE";
    public static final String SHARE = "SHARE";
    public static final String CALL = "CALL";
    public static final String SEND_EMAIL = "SEND_EMAIL";
    public static final String GO_BACK = "GO_BACK";
    public static final String INTERNAL_ACTION = "INTERNAL_ACTION";
    /** Opens/closes the DrawerLayout created by a MENU/DRAWER widget on the same screen. */
    public static final String TOGGLE_DRAWER = "TOGGLE_DRAWER";

    public String type = NONE;
    public String target = "";
    public String dataBinding = "";
    public String payload = "";

    public ZxActionSpec() {}

    public ZxActionSpec(String type, String target) {
        this.type = type;
        this.target = target;
    }

    public ZxActionSpec copy() {
        ZxActionSpec c = new ZxActionSpec();
        c.type = this.type;
        c.target = this.target;
        c.dataBinding = this.dataBinding;
        c.payload = this.payload;
        return c;
    }

    public String summary() {
        if (NONE.equals(type) || type == null || type.isEmpty()) return "None";
        if (target == null || target.isEmpty()) return type.replace('_', ' ');
        return type.replace('_', ' ') + " -> " + target;
    }
}
