package com.zxdesigner.activity;

import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxWidgetSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory for starter activity templates (Splash, Login, Register, Dashboard, Settings, Profile, Blank, Custom).
 */
public final class ActivityTemplates {
    private ActivityTemplates() {}

    public static String[] getActivityTypes() {
        return new String[]{
                ZxActivitySpec.TYPE_BLANK,
                ZxActivitySpec.TYPE_LOGIN,
                ZxActivitySpec.TYPE_REGISTER,
                ZxActivitySpec.TYPE_DASHBOARD,
                ZxActivitySpec.TYPE_SETTINGS,
                ZxActivitySpec.TYPE_PROFILE,
                ZxActivitySpec.TYPE_CUSTOM
        };
    }

    public static ZxActivitySpec createByType(String name, String displayTitle, String type, boolean isStart) {
        ZxActivitySpec act = new ZxActivitySpec(name, displayTitle, type, isStart);
        switch (type) {
            case ZxActivitySpec.TYPE_SPLASH:
                populateSplash(act);
                break;
            case ZxActivitySpec.TYPE_LOGIN:
                populateLogin(act);
                break;
            case ZxActivitySpec.TYPE_REGISTER:
                populateRegister(act);
                break;
            case ZxActivitySpec.TYPE_DASHBOARD:
                populateDashboard(act);
                break;
            case ZxActivitySpec.TYPE_SETTINGS:
                populateSettings(act);
                break;
            case ZxActivitySpec.TYPE_PROFILE:
                populateProfile(act);
                break;
            default:
                // Blank / Custom starts clean with a single header text
                ZxWidgetSpec title = new ZxWidgetSpec("TEXT", "BASIC", displayTitle, 24, 56, 312, 42);
                title.setProp("text", displayTitle);
                title.setProp("fontSize", "24");
                title.setProp("fontWeight", "BOLD");
                title.setProp("color", "#F5F7FA");
                title.setProp("align", "LEFT");
                act.widgets.add(title);
                break;
        }
        return act;
    }

    public static List<ZxActivitySpec> createDefaultProjectActivities() {
        List<ZxActivitySpec> list = new ArrayList<>();
        ZxActivitySpec splash = createByType("SplashActivity", "Splash", ZxActivitySpec.TYPE_SPLASH, true);
        ZxActivitySpec login = createByType("LoginActivity", "Login", ZxActivitySpec.TYPE_LOGIN, false);
        ZxActivitySpec register = createByType("RegisterActivity", "Register", ZxActivitySpec.TYPE_REGISTER, false);
        ZxActivitySpec home = createByType("HomeActivity", "Home", ZxActivitySpec.TYPE_DASHBOARD, false);
        ZxActivitySpec settings = createByType("SettingsActivity", "Settings", ZxActivitySpec.TYPE_SETTINGS, false);
        ZxActivitySpec profile = createByType("ProfileActivity", "Profile", ZxActivitySpec.TYPE_PROFILE, false);

        splash.defaultNavTargetId = home.id;
        // Wire starter login button to Home
        for (ZxWidgetSpec w : login.widgets) {
            if ("GRADIENT_BUTTON".equals(w.type) || "BUTTON".equals(w.type)) {
                w.action = new ZxActionSpec(ZxActionSpec.OPEN_ACTIVITY, home.id);
            }
        }
        // Wire starter splash CTA
        for (ZxWidgetSpec w : splash.widgets) {
            if ("ANIMATED_BUTTON".equals(w.type)) {
                w.action = new ZxActionSpec(ZxActionSpec.OPEN_ACTIVITY, home.id);
            }
        }
        // Wire register CTA to Home
        for (ZxWidgetSpec w : register.widgets) {
            if ("GRADIENT_BUTTON".equals(w.type)) {
                w.action = new ZxActionSpec(ZxActionSpec.OPEN_ACTIVITY, home.id);
            }
        }
        // Wire home buttons
        for (ZxWidgetSpec w : home.widgets) {
            if ("Profile".equals(w.label)) {
                w.action = new ZxActionSpec(ZxActionSpec.OPEN_ACTIVITY, profile.id);
            }
        }

        list.add(splash);
        list.add(login);
        list.add(register);
        list.add(home);
        list.add(settings);
        list.add(profile);
        return list;
    }

    private static void populateSplash(ZxActivitySpec act) {
        ZxWidgetSpec badge = new ZxWidgetSpec("ICON", "BASIC", "Logo", 140, 210, 80, 80);
        badge.setProp("iconName", "bolt");
        badge.setProp("color", "#00FF87");
        badge.setProp("bgColor", "#0E2A1E");
        badge.setProp("radius", "24");
        act.widgets.add(badge);

        ZxWidgetSpec title = new ZxWidgetSpec("TEXT", "BASIC", "App Title", 30, 310, 300, 44);
        title.setProp("text", "My Awesome App");
        title.setProp("fontSize", "26");
        title.setProp("fontWeight", "BOLD");
        title.setProp("color", "#FFFFFF");
        title.setProp("align", "CENTER");
        act.widgets.add(title);

        ZxWidgetSpec sub = new ZxWidgetSpec("TEXT", "BASIC", "Tagline", 40, 358, 280, 28);
        sub.setProp("text", "Designed with ZX Designer v2");
        sub.setProp("fontSize", "13");
        sub.setProp("color", "#9AA4B2");
        sub.setProp("align", "CENTER");
        act.widgets.add(sub);

        ZxWidgetSpec prog = new ZxWidgetSpec("PROGRESS", "BASIC", "Loader", 110, 420, 140, 16);
        prog.setProp("color", "#00FF87");
        prog.setProp("progress", "65");
        act.widgets.add(prog);

        ZxWidgetSpec btn = new ZxWidgetSpec("ANIMATED_BUTTON", "PREMIUM", "Get Started", 70, 560, 220, 50);
        btn.setProp("text", "Get Started");
        btn.setProp("bgColor", "#00FF87");
        btn.setProp("textColor", "#04120A");
        btn.setProp("radius", "16");
        act.widgets.add(btn);
    }

    private static void populateLogin(ZxActivitySpec act) {
        ZxWidgetSpec h = new ZxWidgetSpec("TEXT", "BASIC", "Heading", 24, 92, 312, 40);
        h.setProp("text", "Welcome Back");
        h.setProp("fontSize", "26");
        h.setProp("fontWeight", "BOLD");
        h.setProp("color", "#FFFFFF");
        act.widgets.add(h);

        ZxWidgetSpec sub = new ZxWidgetSpec("TEXT", "BASIC", "Subtitle", 24, 134, 312, 26);
        sub.setProp("text", "Sign in to continue");
        sub.setProp("fontSize", "14");
        sub.setProp("color", "#8E96A4");
        act.widgets.add(sub);

        ZxWidgetSpec email = new ZxWidgetSpec("INPUT", "BASIC", "Email", 24, 210, 312, 52);
        email.setProp("hint", "Email address");
        email.setProp("inputType", "EMAIL");
        email.setProp("required", "true");
        act.widgets.add(email);

        ZxWidgetSpec pass = new ZxWidgetSpec("INPUT", "BASIC", "Password", 24, 280, 312, 52);
        pass.setProp("hint", "Password");
        pass.setProp("inputType", "PASSWORD");
        pass.setProp("required", "true");
        pass.setProp("passwordToggle", "true");
        act.widgets.add(pass);

        ZxWidgetSpec loginBtn = new ZxWidgetSpec("GRADIENT_BUTTON", "PREMIUM", "Login", 24, 366, 312, 52);
        loginBtn.setProp("text", "Sign In");
        loginBtn.setProp("gradientStart", "#00FF87");
        loginBtn.setProp("gradientEnd", "#00E5FF");
        loginBtn.setProp("textColor", "#04120A");
        loginBtn.setProp("radius", "14");
        act.widgets.add(loginBtn);
    }

    private static void populateRegister(ZxActivitySpec act) {
        ZxWidgetSpec h = new ZxWidgetSpec("TEXT", "BASIC", "Heading", 24, 80, 312, 40);
        h.setProp("text", "Create Account");
        h.setProp("fontSize", "26");
        h.setProp("fontWeight", "BOLD");
        h.setProp("color", "#FFFFFF");
        act.widgets.add(h);

        ZxWidgetSpec name = new ZxWidgetSpec("INPUT", "BASIC", "Full Name", 24, 150, 312, 50);
        name.setProp("hint", "Full name");
        name.setProp("required", "true");
        act.widgets.add(name);

        ZxWidgetSpec email = new ZxWidgetSpec("INPUT", "BASIC", "Email", 24, 214, 312, 50);
        email.setProp("hint", "Email address");
        email.setProp("inputType", "EMAIL");
        email.setProp("required", "true");
        act.widgets.add(email);

        ZxWidgetSpec pass = new ZxWidgetSpec("INPUT", "BASIC", "Password", 24, 278, 312, 50);
        pass.setProp("hint", "Password");
        pass.setProp("inputType", "PASSWORD");
        pass.setProp("passwordToggle", "true");
        act.widgets.add(pass);

        ZxWidgetSpec btn = new ZxWidgetSpec("GRADIENT_BUTTON", "PREMIUM", "Sign Up", 24, 360, 312, 52);
        btn.setProp("text", "Create Account");
        btn.setProp("gradientStart", "#00FF87");
        btn.setProp("gradientEnd", "#00C853");
        btn.setProp("textColor", "#04120A");
        btn.setProp("radius", "14");
        act.widgets.add(btn);
    }

    private static void populateDashboard(ZxActivitySpec act) {
        ZxWidgetSpec title = new ZxWidgetSpec("TEXT", "BASIC", "Header", 20, 44, 230, 34);
        title.setProp("text", "Discover");
        title.setProp("fontSize", "22");
        title.setProp("fontWeight", "BOLD");
        title.setProp("color", "#FFFFFF");
        act.widgets.add(title);

        ZxWidgetSpec banner = new ZxWidgetSpec("BANNER_CARD", "CARDS", "Hero Banner", 20, 96, 320, 148);
        banner.setProp("title", "Featured Launch");
        banner.setProp("subtitle", "Tap to customize banner image & action");
        banner.setProp("bgColor", "#10241A");
        banner.setProp("radius", "16");
        act.widgets.add(banner);

        ZxWidgetSpec c1 = new ZxWidgetSpec("FEATURE_CARD", "CARDS", "Quick Stats", 20, 264, 152, 118);
        c1.setProp("title", "Analytics");
        c1.setProp("subtitle", "+24% growth");
        c1.setProp("bgColor", "#14181F");
        c1.setProp("radius", "14");
        act.widgets.add(c1);

        ZxWidgetSpec c2 = new ZxWidgetSpec("FEATURE_CARD", "CARDS", "Activity", 188, 264, 152, 118);
        c2.setProp("title", "Projects");
        c2.setProp("subtitle", "6 active");
        c2.setProp("bgColor", "#14181F");
        c2.setProp("radius", "14");
        act.widgets.add(c2);

        ZxWidgetSpec cta = new ZxWidgetSpec("GRADIENT_BUTTON", "PREMIUM", "Profile", 20, 404, 320, 52);
        cta.setProp("text", "Open Profile");
        cta.setProp("gradientStart", "#00FF87");
        cta.setProp("gradientEnd", "#00C853");
        cta.setProp("textColor", "#04120A");
        cta.setProp("radius", "14");
        act.widgets.add(cta);

        ZxWidgetSpec nav = new ZxWidgetSpec("CUSTOM_NAV", "PREMIUM", "Bottom Nav", 16, 628, 328, 60);
        nav.setProp("items", "Home,Explore,Saved,Profile");
        nav.setProp("bgColor", "#12151B");
        nav.setProp("accentColor", "#00FF87");
        nav.setProp("radius", "20");
        act.widgets.add(nav);
    }

    private static void populateSettings(ZxActivitySpec act) {
        ZxWidgetSpec title = new ZxWidgetSpec("TEXT", "BASIC", "Title", 20, 48, 320, 36);
        title.setProp("text", "Settings");
        title.setProp("fontSize", "24");
        title.setProp("fontWeight", "BOLD");
        title.setProp("color", "#FFFFFF");
        act.widgets.add(title);

        ZxWidgetSpec sw1 = new ZxWidgetSpec("SWITCH", "BASIC", "Notifications", 20, 110, 320, 48);
        sw1.setProp("text", "Push Notifications");
        sw1.setProp("checked", "true");
        act.widgets.add(sw1);

        ZxWidgetSpec div = new ZxWidgetSpec("DIVIDER", "BASIC", "Divider", 20, 170, 320, 12);
        div.setProp("color", "#262B35");
        act.widgets.add(div);

        ZxWidgetSpec sw2 = new ZxWidgetSpec("SWITCH", "BASIC", "Dark Mode", 20, 192, 320, 48);
        sw2.setProp("text", "Dark Mode");
        sw2.setProp("checked", "true");
        act.widgets.add(sw2);

        ZxWidgetSpec card = new ZxWidgetSpec("BASIC_CARD", "CARDS", "About", 20, 268, 320, 92);
        card.setProp("title", "App Version");
        card.setProp("subtitle", "v1.0.0 • Built with ZX Designer");
        card.setProp("bgColor", "#14181F");
        card.setProp("radius", "14");
        act.widgets.add(card);
    }

    private static void populateProfile(ZxActivitySpec act) {
        ZxWidgetSpec pc = new ZxWidgetSpec("PROFILE_CARD", "CARDS", "User Profile", 20, 60, 320, 160);
        pc.setProp("title", "Alex Rivera");
        pc.setProp("subtitle", "Pro App Creator");
        pc.setProp("bgColor", "#13171D");
        pc.setProp("radius", "18");
        act.widgets.add(pc);

        ZxWidgetSpec card = new ZxWidgetSpec("GLASS_CARD", "PREMIUM", "Stats", 20, 240, 320, 110);
        card.setProp("title", "12 Published Apps");
        card.setProp("subtitle", "4.9★ average rating");
        card.setProp("radius", "16");
        act.widgets.add(card);

        ZxWidgetSpec btn = new ZxWidgetSpec("BUTTON", "BASIC", "Back Home", 20, 378, 320, 48);
        btn.setProp("text", "Go Back");
        btn.setProp("bgColor", "#1F2630");
        btn.setProp("textColor", "#00FF87");
        btn.setProp("radius", "12");
        btn.action = new ZxActionSpec(ZxActionSpec.GO_BACK, "");
        act.widgets.add(btn);
    }
}
