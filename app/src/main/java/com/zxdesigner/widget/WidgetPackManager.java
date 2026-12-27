package com.zxdesigner.widget;

import android.content.Context;

import com.google.gson.Gson;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads all 1,056+ Material 3 & Sketchware widgets from the bundled zx-widgets-1000.aar
 * (merged automatically via widgets_1000.json asset) with fast search & group filtering.
 */
public class WidgetPackManager {
    public static class PackWidget {
        public String id;
        public String group;
        public String type;
        public String category;
        public String style;
        public String name;
        public String glyph;
        public String accent;
        public int w;
        public int h;
    }

    public static class PackCatalog {
        public String libraryName;
        public String version;
        public int totalWidgets;
        public List<String> groups = new ArrayList<>();
        public List<PackWidget> widgets = new ArrayList<>();
    }

    private static PackCatalog cached;

    private WidgetPackManager() {}

    public static synchronized PackCatalog load(Context ctx) {
        if (cached != null) return cached;
        try (InputStream in = ctx.getAssets().open("widgets_1000.json");
             InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            cached = new Gson().fromJson(r, PackCatalog.class);
        } catch (Exception e) {
            cached = new PackCatalog();
        }
        return cached != null ? cached : new PackCatalog();
    }

    public static List<String> getGroups(Context ctx) {
        List<String> out = new ArrayList<>();
        out.add("All");
        out.addAll(load(ctx).groups);
        return out;
    }

    public static List<PackWidget> search(Context ctx, String query, String group) {
        String q = query == null ? "" : query.trim().toLowerCase();
        String g = group == null ? "All" : group;
        List<PackWidget> out = new ArrayList<>();
        for (PackWidget w : load(ctx).widgets) {
            if (!"All".equalsIgnoreCase(g) && !g.equalsIgnoreCase(w.group)) continue;
            if (!q.isEmpty() && !w.name.toLowerCase().contains(q) && !w.type.toLowerCase().contains(q) && !w.group.toLowerCase().contains(q)) continue;
            out.add(w);
        }
        return out;
    }
}
