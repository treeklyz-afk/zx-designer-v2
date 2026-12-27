package com.zxtemplates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Compiled JAR catalog of EXACTLY 10 curated, ready-to-use ZX Designer V2 app templates.
 */
public final class ZxTemplateCatalog {
    public static final String CATALOG_VERSION = "2.4.0";

    private static final List<TemplateDef> TEMPLATES = buildAll();

    private ZxTemplateCatalog() {}

    public static List<String> categories() {
        return Arrays.asList("All", "Starter", "Shop", "Auth", "Social", "Fintech", "Tools");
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
        if (id != null) {
            for (TemplateDef t : TEMPLATES) {
                if (t.id.equals(id)) return t;
            }
        }
        return TEMPLATES.get(0);
    }

    private static List<TemplateDef> buildAll() {
        List<TemplateDef> l = new ArrayList<TemplateDef>();

        // 1. Simple App (No Backend)
        l.add(new TemplateDef("SIMPLE_APP", "Simple App", "Starter",
                "Clean offline multi-screen starter app with Home, Settings & Profile. Zero backend setup.",
                "#00FF87", "#00E5FF", "SOLID", "#050709", "#0D2B1D", "No Backend", "com.zx.simpleapp", false, true, "NATIVE_JAVA")
                .backend("NONE")
                .widget("BANNER_CARD", "CARDS", "Welcome", "Hello from ZX Designer", "Tap Edit to customize your app", 20, 86, 320, 128)
                .widget("FEATURE_CARD", "CARDS", "Fast", "Offline Ready", "Instant local APK", 20, 230, 152, 96)
                .widget("FEATURE_CARD", "CARDS", "Clean", "Material 3", "Bold dark UI", 188, 230, 152, 96)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Get Started", "Open Dashboard", "", 20, 350, 320, 52));

        // 2. Shop App (No Backend)
        l.add(new TemplateDef("SHOP_OFFLINE", "Shop App (Offline)", "Shop",
                "Complete offline storefront with Hero Sale banner, Product cards, Cart button & Bottom Nav.",
                "#00FF87", "#00E5FF", "GRADIENT", "#050709", "#0E261C", "No Backend", "com.zx.shopoffline", false, true, "NATIVE_JAVA")
                .backend("NONE")
                .widget("BANNER_CARD", "CARDS", "Flash Sale", "Mega Drop • 50% OFF", "Local catalog • Fast checkout", 20, 84, 320, 138)
                .widget("PRODUCT_CARD", "CARDS", "Headset", "Pulse Pro Headset", "₹2,499 • In stock", 20, 238, 320, 108)
                .widget("PRODUCT_CARD", "CARDS", "Keyboard", "ZX Mechanical 65%", "₹3,999 • Free ship", 20, 360, 320, 108)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Cart", "View Cart (2)", "", 20, 488, 320, 52)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Shop,Deals,Cart,Account", "", 16, 628, 328, 58));

        // 3. Shop App + Firebase Backend
        l.add(new TemplateDef("SHOP_FIREBASE", "Shop App + Firebase", "Shop",
                "Live E-Commerce app pre-wired for Firebase Auth, Realtime DB products & Order tracking.",
                "#FF9100", "#FFD740", "GRADIENT", "#080605", "#24160A", "Firebase", "com.zx.shopfirebase", true, true, "NATIVE_JAVA")
                .backend("FIREBASE")
                .dep("com.google.code.gson:gson:2.11.0")
                .widget("BANNER_CARD", "CARDS", "Live Store", "Firebase Synced Store", "Real-time stock & orders", 20, 84, 320, 132)
                .widget("FIREBASE_DATA", "BACKEND", "Catalog", "Products Stream", "Path: /products", 20, 232, 320, 96)
                .widget("PRODUCT_CARD", "CARDS", "Featured", "Cloud Sneaker X1", "₹4,299 • Synced", 20, 344, 320, 104)
                .widget("FIREBASE_LOGIN", "BACKEND", "Account", "Customer Sign-In", "Firebase Auth Ready", 20, 464, 320, 82)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Shop,Orders,Cart,Profile", "", 16, 628, 328, 58));

        // 4. Login Page + Supabase / Firebase Backend
        l.add(new TemplateDef("LOGIN_BACKEND", "Login + Auth Backend", "Auth",
                "Modern Login & Sign-Up template supporting Supabase Auth or Firebase Auth out of the box.",
                "#00E5FF", "#00FF87", "GRADIENT", "#05070B", "#0B2430", "Supabase / FB", "com.zx.authapp", true, true, "NATIVE_JAVA")
                .backend("SUPABASE")
                .dep("com.squareup.okhttp3:okhttp:4.12.0")
                .widget("BANNER_CARD", "CARDS", "Brand", "Secure Access", "Sign in with Supabase or Firebase", 20, 86, 320, 122)
                .widget("INPUT", "BASIC", "Email", "Enter email address", "", 20, 228, 320, 50)
                .widget("INPUT", "BASIC", "Password", "Enter password", "", 20, 290, 320, 50)
                .widget("SUPABASE_LOGIN", "BACKEND", "Supabase Auth", "Sign In with Supabase", "Public anon key ready", 20, 358, 320, 82)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Register", "Create New Account", "", 20, 458, 320, 50));

        // 5. Social Chat App (Firebase)
        l.add(new TemplateDef("CHAT_FIREBASE", "Social Chat (Firebase)", "Social",
                "Real-time messenger UI with chat list, search bar, FAB & Firebase RTDB sync.",
                "#00E5FF", "#9C7BFF", "SOLID", "#050709", "#0B1F26", "Firebase", "com.zx.chatpulse", true, true, "NATIVE_JAVA")
                .backend("FIREBASE")
                .dep("com.google.firebase:firebase-database:21.0.0")
                .widget("INPUT", "BASIC", "Search Chats", "Search messages...", "", 20, 84, 320, 48)
                .widget("PROFILE_CARD", "CARDS", "Chat 1", "Aarav Sharma", "APK build ready! • 2m", 20, 148, 320, 96)
                .widget("PROFILE_CARD", "CARDS", "Chat 2", "Dev Team", "Template updated • 14m", 20, 256, 320, 96)
                .widget("FIREBASE_DATA", "BACKEND", "RTDB Sync", "Realtime Chat Stream", "Path: /messages", 20, 368, 320, 96)
                .widget("FLOATING_BUTTON", "PREMIUM", "New Chat", "+", "", 282, 548, 56, 56)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Chats,Calls,Status,You", "", 16, 628, 328, 58));

        // 6. Fintech Wallet (Jetpack Compose)
        l.add(new TemplateDef("PULSE_WALLET", "Fintech Wallet", "Fintech",
                "Glass balance card, instant transfer actions & transaction feed in Jetpack Compose M3.",
                "#9C7BFF", "#00E5FF", "GRADIENT", "#07060F", "#1A1236", "Compose", "com.zx.pulsewallet", true, true, "JETPACK_COMPOSE")
                .backend("NONE")
                .dep("com.google.code.gson:gson:2.11.0")
                .widget("GLASS_CARD", "PREMIUM", "Balance", "₹ 84,520.00", "Available Balance • ↑ 12.4%", 20, 86, 320, 126)
                .widget("FEATURE_CARD", "CARDS", "Send", "Send Money", "Instant UPI", 20, 228, 152, 96)
                .widget("FEATURE_CARD", "CARDS", "Scan", "Scan & Pay", "QR ready", 188, 228, 152, 96)
                .widget("BASIC_CARD", "CARDS", "Tx 1", "Cloud Hosting", "-₹1,240 • Today", 20, 342, 320, 76)
                .widget("BASIC_CARD", "CARDS", "Tx 2", "Client Payout", "+₹18,500 • Yesterday", 20, 430, 320, 76)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Home,Cards,Stats,More", "", 16, 628, 328, 58));

        // 7. Creator Portfolio (No Login)
        l.add(new TemplateDef("CREATOR_BIO", "Creator Bio", "Social",
                "No-login portfolio & link-in-bio app for creators, freelancers & indie developers.",
                "#FF9100", "#FFD740", "GRADIENT", "#090705", "#24160A", "No Login", "com.zx.creatorbio", false, false, "NATIVE_JAVA")
                .backend("NONE")
                .widget("PROFILE_CARD", "CARDS", "Hero Bio", "Raaz • Indie Dev", "Building Android apps & tools", 20, 80, 320, 128)
                .widget("GRADIENT_BUTTON", "PREMIUM", "YouTube", "Watch Tutorials", "", 20, 232, 320, 50)
                .widget("GRADIENT_BUTTON", "PREMIUM", "GitHub", "View Open Source", "", 20, 296, 320, 50)
                .widget("BASIC_CARD", "CARDS", "Contact", "Hire for Projects", "Available for freelance", 20, 368, 320, 88));

        // 8. Food Delivery App
        l.add(new TemplateDef("FOOD_DASH", "Food Dash", "Shop",
                "Restaurant delivery app with dish search, promo banner, category cards & orders nav.",
                "#FF5252", "#FFAB40", "SOLID", "#080605", "#1F120A", "REST API", "com.zx.fooddash", true, true, "NATIVE_JAVA")
                .backend("REST")
                .dep("com.squareup.okhttp3:okhttp:4.12.0")
                .widget("INPUT", "BASIC", "Search", "Search dishes or cafes...", "", 20, 84, 320, 48)
                .widget("BANNER_CARD", "CARDS", "Promo", "Flat ₹150 OFF", "Code: ZXFOOD • Free delivery", 20, 146, 320, 134)
                .widget("CATEGORY_CARD", "CARDS", "Pizza", "Pizza", "24 places", 20, 296, 152, 92)
                .widget("CATEGORY_CARD", "CARDS", "Burgers", "Burgers", "18 places", 188, 296, 152, 92)
                .widget("PRODUCT_CARD", "CARDS", "Top Pick", "Smoky Paneer Bowl", "₹249 • 22 min", 20, 404, 320, 104)
                .widget("CUSTOM_NAV", "PREMIUM", "Bottom Nav", "Home,Search,Orders,Profile", "", 16, 628, 328, 58));

        // 9. Courses & Quiz App
        l.add(new TemplateDef("LEARN_HUB", "Learn & Quiz Hub", "Starter",
                "Online course / LMS & quiz UI with progress bar, lessons & interactive resume CTA.",
                "#448AFF", "#00E5FF", "GRADIENT", "#05070B", "#0E1D38", "Education", "com.zx.learnhub", true, true, "NATIVE_JAVA")
                .backend("NONE")
                .dep("com.google.code.gson:gson:2.11.0")
                .widget("BANNER_CARD", "CARDS", "Course", "Android Studio Mastery", "Module 4 of 12 • 35% done", 20, 88, 320, 138)
                .widget("PROGRESS", "BASIC", "Course Progress", "35", "", 20, 240, 320, 16)
                .widget("BASIC_CARD", "CARDS", "Lesson 1", "Material 3 Layouts", "18 min video", 20, 276, 320, 78)
                .widget("BASIC_CARD", "CARDS", "Lesson 2", "Logic Blocks & Actions", "24 min video", 20, 366, 320, 78)
                .widget("GRADIENT_BUTTON", "PREMIUM", "Resume", "Continue Learning", "", 20, 468, 320, 52));

        // 10. Task & Notes Manager (Offline Local)
        l.add(new TemplateDef("TASK_FLOW", "Task & Notes Flow", "Tools",
                "Simple offline daily task & habit checklist with switches, progress bar & Add FAB.",
                "#00FF87", "#00C853", "SOLID", "#050709", "#0D2418", "Offline", "com.zx.taskflow", false, false, "NATIVE_JAVA")
                .backend("NONE")
                .widget("BASIC_CARD", "CARDS", "Summary", "Today's Focus", "3 of 5 tasks completed", 20, 84, 320, 86)
                .widget("PROGRESS", "BASIC", "Done", "60", "", 20, 184, 320, 16)
                .widget("SWITCH", "BASIC", "Task 1", "Design Home Screen", "true", 20, 222, 320, 48)
                .widget("SWITCH", "BASIC", "Task 2", "Configure Backend", "true", 20, 280, 320, 48)
                .widget("SWITCH", "BASIC", "Task 3", "Build & Install APK", "false", 20, 338, 320, 48)
                .widget("FLOATING_BUTTON", "PREMIUM", "Add Task", "+", "", 282, 548, 56, 56));

        return l;
    }
}
