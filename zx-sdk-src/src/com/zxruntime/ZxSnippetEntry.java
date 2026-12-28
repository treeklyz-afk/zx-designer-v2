package com.zxruntime;
public final class ZxSnippetEntry {
    public final String title;
    public final String category;
    public final String description;
    public final String imports;
    public final String code;
    public ZxSnippetEntry(String title, String category, String description, String imports, String code) {
        this.title = title;
        this.category = category;
        this.description = description;
        this.imports = imports;
        this.code = code;
    }
}
