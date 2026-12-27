package com.zxdesigner.logic;

import android.content.Context;

import com.google.gson.Gson;
import com.zxdesigner.model.ZxLogicBlock;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads all 118+ Sketchware-style color-coded logic blocks dynamically from assets/blocks.json.
 * Provides category filtering, search, and live Java snippet emission.
 */
public final class LogicBlockCatalog {
    public static class CategorySpec {
        public String name;
        public String color;
    }

    public static class BlockSpec {
        public String opcode;
        public String category;
        public String color;
        public String title;
        public String hint1;
        public String hint2;
        public String javaTemplate;
    }

    public static class BlocksFile {
        public String schemaVersion;
        public int totalBlocks;
        public List<CategorySpec> categories = new ArrayList<>();
        public List<BlockSpec> blocks = new ArrayList<>();
    }

    private static BlocksFile cached;

    private LogicBlockCatalog() {}

    public static synchronized BlocksFile load(Context ctx) {
        if (cached != null) return cached;
        if (ctx != null) {
            try (InputStream in = ctx.getAssets().open("blocks.json");
                 InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                cached = new Gson().fromJson(r, BlocksFile.class);
            } catch (Exception ignored) {}
        }
        if (cached == null || cached.blocks == null || cached.blocks.isEmpty()) {
            cached = new BlocksFile();
            BlockSpec fallback = new BlockSpec();
            fallback.opcode = "SHOW_TOAST";
            fallback.category = "Component";
            fallback.color = "#2CA5E2";
            fallback.title = "Show Toast";
            fallback.hint1 = "Message";
            fallback.hint2 = "";
            fallback.javaTemplate = "Toast.makeText(this, \"{p1}\", Toast.LENGTH_SHORT).show();";
            cached.blocks.add(fallback);
        }
        return cached;
    }

    public static List<BlockSpec> all() {
        return cached != null ? cached.blocks : new ArrayList<>();
    }

    public static List<BlockSpec> search(Context ctx, String query, String category) {
        String q = query == null ? "" : query.trim().toLowerCase();
        String cat = category == null ? "All" : category;
        List<BlockSpec> out = new ArrayList<>();
        for (BlockSpec b : load(ctx).blocks) {
            if (!"All".equalsIgnoreCase(cat) && !cat.equalsIgnoreCase(b.category)) continue;
            if (!q.isEmpty() && !b.title.toLowerCase().contains(q) && !b.opcode.toLowerCase().contains(q) && !b.category.toLowerCase().contains(q)) continue;
            out.add(b);
        }
        return out;
    }

    public static BlockSpec find(Context ctx, String opcode) {
        for (BlockSpec b : load(ctx).blocks) {
            if (b.opcode.equals(opcode)) return b;
        }
        return load(ctx).blocks.get(0);
    }

    public static BlockSpec find(String opcode) {
        for (BlockSpec b : all()) {
            if (b.opcode.equals(opcode)) return b;
        }
        return all().isEmpty() ? null : all().get(0);
    }

    public static String toJavaSnippet(ZxLogicBlock b) {
        if (b == null || !b.enabled) return "";
        String p1 = esc(b.param1);
        String p2 = esc(b.param2);
        BlockSpec spec = find(b.opcode);
        if (spec != null && spec.javaTemplate != null && !spec.javaTemplate.isEmpty()) {
            return spec.javaTemplate.replace("{p1}", p1).replace("{p2}", p2);
        }
        switch (b.opcode) {
            case "SHOW_TOAST":
                return "Toast.makeText(this, \"" + p1 + "\", Toast.LENGTH_SHORT).show();";
            case "OPEN_SCREEN":
            case "OPEN_SCREEN_EXTRA": {
                String cls = b.param1.replaceAll("[^a-zA-Z0-9_]", "");
                if (!cls.isEmpty() && Character.isDigit(cls.charAt(0))) cls = "Screen" + cls;
                if (!cls.isEmpty()) cls = Character.toUpperCase(cls.charAt(0)) + cls.substring(1);
                return cls.isEmpty() ? "// Set target screen" : "startActivity(new Intent(this, " + cls + ".class));";
            }
            case "GO_BACK":
                return "finish();";
            default:
                return "// " + b.summary();
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
