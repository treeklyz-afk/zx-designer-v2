package com.zxdesigner.model;

import java.io.Serializable;

public class ZxBackendSpec implements Serializable {
    public static final String TYPE_NONE = "NONE";
    public static final String TYPE_FIREBASE = "FIREBASE";
    public static final String TYPE_SUPABASE = "SUPABASE";
    public static final String TYPE_REST = "REST_API";
    public static final String TYPE_OTHER = "OTHER";

    public String type = TYPE_NONE;

    // Firebase (public client config only — never private keys!)
    public String firebaseProjectId = "";
    public String firebaseAppId = "";
    public String firebasePackageName = "";
    public String firebaseJsonPath = "";
    public boolean firebaseValidated = false;
    public boolean firebaseAuth = false;
    public boolean firebaseFirestore = false;
    public boolean firebaseRealtimeDb = false;
    public boolean firebaseStorage = false;
    public boolean firebasePush = false;

    // Supabase (public anon/publishable key only — never service_role!)
    public String supabaseUrl = "";
    public String supabaseAnonKey = "";
    public boolean supabaseConnected = false;
    public boolean supabaseAuth = false;
    public boolean supabaseDatabase = false;
    public boolean supabaseStorage = false;

    // REST API
    public String restBaseUrl = "";
    public String restAuthHeaderName = "Authorization";
    public boolean restVerified = false;

    // Other
    public String otherServiceName = "";
    public String otherEndpointUrl = "";

    public String displayLabel() {
        switch (type) {
            case TYPE_FIREBASE: return "Firebase" + (firebaseValidated ? " ✓" : "");
            case TYPE_SUPABASE: return "Supabase" + (supabaseConnected ? " ✓" : "");
            case TYPE_REST: return "REST API";
            case TYPE_OTHER: return otherServiceName.isEmpty() ? "Other Service" : otherServiceName;
            default: return "No Backend";
        }
    }
}
