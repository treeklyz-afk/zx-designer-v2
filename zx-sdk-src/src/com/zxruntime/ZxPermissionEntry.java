package com.zxruntime;
public final class ZxPermissionEntry {
    public final String name;
    public final String title;
    public final String description;
    public final String category;
    public final String risk;
    public final int minSdk;
    public ZxPermissionEntry(String name, String title, String description, String category, String risk, int minSdk) {
        this.name = name;
        this.title = title;
        this.description = description;
        this.category = category;
        this.risk = risk;
        this.minSdk = minSdk;
    }
}
