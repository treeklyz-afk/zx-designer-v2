package com.zxtemplates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Compiled JAR catalog of 14 ready-to-use ZX Designer V2 app templates.
 */
public final class ZxTemplateCatalog {
    public static final String CATALOG_VERSION = "2.2.0";

    private static final List<TemplateDef> TEMPLATES = buildAll();

    private ZxTemplateCatalog() {}

    public static List<String> categories() {
        return Arrays.asList("All", "Starter", "Store", "Fintech", "Social", "Media", "Tools");
    }

    public static List<TemplateDef> all() {
        return TEMPLATES;
    }

    public static List<TemplateDef> byCategory(String cat) {
        if (cat == null || "All".equalsIgnoreCase(cat)) return TEMPLATES;
        List<TemplateDef> out = new ArrayList<TemplateDef>();
        for (TemplateDef t : TEMPLATES) {
            if (cat.equalsIgnoreCase(t.category)) out.add(t);
        }
        return out;
    }

    public static TemplateDef find(String id) {
        for (TemplateDef t : TEMPLATES) {
            if (t.id.equals(id)) return t;
        }
        return TEMPLATES.get(0);
    }

    private static List<TemplateDef> buildAll() {
        List<TemplateDef> l = new ArrayList<TemplateDef>();

        l.add(new TemplateDef("CLEAN_STARTER", "Clean Starter", "Starter",
                "Balanced dark neon multi-screen base with Splash, Auth, Home, Settings & Profile.",
                "#00FF87", "#00E5FF", "SOLID", "#050709", "#0D2B1D", "6 Screens", "com.zx.starter", true, true, "NATIVE_JAVA"));

        l.add(new TemplateDef("NEON_STORE", "Neon Store", "Store",
                "E-commerce storefront with Hero Banner, Product Cards, Flash Deal & Bottom Nav.",
                "#00FF87", "#00E5FF", "GRADIENT", "#050709", "#0E261C", "E-Commerce", "com.zx.neonstore", true, true, "NATIVE_JAVA")
                .dep("com.google.code.gson:gson:2.11.0")
                .widget("BANNER_CARD", "CARDS", "Flash Sale", "Mega Drop • 50% OFF", "Limited cyber collection", 20, 88, 320, 142)
                .widget("PRODUCT_CARD", "CARDS", "Headset", "Pulse Pro Headset", "₹2,499 • In stock", 20, 246, 320, 108)
                .widget("PRODUCT_CARD", "CARDS", "Keyboard", "ZX Mechanical 65%", "₹3,999 • Free ship", 20, 368, 320, 108)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Checkout", "View Cart (2)", "", 20, 496, 320, 50)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Shop,Deals,Cart,Account", "", 16, 628, 328, 58));

        l.add(new TemplateDef("FOOD_DASH", "Food Dash", "Store",
                "Restaurant & delivery UI with search bar, offers banner & category cards.",
                "#FF9100", "#FF5252", "SOLID", "#080605", "#1F120A", "Delivery", "com.zx.fooddash", true, true, "NATIVE_JAVA")
                .dep("com.squareup.okhttp3:okhttp:4.12.0")
                .widget("INPUT", "BASIC", "Search", "Search dishes or cafes...", "", 20, 84, 320, 48)
                .widget("BANNER_CARD", "CARDS", "Promo", "Flat ₹150 OFF", "Code: ZXFOOD • Free delivery", 20, 146, 320, 134)
                .widget("CATEGORY_CARD", "CARDS", "Pizza", "Pizza", "24 places", 20, 296, 152, 92)
                .widget("CATEGORY_CARD", "CARDS", "Burgers", "Burgers", "18 places", 188, 296, 152, 92)
                .widget("PRODUCT_CARD", "CARDS", "Top Pick", "Smoky Paneer Bowl", "₹249 • 22 min", 20, 404, 320, 104)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Home,Search,Orders,Profile", "", 16, 628, 328, 58));

        l.add(new TemplateDef("PULSE_WALLET", "Pulse Wallet", "Fintech",
                "Fintech balance card, quick transfer actions, analytics & transaction feed.",
                "#9C7BFF", "#00E5FF", "GRADIENT", "#07060F", "#1A1236", "Fintech", "com.zx.pulsewallet", true, true, "JETPACK_COMPOSE")
                .dep("com.google.code.gson:gson:2.11.0")
                .widget("GLASS_CARD", "PREMIUM", "Balance", "₹ 84,520.00", "Available Balance • ↑ 12.4%", 20, 86, 320, 126)
                .widget("FEATURE_CARD", "CARDS", "Send", "Send Money", "Instant UPI", 20, 228, 152, 96)
                .widget("FEATURE_CARD", "CARDS", "Scan", "Scan & Pay", "QR ready", 188, 228, 152, 96)
                .widget("BASIC_CARD", "CARDS", "Tx 1", "AWS Cloud", "-₹1,240 • Today", 20, 342, 320, 76)
                .widget("BASIC_CARD", "CARDS", "Tx 2", "Client Payout", "+₹18,500 • Yesterday", 20, 430, 320, 76)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Home,Cards,Stats,More", "", 16, 628, 328, 58));

        l.add(new TemplateDef("CHAT_PULSE", "Chat Pulse", "Social",
                "Modern real-time messenger UI with conversation list & Firebase auth module.",
                "#00E5FF", "#00FF87", "SOLID", "#050709", "#0B1F26", "Messaging", "com.zx.chatpulse", true, true, "NATIVE_JAVA")
                .dep("com.google.firebase:firebase-database:21.0.0")
                .widget("INPUT", "BASIC", "Search Chats", "Search messages...", "", 20, 84, 320, 48)
                .widget("PROFILE_CARD", "CARDS", "Chat 1", "Aarav Sharma", "Sent the APK build! • 2m", 20, 148, 320, 96)
                .widget("PROFILE_CARD", "CARDS", "Chat 2", "Dev Team", "New template pushed • 14m", 20, 256, 320, 96)
                .widget("FIREBASE_DATA", "BACKEND", "RTDB Sync", "Realtime Chat Stream", "Path: /messages", 20, 368, 320, 96)
                .widget("FLOATING_BUTTON", "PREMIUM", "New Chat", "+", "", 282, 548, 56, 56)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Chats,Calls,Status,You", "", 16, 628, 328, 58));

        l.add(new TemplateDef("CREATOR_BIO", "Creator Bio", "Social",
                "No-login portfolio & link-in-bio app for creators, freelancers & developers.",
                "#FF9100", "#FFD740", "GRADIENT", "#090705", "#24160A", "No Login", "com.zx.creatorbio", false, false, "NATIVE_JAVA")
                .widget("PROFILE_CARD", "CARDS", "Hero Bio", "Raaz • Indie Dev", "Building mobile apps & tools", 20, 80, 320, 128)
                .widget("GRADIENT_BUTTON", "PREMIUM", "YouTube", "Watch Tutorials", "", 20, 232, 320, 50)
                .widget("GRADIENT_BUTTON", "PREMIUM", "GitHub", "View Open Source", "", 20, 296, 320, 50)
                .widget("BASIC_CARD", "CARDS", "Contact", "Hire for Projects", "Available for freelance", 20, 368, 320, 88));

        l.add(new TemplateDef("SOUND_WAVE", "Sound Wave", "Media",
                "Sleek dark music streaming player with album banner, progress & playlist cards.",
                "#00FF87", "#9C7BFF", "GRADIENT", "#050709", "#160F29", "Music", "com.zx.soundwave", true, true, "NATIVE_JAVA")
                .widget("PREMIUM_BANNER", "PREMIUM", "Now Playing", "Midnight Drive", "Synthwave • 02:14 / 03:48", 20, 92, 320, 182)
                .widget("PROGRESS", "BASIC", "Seekbar", "60", "", 20, 294, 320, 18)
                .widget("BASIC_CARD", "CARDS", "Track 1", "Neon Horizon", "3:12 • Played 1.2M", 20, 336, 320, 76)
                .widget("BASIC_CARD", "CARDS", "Track 2", "Cyber Rain", "4:05 • Top Pick", 20, 424, 320, 76)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Home,Search,Library,You", "", 16, 628, 328, 58));

        l.add(new TemplateDef("FIT_PRO", "Fit Pro", "Tools",
                "Workout & step tracker with daily ring stats, switch reminders & plans.",
                "#00FF87", "#448AFF", "SOLID", "#040806", "#0A1E15", "Fitness", "com.zx.fitpro", true, false, "JETPACK_COMPOSE")
                .widget("BANNER_CARD", "CARDS", "Goal", "7,840 / 10,000 Steps", "78% of daily goal complete", 20, 84, 320, 132)
                .widget("PROGRESS", "BASIC", "Goal Bar", "78", "", 20, 230, 320, 16)
                .widget("FEATURE_CARD", "CARDS", "Calories", "482 kcal", "Burned today", 20, 266, 152, 96)
                .widget("FEATURE_CARD", "CARDS", "Active", "46 min", "Workout time", 188, 266, 152, 96)
                .widget("SWITCH", "BASIC", "Reminder", "Daily Workout Reminder", "true", 20, 384, 320, 48)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Start", "Start Workout", "", 20, 456, 320, 50));

        l.add(new TemplateDef("LEARN_HUB", "Learn Hub", "Media",
                "Online course / LMS app with progress bars, lesson cards & quizzes.",
                "#448AFF", "#00E5FF", "GRADIENT", "#05070B", "#0E1D38", "Education", "com.zx.learnhub", true, true, "NATIVE_JAVA")
                .dep("com.google.code.gson:gson:2.11.0")
                .widget("BANNER_CARD", "CARDS", "Course", "Android Compose Pro", "Module 4 of 12 • 35% done", 20, 88, 320, 138)
                .widget("PROGRESS", "BASIC", "Course Progress", "35", "", 20, 240, 320, 16)
                .widget("BASIC_CARD", "CARDS", "Lesson 1", "Layouts & Material 3", "18 min video", 20, 276, 320, 78)
                .widget("BASIC_CARD", "CARDS", "Lesson 2", "State & Navigation", "24 min video", 20, 366, 320, 78)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Resume", "Continue Learning", "", 20, 468, 320, 50));

        l.add(new TemplateDef("NEWS_FLASH", "News Flash", "Media",
                "Clean breaking news reader with top story banner, REST API feed & categories.",
                "#FF5252", "#FFAB40", "SOLID", "#070709", "#1A0E10", "News", "com.zx.newsflash", false, true, "NATIVE_JAVA")
                .dep("com.squareup.okhttp3:okhttp:4.12.0")
                .widget("BANNER_CARD", "CARDS", "Headline", "Top Story Today", "Tech, AI & Android updates", 20, 84, 320, 148)
                .widget("API_DATA", "BACKEND", "Feed", "News REST API", "GET /v1/headlines", 20, 248, 320, 102)
                .widget("CATEGORY_CARD", "CARDS", "Tech", "Tech", "42 stories", 20, 366, 152, 88)
                .widget("CATEGORY_CARD", "CARDS", "Sports", "Sports", "19 stories", 188, 366, 152, 88)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Top,Topics,Saved,Settings", "", 16, 628, 328, 58));

        l.add(new TemplateDef("TRIP_MATE", "Trip Mate", "Store",
                "Travel booking & itinerary app with destination cards & trip checklist.",
                "#00E5FF", "#448AFF", "GRADIENT", "#04080C", "#0B2430", "Travel", "com.zx.tripmate", true, true, "JETPACK_COMPOSE")
                .widget("INPUT", "BASIC", "Dest", "Where are you going?", "", 20, 84, 320, 48)
                .widget("IMAGE_CARD", "CARDS", "Goa", "Goa Weekend Escape", "₹5,999 • 3D / 2N", 20, 148, 320, 150)
                .widget("PRODUCT_CARD", "CARDS", "Manali", "Manali Snow Retreat", "₹8,499 • 4D / 3N", 20, 314, 320, 108)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Book", "Search Flights & Hotels", "", 20, 444, 320, 50));

        l.add(new TemplateDef("TASK_FLOW", "Task Flow", "Tools",
                "Simple daily task & habit checklist with switches, progress & add FAB.",
                "#00FF87", "#00C853", "SOLID", "#050709", "#0D2418", "Productivity", "com.zx.taskflow", false, false, "NATIVE_JAVA")
                .widget("BASIC_CARD", "CARDS", "Summary", "Today's Focus", "3 of 5 tasks completed", 20, 84, 320, 86)
                .widget("PROGRESS", "BASIC", "Done", "60", "", 20, 184, 320, 16)
                .widget("SWITCH", "BASIC", "Task 1", "Design Home Screen", "true", 20, 222, 320, 48)
                .widget("SWITCH", "BASIC", "Task 2", "Connect Firebase Auth", "true", 20, 280, 320, 48)
                .widget("SWITCH", "BASIC", "Task 3", "Build & Test APK", "false", 20, 338, 320, 48)
                .widget("FLOATING_BUTTON", "PREMIUM", "Add Task", "+", "", 282, 548, 56, 56));

        l.add(new TemplateDef("SMART_HOME", "Smart Home", "Tools",
                "IoT room controller with toggles for lights, AC, security & energy banner.",
                "#00E5FF", "#9C7BFF", "GRADIENT", "#05070B", "#0E202B", "IoT", "com.zx.smarthome", true, false, "NATIVE_JAVA")
                .widget("BANNER_CARD", "CARDS", "Energy", "Energy Usage: 4.2 kWh", "All devices nominal", 20, 84, 320, 126)
                .widget("SWITCH", "BASIC", "Light", "Living Room Lights", "true", 20, 228, 320, 48)
                .widget("SWITCH", "BASIC", "AC", "Bedroom AC (24°C)", "false", 20, 286, 320, 48)
                .widget("SWITCH", "BASIC", "Lock", "Main Door Lock", "true", 20, 344, 320, 48)
                .widget("API_DATA", "BACKEND", "MQTT", "IoT Device Status", "GET /api/devices", 20, 412, 320, 96));

        l.add(new TemplateDef("QUIZ_MASTER", "Quiz Master", "Starter",
                "Trivia quiz game UI with score banner, answer buttons & leaderboard.",
                "#FFD740", "#FF9100", "GRADIENT", "#090805", "#291E08", "Game UI", "com.zx.quizmaster", false, true, "NATIVE_JAVA")
                .widget("BANNER_CARD", "CARDS", "Score", "Score: 1,250 XP", "Streak: 6 correct!", 20, 84, 320, 120)
                .widget("BASIC_CARD", "CARDS", "Q", "Which language builds Android Compose?", "Choose 1 option", 20, 220, 320, 88)
                .widget("BUTTON", "BASIC", "A", "A. Kotlin", "", 20, 326, 320, 48)
                .widget("BUTTON", "BASIC", "B", "B. Ruby", "", 20, 384, 320, 48)
                .widget("BUTTON", "BASIC", "C", "C. PHP", "", 20, 442, 320, 48));

        return l;
    }
}
