package com.zxdesigner.model;

import java.io.Serializable;

public class ZxBackendSpec implements Serializable {
    public static final String TYPE_NONE = "NONE";
    public static final String TYPE_FIREBASE = "FIREBASE";
    public static final String TYPE_SUPABASE = "SUPABASE";
    public static final String TYPE_REST = "REST_API";
    public static final String TYPE_OTHER = "OTHER";

    public static final String ADS_NONE = "NONE";
    public static final String ADS_ADMOB = "ADMOB";
    public static final String ADS_UNITY = "UNITY";
    public static final String ADS_APPLOVIN = "APPLOVIN";
    public static final String ADS_CUSTOM = "CUSTOM";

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

    // Ads System (Google AdMob, Unity Ads, AppLovin, Custom) — defaults to Google TEST IDs!
    public boolean adsEnabled = false;
    public String adsProvider = ADS_ADMOB;
    public String admobAppId = "ca-app-pub-3940256099942544~3347511713";
    public String admobBannerId = "ca-app-pub-3940256099942544/9214589741";
    public String admobInterstitialId = "ca-app-pub-3940256099942544/1033173712";
    public String admobRewardedId = "ca-app-pub-3940256099942544/5224354917";
    public String unityGameId = "";
    public String applovinSdkKey = "";
    public boolean adsTestMode = true;

    // Smart Auto-Wiring toggles
    public boolean material3Enabled = true;
    public boolean autoDetectAuthScreens = true;

    public String displayLabel() {
        String base;
        switch (type) {
            case TYPE_FIREBASE: base = "Firebase" + (firebaseValidated ? " ✓" : ""); break;
            case TYPE_SUPABASE: base = "Supabase" + (supabaseConnected ? " ✓" : ""); break;
            case TYPE_REST: base = "REST API"; break;
            case TYPE_OTHER: base = otherServiceName.isEmpty() ? "Other Service" : otherServiceName; break;
            default: base = "No Backend"; break;
        }
        if (adsEnabled && adsProvider != null && !ADS_NONE.equals(adsProvider)) {
            base += " + " + adsProvider;
        }
        return base;
    }
}
