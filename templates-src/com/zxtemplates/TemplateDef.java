package com.zxtemplates;

import java.util.ArrayList;
import java.util.List;

public class TemplateDef {
    public final String id;
    public final String title;
    public final String category;
    public final String description;
    public final String primaryHex;
    public final String accentHex;
    public final String bgType;
    public final String bgStart;
    public final String bgEnd;
    public final String tag;
    public final String suggestedPackage;
    public final boolean includeLogin;
    public final boolean includeSplash;
    public final String framework;
    public String backendType = "NONE";
    public final List<String> requiredDeps = new ArrayList<String>();
    public final List<String[]> homeWidgets = new ArrayList<String[]>();

    public TemplateDef(String id, String title, String category, String description,
                       String primaryHex, String accentHex, String bgType, String bgStart, String bgEnd,
                       String tag, String suggestedPackage, boolean includeLogin, boolean includeSplash, String framework) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.description = description;
        this.primaryHex = primaryHex;
        this.accentHex = accentHex;
        this.bgType = bgType;
        this.bgStart = bgStart;
        this.bgEnd = bgEnd;
        this.tag = tag;
        this.suggestedPackage = suggestedPackage;
        this.includeLogin = includeLogin;
        this.includeSplash = includeSplash;
        this.framework = framework;
    }

    public TemplateDef backend(String type) { this.backendType = type; return this; }

    public TemplateDef dep(String coord) { requiredDeps.add(coord); return this; }

    /** [type, category, label, titleOrText, subtitleOrHint, x, y, w, h] */
    public TemplateDef widget(String type, String cat, String label, String t, String sub, int x, int y, int w, int h) {
        homeWidgets.add(new String[]{type, cat, label, t, sub, ""+x, ""+y, ""+w, ""+h});
        return this;
    }
}
