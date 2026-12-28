package com.zxdesigner.logic;

import android.content.Context;

import com.google.gson.Gson;
import com.zxdesigner.model.ZxLogicBlock;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads the curated, zero-stub logic blocks catalog from assets/blocks.json.
 * Supports raw Java injection ({raw1}) for ADD_SOURCE_DIRECTLY and safe numeric
 * placeholders ({num1:def}, {num2:def}, {flt2:def}) so generated code always compiles.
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

    private static final Pattern NUM_TOKEN = Pattern.compile("\\{(num|flt)([12]):([^}]+)\\}");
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
            fallback.category = "Core";
            fallback.color = "#00FF87";
            fallback.title = "Show Toast";
            fallback.hint1 = "Message";
            fallback.hint2 = "";
            fallback.javaTemplate = "ZxUiHelper.toast(this, \"{p1}\");";
            cached.blocks.add(fallback);
        }
        return cached;
    }

    /** Loads blocks JSON directly (used by JUnit tests without Android Context). */
    public static synchronized BlocksFile loadFromJson(String json) {
        cached = new Gson().fromJson(json, BlocksFile.class);
        return cached;
    }

    public static List<BlockSpec> all() {
        return cached != null && cached.blocks != null ? cached.blocks : new ArrayList<>();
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
        return null;
    }

    public static String toJavaSnippet(ZxLogicBlock b) {
        if (b == null || !b.enabled) return "";
        String raw1 = b.param1 == null ? "" : b.param1.trim();
        String raw2 = b.param2 == null ? "" : b.param2.trim();
        if ("ADD_SOURCE_DIRECTLY".equals(b.opcode)) {
            return raw1.isEmpty() ? "// Add custom Java code here" : raw1;
        }
        String p1 = esc(raw1);
        String p2 = esc(raw2);
        BlockSpec spec = find(b.opcode);
        if (spec != null && spec.javaTemplate != null && !spec.javaTemplate.isEmpty()) {
            String out = spec.javaTemplate
                    .replace("{raw1}", raw1)
                    .replace("{p1}", p1)
                    .replace("{p2}", p2);
            out = resolveNumericTokens(out, raw1, raw2);
            return out;
        }
        switch (b.opcode) {
            case "SHOW_TOAST":
                return "ZxUiHelper.toast(this, \"" + p1 + "\");";
            case "SWITCH_ACTIVITY":
            case "OPEN_SCREEN":
            case "OPEN_SCREEN_EXTRA":
                return "ZxUiHelper.switchActivity(this, \"" + p1 + "\");";
            case "SWITCH_ACTIVITY_DELAY":
                return "ZxUiHelper.switchActivityWithDelay(this, \"" + p1 + "\", " + safeLong(raw2, 1500L) + "L);";
            case "FINISH_AFFINITY":
                return "ZxUiHelper.finishAll(this);";
            case "GO_BACK":
                return "finish();";
            default:
                return "// " + b.summary();
        }
    }

    private static String resolveNumericTokens(String tpl, String raw1, String raw2) {
        Matcher m = NUM_TOKEN.matcher(tpl);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String kind = m.group(1);
            String which = m.group(2);
            String def = m.group(3);
            String src = "1".equals(which) ? raw1 : raw2;
            String val;
            if ("flt".equals(kind)) {
                val = String.valueOf(safeDouble(src, safeDouble(def, 1.0)));
            } else {
                val = String.valueOf(safeLong(src, safeLong(def, 0L)));
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(val));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static long safeLong(String s, long fb) {
        try {
            if (s == null || s.trim().isEmpty()) return fb;
            return Long.parseLong(s.trim().replaceAll("[^0-9\\-]", ""));
        } catch (Exception e) {
            return fb;
        }
    }

    private static double safeDouble(String s, double fb) {
        try {
            if (s == null || s.trim().isEmpty()) return fb;
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return fb;
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
