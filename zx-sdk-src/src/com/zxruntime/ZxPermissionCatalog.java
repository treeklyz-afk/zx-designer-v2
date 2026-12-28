package com.zxruntime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
public final class ZxPermissionCatalog {
    private static final List<ZxPermissionEntry> ALL = new ArrayList<ZxPermissionEntry>();
    static {
        ALL.add(new ZxPermissionEntry("android.permission.INTERNET", "Internet Access", "Allow app to open network sockets and connect to APIs, Firebase & Supabase.", "Network", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_NETWORK_STATE", "Network State", "Check if device has active Wi-Fi or mobile internet connection.", "Network", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_WIFI_STATE", "Wi-Fi State", "Read Wi-Fi connection status and network details.", "Network", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.CHANGE_WIFI_STATE", "Change Wi-Fi State", "Enable/disable or modify Wi-Fi connectivity state.", "Network", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.CHANGE_NETWORK_STATE", "Change Network State", "Switch or configure network connectivity.", "Network", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.CHANGE_WIFI_MULTICAST_STATE", "Wi-Fi Multicast", "Allow receiving multicast packets on local Wi-Fi.", "Network", "NORMAL", 4));
        ALL.add(new ZxPermissionEntry("android.permission.NEARBY_WIFI_DEVICES", "Nearby Wi-Fi Devices", "Discover and connect to nearby Wi-Fi devices (Android 13+).", "Network", "DANGEROUS", 33));
        ALL.add(new ZxPermissionEntry("android.permission.NFC", "NFC", "Read and write NFC tags and perform tap actions.", "Network", "NORMAL", 9));
        ALL.add(new ZxPermissionEntry("android.permission.TRANSMIT_IR", "Infrared Transmitter", "Send IR signals if hardware supports it.", "Network", "NORMAL", 19));
        ALL.add(new ZxPermissionEntry("android.permission.UWB_RANGING", "Ultra-Wideband Ranging", "Measure precise distance with UWB devices.", "Network", "DANGEROUS", 31));
        ALL.add(new ZxPermissionEntry("android.permission.READ_EXTERNAL_STORAGE", "Read External Storage", "Read files from shared storage (Android 12 and below).", "Storage", "DANGEROUS", 16));
        ALL.add(new ZxPermissionEntry("android.permission.WRITE_EXTERNAL_STORAGE", "Write External Storage", "Save files to shared storage (Android 10 and below).", "Storage", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.MANAGE_EXTERNAL_STORAGE", "All Files Access", "Manage folders like ZX Designer/ on Android 11+.", "Storage", "SPECIAL", 30));
        ALL.add(new ZxPermissionEntry("android.permission.READ_MEDIA_IMAGES", "Read Photos / Images", "Pick images from gallery on Android 13+.", "Storage", "DANGEROUS", 33));
        ALL.add(new ZxPermissionEntry("android.permission.READ_MEDIA_VIDEO", "Read Videos", "Access videos from gallery on Android 13+.", "Storage", "DANGEROUS", 33));
        ALL.add(new ZxPermissionEntry("android.permission.READ_MEDIA_AUDIO", "Read Audio / Music", "Access audio files from device on Android 13+.", "Storage", "DANGEROUS", 33));
        ALL.add(new ZxPermissionEntry("android.permission.READ_MEDIA_VISUAL_USER_SELECTED", "Selected Photos Access", "Android 14+ partial photo & video access.", "Storage", "DANGEROUS", 34));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_MEDIA_LOCATION", "Media Location Metadata", "Read GPS tags stored inside user photos.", "Storage", "DANGEROUS", 29));
        ALL.add(new ZxPermissionEntry("android.permission.MOUNT_UNMOUNT_FILESYSTEMS", "Mount Filesystems", "System-level mount access (legacy).", "Storage", "SPECIAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.WRITE_SETTINGS", "Modify System Settings", "Write global/system display or ringtone settings.", "Storage", "SPECIAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.REQUEST_INSTALL_PACKAGES", "Install APKs", "Trigger installation of generated APK files.", "Storage", "SPECIAL", 23));
        ALL.add(new ZxPermissionEntry("android.permission.REQUEST_DELETE_PACKAGES", "Delete Packages", "Request removal of apps via system dialog.", "Storage", "NORMAL", 26));
        ALL.add(new ZxPermissionEntry("android.permission.CAMERA", "Camera", "Capture photos, videos, or scan QR/barcodes.", "Camera & Media", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.RECORD_AUDIO", "Microphone / Record Audio", "Record voice notes, calls, or speech input.", "Camera & Media", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.MODIFY_AUDIO_SETTINGS", "Modify Audio Settings", "Adjust audio routing, speakerphone, or volume.", "Camera & Media", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.FLASHLIGHT", "Flashlight", "Toggle camera LED flash (legacy).", "Camera & Media", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.CAPTURE_AUDIO_OUTPUT", "Capture Audio Output", "Restricted system audio capture.", "Camera & Media", "SPECIAL", 19));
        ALL.add(new ZxPermissionEntry("android.permission.READ_MEDIA_PROJECTION", "Media Projection", "Screen capture / casting consent permission.", "Camera & Media", "SPECIAL", 21));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_CAMERA", "Foreground Camera Service", "Run camera features while app is minimized.", "Camera & Media", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_MICROPHONE", "Foreground Mic Service", "Record audio safely inside a foreground service.", "Camera & Media", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_FINE_LOCATION", "Precise Location (GPS)", "Access exact GPS coordinates for maps & delivery.", "Location", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_COARSE_LOCATION", "Approximate Location", "Access city/neighborhood level location.", "Location", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_BACKGROUND_LOCATION", "Background Location", "Receive location updates when app is closed.", "Location", "DANGEROUS", 29));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_LOCATION_EXTRA_COMMANDS", "Location Extra Commands", "Send extra GPS provider commands.", "Location", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_LOCATION", "Foreground Location Service", "Track live route in a visible notification.", "Location", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.HIGH_SAMPLING_RATE_SENSORS", "High-Rate Sensors", "Read sensor data faster than 200Hz.", "Location", "NORMAL", 31));
        ALL.add(new ZxPermissionEntry("android.permission.BLUETOOTH", "Bluetooth (Legacy)", "Connect to paired Bluetooth devices (API <=30).", "Bluetooth", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.BLUETOOTH_ADMIN", "Bluetooth Admin (Legacy)", "Discover and pair Bluetooth devices (API <=30).", "Bluetooth", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.BLUETOOTH_SCAN", "Bluetooth Scan", "Scan nearby BLE/Bluetooth devices (Android 12+).", "Bluetooth", "DANGEROUS", 31));
        ALL.add(new ZxPermissionEntry("android.permission.BLUETOOTH_CONNECT", "Bluetooth Connect", "Connect to already-paired devices (Android 12+).", "Bluetooth", "DANGEROUS", 31));
        ALL.add(new ZxPermissionEntry("android.permission.BLUETOOTH_ADVERTISE", "Bluetooth Advertise", "Broadcast BLE packets to nearby devices.", "Bluetooth", "DANGEROUS", 31));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE", "Connected Device Service", "Maintain Bluetooth/USB device session in background.", "Bluetooth", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.USB_PERMISSION", "USB Device Permission", "Request access to attached USB accessories.", "Bluetooth", "SPECIAL", 12));
        ALL.add(new ZxPermissionEntry("android.permission.CALL_PHONE", "Call Phone Directly", "Initiate phone calls without opening dialer.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.READ_PHONE_STATE", "Read Phone State", "Read call status and cellular network state.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.READ_PHONE_NUMBERS", "Read Phone Numbers", "Read device SIM phone number(s).", "Phone & SMS", "DANGEROUS", 26));
        ALL.add(new ZxPermissionEntry("android.permission.ANSWER_PHONE_CALLS", "Answer Phone Calls", "Programmatically answer incoming phone calls.", "Phone & SMS", "DANGEROUS", 26));
        ALL.add(new ZxPermissionEntry("android.permission.READ_CALL_LOG", "Read Call Log", "Read recent incoming/outgoing call history.", "Phone & SMS", "DANGEROUS", 16));
        ALL.add(new ZxPermissionEntry("android.permission.WRITE_CALL_LOG", "Write Call Log", "Modify user call history records.", "Phone & SMS", "DANGEROUS", 16));
        ALL.add(new ZxPermissionEntry("android.permission.READ_CONTACTS", "Read Contacts", "Access saved user contacts for invites/chat.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.WRITE_CONTACTS", "Write Contacts", "Add or update contacts in address book.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.GET_ACCOUNTS", "Get Accounts", "List registered accounts on device.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.SEND_SMS", "Send SMS", "Send SMS messages directly from app.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.READ_SMS", "Read SMS", "Read SMS inbox (Play Store restricted).", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.RECEIVE_SMS", "Receive SMS", "Listen for incoming SMS messages.", "Phone & SMS", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.READ_CALENDAR", "Read Calendar", "Display user's calendar events in app.", "System", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.WRITE_CALENDAR", "Write Calendar", "Create or edit calendar reminders.", "System", "DANGEROUS", 1));
        ALL.add(new ZxPermissionEntry("android.permission.POST_NOTIFICATIONS", "Post Notifications", "Show push notifications & alerts (Android 13+).", "Notifications", "DANGEROUS", 33));
        ALL.add(new ZxPermissionEntry("android.permission.VIBRATE", "Vibrate", "Trigger haptic & vibration feedback.", "Notifications", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.ACCESS_NOTIFICATION_POLICY", "Notification Policy (DND)", "Toggle Do Not Disturb mode.", "Notifications", "NORMAL", 23));
        ALL.add(new ZxPermissionEntry("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", "Notification Listener", "Read incoming status bar notifications.", "Notifications", "SPECIAL", 18));
        ALL.add(new ZxPermissionEntry("android.permission.SCHEDULE_EXACT_ALARM", "Exact Alarms", "Schedule exact-time reminders/alarms.", "Notifications", "SPECIAL", 31));
        ALL.add(new ZxPermissionEntry("android.permission.USE_EXACT_ALARM", "Use Exact Alarm", "Alarm clock / timer exact triggers.", "Notifications", "SPECIAL", 33));
        ALL.add(new ZxPermissionEntry("android.permission.USE_BIOMETRIC", "Biometric Auth", "Fingerprint / Face unlock authentication.", "Biometric & Sensors", "NORMAL", 28));
        ALL.add(new ZxPermissionEntry("android.permission.USE_FINGERPRINT", "Fingerprint (Legacy)", "Legacy fingerprint API support.", "Biometric & Sensors", "NORMAL", 23));
        ALL.add(new ZxPermissionEntry("android.permission.BODY_SENSORS", "Body Sensors", "Read heart rate & health sensors.", "Biometric & Sensors", "DANGEROUS", 20));
        ALL.add(new ZxPermissionEntry("android.permission.BODY_SENSORS_BACKGROUND", "Background Body Sensors", "Continuous health monitoring.", "Biometric & Sensors", "DANGEROUS", 33));
        ALL.add(new ZxPermissionEntry("android.permission.ACTIVITY_RECOGNITION", "Activity Recognition", "Detect walking, running, driving, steps.", "Biometric & Sensors", "DANGEROUS", 29));
        ALL.add(new ZxPermissionEntry("android.permission.CAMERA_OPEN_CLOSE_LISTENER", "Camera Listener", "Monitor camera hardware open/close.", "Biometric & Sensors", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE", "Foreground Service", "Run ongoing tasks with visible notification.", "Background", "NORMAL", 28));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_DATA_SYNC", "Data Sync Service", "Upload/download files in background.", "Background", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK", "Media Playback Service", "Play music/audio in background.", "Background", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.FOREGROUND_SERVICE_SPECIAL_USE", "Special Use Service", "Custom declared foreground service.", "Background", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.WAKE_LOCK", "Wake Lock", "Keep CPU awake during downloads/sync.", "Background", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.RECEIVE_BOOT_COMPLETED", "Run at Boot", "Restart alarms or sync after reboot.", "Background", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "Ignore Battery Optimization", "Request unrestricted background mode.", "Background", "SPECIAL", 23));
        ALL.add(new ZxPermissionEntry("android.permission.SET_ALARM", "Set System Alarm", "Create an alarm in default Clock app.", "Background", "NORMAL", 9));
        ALL.add(new ZxPermissionEntry("android.permission.EXPAND_STATUS_BAR", "Expand Status Bar", "Expand/collapse notification shade.", "Background", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.SYSTEM_ALERT_WINDOW", "Display Over Other Apps", "Draw floating overlay bubble/window.", "Background", "SPECIAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.DISABLE_KEYGUARD", "Disable Keyguard", "Show screen over unlocked lockscreen.", "Background", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.QUERY_ALL_PACKAGES", "Query All Apps", "List installed apps on device (restricted).", "System", "SPECIAL", 30));
        ALL.add(new ZxPermissionEntry("android.permission.KILL_BACKGROUND_PROCESSES", "Kill Background Processes", "Request freeing background app memory.", "System", "NORMAL", 8));
        ALL.add(new ZxPermissionEntry("android.permission.REORDER_TASKS", "Reorder Tasks", "Bring activity task to front.", "System", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.SET_WALLPAPER", "Set Wallpaper", "Change device home/lock wallpaper.", "System", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.SET_WALLPAPER_HINTS", "Wallpaper Hints", "Provide wallpaper dimension hints.", "System", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.INSTALL_SHORTCUT", "Install Shortcut", "Pin shortcut icon to launcher.", "System", "NORMAL", 1));
        ALL.add(new ZxPermissionEntry("android.permission.USE_FULL_SCREEN_INTENT", "Full-Screen Intent", "Show incoming call / alarm over lockscreen.", "System", "NORMAL", 29));
        ALL.add(new ZxPermissionEntry("android.permission.HIDE_OVERLAY_WINDOWS", "Hide Overlay Windows", "Protect sensitive auth screens from tapjacking.", "System", "NORMAL", 31));
        ALL.add(new ZxPermissionEntry("android.permission.READ_BASIC_PHONE_STATE", "Basic Phone State", "Non-sensitive carrier info (Android 13+).", "System", "NORMAL", 33));
        ALL.add(new ZxPermissionEntry("android.permission.REQUEST_COMPANION_RUN_IN_BACKGROUND", "Companion Background", "Keep companion wearable connected.", "System", "NORMAL", 26));
        ALL.add(new ZxPermissionEntry("com.google.android.gms.permission.AD_ID", "Advertising ID", "Access Play Services Ad ID for analytics/ads.", "Cloud & Billing", "NORMAL", 24));
        ALL.add(new ZxPermissionEntry("com.android.vending.BILLING", "Google Play Billing", "Enable in-app purchases and subscriptions.", "Cloud & Billing", "NORMAL", 14));
        ALL.add(new ZxPermissionEntry("com.google.android.c2dm.permission.RECEIVE", "FCM Push Receive", "Receive Firebase Cloud Messaging payloads.", "Cloud & Billing", "NORMAL", 14));
        ALL.add(new ZxPermissionEntry("android.permission.CREDENTIAL_MANAGER_SET_ALLOWED_PROVIDERS", "Passkey / Credentials", "Use Android Credential Manager sign-in.", "Cloud & Billing", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.DETECT_SCREEN_CAPTURE", "Detect Screen Capture", "Notify app when user takes screenshot (API 34+).", "Cloud & Billing", "NORMAL", 34));
        ALL.add(new ZxPermissionEntry("android.permission.RUN_USER_INITIATED_JOBS", "User-Initiated Jobs", "Large user-started upload/download jobs.", "Cloud & Billing", "NORMAL", 34));
    }
    private ZxPermissionCatalog() {}
    public static List<ZxPermissionEntry> all() { return Collections.unmodifiableList(ALL); }
    public static List<String> categories() {
        List<String> out = new ArrayList<String>();
        for (ZxPermissionEntry e : ALL) {
            if (!out.contains(e.category)) out.add(e.category);
        }
        return out;
    }
    public static List<ZxPermissionEntry> filter(String query, String category) {
        String q = query == null ? "" : query.trim().toLowerCase();
        String c = category == null ? "All" : category;
        List<ZxPermissionEntry> out = new ArrayList<ZxPermissionEntry>();
        for (ZxPermissionEntry e : ALL) {
            if (!"All".equalsIgnoreCase(c) && !c.equalsIgnoreCase(e.category)) continue;
            if (!q.isEmpty() && !e.name.toLowerCase().contains(q) && !e.title.toLowerCase().contains(q) && !e.description.toLowerCase().contains(q)) continue;
            out.add(e);
        }
        return out;
    }
}
