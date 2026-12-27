package com.zxdesigner.logic;

import com.zxdesigner.model.ZxLogicBlock;

import java.util.Arrays;
import java.util.List;

/**
 * Color-coded Sketchware-style logic block catalog.
 */
public final class LogicBlockCatalog {
    public static class BlockSpec {
        public final String opcode;
        public final String category;
        public final String colorHex;
        public final String title;
        public final String hint1;
        public final String hint2;

        public BlockSpec(String opcode, String category, String colorHex, String title, String hint1, String hint2) {
            this.opcode = opcode;
            this.category = category;
            this.colorHex = colorHex;
            this.title = title;
            this.hint1 = hint1;
            this.hint2 = hint2;
        }
    }

    private static final List<BlockSpec> ALL = Arrays.asList(
            // UI / Component
            new BlockSpec("SHOW_TOAST", "UI", "#00E5FF", "Show Toast", "Message text", ""),
            new BlockSpec("SHOW_DIALOG", "UI", "#00E5FF", "Show Alert Dialog", "Title", "Message"),
            new BlockSpec("COPY_CLIPBOARD", "UI", "#00E5FF", "Copy to Clipboard", "Text to copy", ""),

            // Intent / Navigation
            new BlockSpec("OPEN_SCREEN", "INTENT", "#9C7BFF", "Open Screen", "Target Activity name (e.g. HomeActivity)", ""),
            new BlockSpec("GO_BACK", "INTENT", "#9C7BFF", "Close Screen / Go Back", "", ""),
            new BlockSpec("OPEN_URL", "INTENT", "#9C7BFF", "Open URL in Browser", "https://example.com", ""),
            new BlockSpec("SHARE_TEXT", "INTENT", "#9C7BFF", "Share Text", "Message to share", ""),
            new BlockSpec("DIAL_PHONE", "INTENT", "#9C7BFF", "Dial Phone Number", "+919876543210", ""),
            new BlockSpec("SEND_EMAIL", "INTENT", "#9C7BFF", "Send Email", "support@example.com", ""),

            // View
            new BlockSpec("SET_TEXT", "VIEW", "#448AFF", "Set Widget Text", "Widget label", "New text"),
            new BlockSpec("SET_VISIBILITY", "VIEW", "#448AFF", "Set Visibility", "Widget label", "VISIBLE / GONE"),

            // Control
            new BlockSpec("DELAY_MS", "CONTROL", "#FFB300", "Delay Timer", "Milliseconds (e.g. 1500)", "Toast message"),
            new BlockSpec("IF_NOT_EMPTY", "CONTROL", "#FFB300", "If Field Not Empty", "Input label", "Toast if valid"),

            // Data / Backend
            new BlockSpec("SAVE_PREF", "DATA", "#00FF87", "Save Local Preference", "Key name", "Value"),
            new BlockSpec("READ_PREF", "DATA", "#00FF87", "Read Preference → Toast", "Key name", "Default value"),
            new BlockSpec("FIREBASE_PUSH", "DATA", "#00FF87", "Firebase Push Data", "RTDB path (e.g. items)", "Payload text"),
            new BlockSpec("SUPABASE_GET", "DATA", "#00FF87", "Supabase Table GET", "Table name (e.g. items)", ""),
            new BlockSpec("HTTP_GET", "DATA", "#00FF87", "HTTP GET Request", "https://api.example.com/data", "")
    );

    private LogicBlockCatalog() {}

    public static List<BlockSpec> all() { return ALL; }

    public static BlockSpec find(String opcode) {
        for (BlockSpec b : ALL) {
            if (b.opcode.equals(opcode)) return b;
        }
        return ALL.get(0);
    }

    public static String toJavaSnippet(ZxLogicBlock b) {
        if (b == null || !b.enabled) return "";
        String p1 = esc(b.param1);
        String p2 = esc(b.param2);
        switch (b.opcode) {
            case "SHOW_TOAST":
                return "Toast.makeText(this, \"" + p1 + "\", Toast.LENGTH_SHORT).show();";
            case "SHOW_DIALOG":
                return "new android.app.AlertDialog.Builder(this).setTitle(\"" + p1 + "\").setMessage(\"" + p2 + "\").setPositiveButton(\"OK\", null).show();";
            case "COPY_CLIPBOARD":
                return "((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText(\"ZX\", \"" + p1 + "\"));";
            case "OPEN_SCREEN": {
                String cls = b.param1.replaceAll("[^a-zA-Z0-9_]", "");
                if (cls.isEmpty()) return "// Set target screen name";
                return "startActivity(new Intent(this, " + cls + ".class));";
            }
            case "GO_BACK":
                return "finish();";
            case "OPEN_URL":
                return "startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(\"" + p1 + "\")));";
            case "SHARE_TEXT":
                return "Intent si = new Intent(Intent.ACTION_SEND); si.setType(\"text/plain\"); si.putExtra(Intent.EXTRA_TEXT, \"" + p1 + "\"); startActivity(Intent.createChooser(si, \"Share\"));";
            case "DIAL_PHONE":
                return "startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(\"tel:" + p1 + "\")));";
            case "SEND_EMAIL":
                return "startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse(\"mailto:" + p1 + "\")));";
            case "DELAY_MS": {
                int ms = 500;
                try { ms = Math.max(100, Integer.parseInt(b.param1.trim())); } catch (Exception ignored) {}
                return "new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> Toast.makeText(this, \"" + p2 + "\", Toast.LENGTH_SHORT).show(), " + ms + ");";
            }
            case "SAVE_PREF":
                return "getSharedPreferences(\"zx_prefs\", MODE_PRIVATE).edit().putString(\"" + p1 + "\", \"" + p2 + "\").apply();";
            case "READ_PREF":
                return "Toast.makeText(this, getSharedPreferences(\"zx_prefs\", MODE_PRIVATE).getString(\"" + p1 + "\", \"" + p2 + "\"), Toast.LENGTH_SHORT).show();";
            case "HTTP_GET":
                return "new Thread(() -> { /* HTTP GET " + p1 + " */ }).start();";
            default:
                return "// " + b.summary();
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
