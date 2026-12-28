package com.zxdesigner.widget;

import com.zxdesigner.model.ZxWidgetSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reusable registry defining all ZX Designer widgets across BASIC, CARDS, PREMIUM, BACKEND, and LAYOUT.
 */
public final class WidgetRegistry {
    public static final String CAT_BASIC = "BASIC";
    public static final String CAT_CARDS = "CARDS";
    public static final String CAT_PREMIUM = "PREMIUM";
    public static final String CAT_BACKEND = "BACKEND";
    public static final String CAT_LAYOUT = "LAYOUT";

    public static class WidgetMeta {
        public final String type;
        public final String category;
        public final String label;
        public final String shortGlyph;
        public final float defaultW;
        public final float defaultH;
        public final String accentHex;

        public WidgetMeta(String type, String category, String label, String shortGlyph,
                          float defaultW, float defaultH, String accentHex) {
            this.type = type;
            this.category = category;
            this.label = label;
            this.shortGlyph = shortGlyph;
            this.defaultW = defaultW;
            this.defaultH = defaultH;
            this.accentHex = accentHex;
        }
    }

    private static final List<WidgetMeta> ALL = Arrays.asList(
            // BASIC (8)
            new WidgetMeta("TEXT", CAT_BASIC, "Text", "T", 200, 38, "#00FF87"),
            new WidgetMeta("IMAGE", CAT_BASIC, "Image", "IMG", 160, 120, "#00E5FF"),
            new WidgetMeta("ICON", CAT_BASIC, "Icon", "★", 56, 56, "#FFD740"),
            new WidgetMeta("BUTTON", CAT_BASIC, "Button", "BTN", 180, 48, "#00FF87"),
            new WidgetMeta("INPUT", CAT_BASIC, "Input", "IN", 280, 50, "#90CAF9"),
            new WidgetMeta("DIVIDER", CAT_BASIC, "Divider", "—", 300, 12, "#607D8B"),
            new WidgetMeta("PROGRESS", CAT_BASIC, "Progress", "▓▓", 200, 18, "#00FF87"),
            new WidgetMeta("SWITCH", CAT_BASIC, "Switch", "◐", 260, 44, "#00FF87"),
            new WidgetMeta("CHECKBOX", CAT_BASIC, "Checkbox", "☑", 260, 44, "#00FF87"),
            new WidgetMeta("RADIO", CAT_BASIC, "Radio", "◉", 260, 44, "#00E5FF"),
            new WidgetMeta("SEEKBAR", CAT_BASIC, "SeekBar", "—●—", 280, 40, "#FFD740"),
            new WidgetMeta("RATING", CAT_BASIC, "Rating", "★", 220, 44, "#FFAB40"),

            // CARDS (7)
            new WidgetMeta("BASIC_CARD", CAT_CARDS, "Basic Card", "▢", 300, 100, "#00FF87"),
            new WidgetMeta("BANNER_CARD", CAT_CARDS, "Banner Card", "▣", 320, 148, "#00E5FF"),
            new WidgetMeta("IMAGE_CARD", CAT_CARDS, "Image Card", "◧", 280, 160, "#40C4FF"),
            new WidgetMeta("PROFILE_CARD", CAT_CARDS, "Profile Card", "◎", 320, 140, "#B388FF"),
            new WidgetMeta("PRODUCT_CARD", CAT_CARDS, "Product Card", "◇", 300, 130, "#FFAB40"),
            new WidgetMeta("FEATURE_CARD", CAT_CARDS, "Feature Card", "✦", 160, 118, "#00FF87"),
            new WidgetMeta("CATEGORY_CARD", CAT_CARDS, "Category", "⊞", 150, 96, "#FF6E40"),
            new WidgetMeta("CAROUSEL", CAT_CARDS, "Carousel", "▶▶", 320, 150, "#00E5FF"),
            new WidgetMeta("LIST_VIEW", CAT_CARDS, "List View", "☰", 320, 180, "#90CAF9"),
            new WidgetMeta("GRID_VIEW", CAT_CARDS, "Grid View", "▦", 320, 170, "#FF6E40"),

            // PREMIUM (6)
            new WidgetMeta("HEADER", CAT_PREMIUM, "App Header", "▬", 328, 56, "#00FF87"),
            new WidgetMeta("MENU_DRAWER", CAT_PREMIUM, "Side Menu", "☰", 300, 300, "#00E5FF"),
            new WidgetMeta("BOTTOM_NAV", CAT_PREMIUM, "Bottom Nav", "▼", 328, 60, "#B388FF"),
            new WidgetMeta("TABS", CAT_PREMIUM, "Tabs", "▭▭", 320, 130, "#FFD740"),
            new WidgetMeta("SEARCH_BAR", CAT_PREMIUM, "Search Bar", "⌕", 320, 52, "#40C4FF"),
            new WidgetMeta("GRADIENT_BUTTON", CAT_PREMIUM, "Grad Btn", "◈", 260, 52, "#00FF87"),
            new WidgetMeta("ANIMATED_BUTTON", CAT_PREMIUM, "Anim Btn", "⚡", 220, 50, "#00E5FF"),
            new WidgetMeta("GLASS_CARD", CAT_PREMIUM, "Glass Card", "◇", 310, 112, "#B388FF"),
            new WidgetMeta("PREMIUM_BANNER", CAT_PREMIUM, "Pro Banner", "♛", 320, 144, "#FFD740"),
            new WidgetMeta("FLOATING_BUTTON", CAT_PREMIUM, "FAB", "＋", 58, 58, "#00FF87"),
            new WidgetMeta("CUSTOM_NAV", CAT_PREMIUM, "Custom Nav", "⋯", 328, 60, "#00E5FF"),
            new WidgetMeta("FORM", CAT_PREMIUM, "Form", "▤", 320, 220, "#00FF87"),
            new WidgetMeta("LOGIN_FORM", CAT_PREMIUM, "Login Form", "🔑", 320, 240, "#FFAB40"),

            // BACKEND (5)
            new WidgetMeta("FIREBASE_LOGIN", CAT_BACKEND, "FB Login", "🔥", 300, 118, "#FF9100"),
            new WidgetMeta("FIREBASE_DATA", CAT_BACKEND, "FB Data", "DB", 300, 108, "#FFAB40"),
            new WidgetMeta("SUPABASE_LOGIN", CAT_BACKEND, "SB Login", "⚡", 300, 118, "#00FF87"),
            new WidgetMeta("SUPABASE_DATA", CAT_BACKEND, "SB Data", "SQL", 300, 108, "#3ECF8E"),
            new WidgetMeta("API_DATA", CAT_BACKEND, "API Data", "{ }", 300, 108, "#40C4FF"),

            // LAYOUT (6)
            new WidgetMeta("LINEAR_LAYOUT", CAT_LAYOUT, "Linear", "▤", 300, 120, "#90A4AE"),
            new WidgetMeta("VERTICAL_LAYOUT", CAT_LAYOUT, "Vertical", "▥", 280, 140, "#90A4AE"),
            new WidgetMeta("HORIZONTAL_LAYOUT", CAT_LAYOUT, "Horizontal", "◫", 320, 96, "#90A4AE"),
            new WidgetMeta("GRID_LAYOUT", CAT_LAYOUT, "Grid", "⊞", 300, 140, "#90A4AE"),
            new WidgetMeta("SCROLL_VIEW", CAT_LAYOUT, "Scroll", "↕", 300, 160, "#90A4AE"),
            new WidgetMeta("CONTAINER", CAT_LAYOUT, "Container", "□", 280, 120, "#90A4AE")
    );

    private WidgetRegistry() {}

    public static List<String> getCategories() {
        return Arrays.asList(CAT_BASIC, CAT_CARDS, CAT_PREMIUM, CAT_BACKEND, CAT_LAYOUT);
    }

    public static List<WidgetMeta> getByCategory(String category) {
        List<WidgetMeta> out = new ArrayList<>();
        for (WidgetMeta m : ALL) {
            if (m.category.equalsIgnoreCase(category)) out.add(m);
        }
        return out;
    }

    public static WidgetMeta find(String type) {
        for (WidgetMeta m : ALL) {
            if (m.type.equals(type)) return m;
        }
        return ALL.get(0);
    }

    public static List<WidgetMeta> getAll() {
        return ALL;
    }

    public static ZxWidgetSpec instantiate(String type, float x, float y) {
        WidgetMeta m = find(type);
        ZxWidgetSpec w = new ZxWidgetSpec(m.type, m.category, m.label, x, y, m.defaultW, m.defaultH);
        switch (type) {
            case "TEXT":
                w.setProp("text", "Heading Text");
                w.setProp("fontSize", "18");
                w.setProp("fontWeight", "BOLD");
                w.setProp("color", "#FFFFFF");
                w.setProp("align", "LEFT");
                break;
            case "BUTTON":
                w.setProp("text", "Action Button");
                w.setProp("bgColor", "#00FF87");
                w.setProp("textColor", "#04120A");
                w.setProp("radius", "12");
                break;
            case "GRADIENT_BUTTON":
                w.setProp("text", "Continue");
                w.setProp("gradientStart", "#00FF87");
                w.setProp("gradientEnd", "#00E5FF");
                w.setProp("textColor", "#04120A");
                w.setProp("radius", "14");
                w.setProp("animation", "PULSE");
                break;
            case "ANIMATED_BUTTON":
                w.setProp("text", "Launch Now");
                w.setProp("bgColor", "#00FF87");
                w.setProp("textColor", "#04120A");
                w.setProp("radius", "16");
                w.setProp("animation", "SCALE");
                break;
            case "FLOATING_BUTTON":
                w.setProp("iconName", "+");
                w.setProp("bgColor", "#00FF87");
                w.setProp("textColor", "#04120A");
                w.setProp("radius", "29");
                break;
            case "IMAGE":
                w.setProp("scaleType", "CENTER_CROP");
                w.setProp("radius", "14");
                w.setProp("imagePath", "");
                break;
            case "ICON":
                w.setProp("iconName", "bolt");
                w.setProp("color", "#00FF87");
                w.setProp("bgColor", "#14241C");
                w.setProp("radius", "16");
                break;
            case "INPUT":
                w.setProp("hint", "Enter text...");
                w.setProp("inputType", "TEXT");
                w.setProp("required", "false");
                w.setProp("passwordToggle", "false");
                w.setProp("validation", "NONE");
                break;
            case "SWITCH":
                w.setProp("text", "Enable option");
                w.setProp("checked", "true");
                break;
            case "CHECKBOX":
                w.setProp("text", "I agree to the terms");
                w.setProp("checked", "false");
                break;
            case "RADIO":
                w.setProp("text", "Option A");
                w.setProp("checked", "false");
                break;
            case "SEEKBAR":
                w.setProp("progress", "50");
                w.setProp("max", "100");
                break;
            case "RATING":
                w.setProp("rating", "4");
                w.setProp("stars", "5");
                break;
            case "HEADER":
                w.setProp("title", "ZX App");
                w.setProp("subtitle", "Welcome back");
                w.setProp("bgColor", "#0D2F20");
                w.setProp("showMenu", "true");
                w.setProp("radius", "14");
                break;
            case "MENU_DRAWER":
                w.setProp("title", "Menu");
                w.setProp("items", "Home,Profile,Settings,About");
                w.setProp("bgColor", "#10141B");
                w.setProp("accentColor", "#00FF87");
                w.setProp("radius", "0");
                break;
            case "BOTTOM_NAV":
                w.setProp("items", "Home,Search,Saved,Profile");
                w.setProp("bgColor", "#12151B");
                w.setProp("accentColor", "#00FF87");
                w.setProp("radius", "16");
                break;
            case "TABS":
                w.setProp("items", "Overview,Details,Reviews");
                w.setProp("content", "Overview content goes here. Edit Tabs items to change sections.");
                w.setProp("bgColor", "#12151B");
                w.setProp("accentColor", "#00FF87");
                w.setProp("radius", "14");
                break;
            case "SEARCH_BAR":
                w.setProp("hint", "Search...");
                w.setProp("targetText", "Type to filter the list below");
                w.setProp("bgColor", "#12151B");
                w.setProp("radius", "24");
                break;
            case "CAROUSEL":
                w.setProp("title", "Featured");
                w.setProp("items", "Sale 50% OFF,New Arrivals,Best Sellers");
                w.setProp("autoSlide", "true");
                w.setProp("intervalMs", "3000");
                w.setProp("bgColor", "#10241A");
                w.setProp("radius", "16");
                break;
            case "LIST_VIEW":
                w.setProp("title", "Items");
                w.setProp("items", "Item One,Item Two,Item Three,Item Four");
                w.setProp("bgColor", "#11161F");
                w.setProp("radius", "14");
                break;
            case "GRID_VIEW":
                w.setProp("title", "Categories");
                w.setProp("items", "Food,Travel,Music,Sports,Tech,Health");
                w.setProp("columns", "3");
                w.setProp("bgColor", "#11161F");
                w.setProp("radius", "14");
                break;
            case "FORM":
                w.setProp("title", "Contact Form");
                w.setProp("fields", "Name|TEXT,Email|EMAIL,Message|TEXT");
                w.setProp("buttonText", "Submit");
                w.setProp("bgColor", "#11161F");
                w.setProp("radius", "16");
                break;
            case "LOGIN_FORM":
                w.setProp("title", "Welcome Back");
                w.setProp("buttonText", "Login");
                w.setProp("bgColor", "#11161F");
                w.setProp("radius", "16");
                break;
            case "PROGRESS":
                w.setProp("progress", "65");
                w.setProp("color", "#00FF87");
                break;
            case "DIVIDER":
                w.setProp("color", "#262B35");
                break;
            case "BANNER_CARD":
            case "PREMIUM_BANNER":
                w.setProp("title", type.equals("PREMIUM_BANNER") ? "ZX Pro Studio" : "Featured Banner");
                w.setProp("subtitle", "Tap to edit title, image & click action");
                w.setProp("bgColor", "#10241A");
                w.setProp("radius", "16");
                w.setProp("imageFit", "CENTER_CROP");
                w.setProp("imagePath", "");
                break;
            case "IMAGE_CARD":
                w.setProp("title", "Image Showcase");
                w.setProp("subtitle", "Gallery photo supported");
                w.setProp("bgColor", "#14181F");
                w.setProp("radius", "16");
                break;
            case "PROFILE_CARD":
                w.setProp("title", "Alex Rivera");
                w.setProp("subtitle", "Android Designer");
                w.setProp("bgColor", "#13171D");
                w.setProp("radius", "18");
                break;
            case "PRODUCT_CARD":
                w.setProp("title", "Neon Headset");
                w.setProp("subtitle", "$99.00 • In stock");
                w.setProp("bgColor", "#14181F");
                w.setProp("radius", "16");
                break;
            case "CUSTOM_NAV":
                w.setProp("items", "Home,Search,Saved,Profile");
                w.setProp("bgColor", "#12151B");
                w.setProp("accentColor", "#00FF87");
                w.setProp("radius", "20");
                break;
            case "FIREBASE_LOGIN":
                w.setProp("title", "Firebase Auth");
                w.setProp("subtitle", "Email / Google sign-in module");
                w.setProp("bgColor", "#1D160F");
                w.setProp("radius", "14");
                break;
            case "FIREBASE_DATA":
                w.setProp("title", "Firestore Stream");
                w.setProp("subtitle", "Collection: /items");
                w.setProp("bgColor", "#1A1710");
                w.setProp("radius", "14");
                break;
            case "SUPABASE_LOGIN":
                w.setProp("title", "Supabase Auth");
                w.setProp("subtitle", "Anon key safe auth flow");
                w.setProp("bgColor", "#0E1F18");
                w.setProp("radius", "14");
                break;
            case "SUPABASE_DATA":
                w.setProp("title", "Supabase Table");
                w.setProp("subtitle", "Table: public.items");
                w.setProp("bgColor", "#0E1D17");
                w.setProp("radius", "14");
                break;
            case "API_DATA":
                w.setProp("title", "REST API Feed");
                w.setProp("subtitle", "GET /api/v1/items");
                w.setProp("bgColor", "#101A24");
                w.setProp("radius", "14");
                break;
            default:
                w.setProp("title", m.label);
                w.setProp("subtitle", "Configurable " + m.category.toLowerCase() + " element");
                w.setProp("bgColor", "#14181F");
                w.setProp("borderColor", "#262E3A");
                w.setProp("radius", "14");
                break;
        }
        return w;
    }
}
