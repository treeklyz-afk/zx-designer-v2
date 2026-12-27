package com.zxdesigner.model;

import java.io.Serializable;
import java.util.UUID;

/**
 * Sketchware-style visual logic block attached to an Activity event (onCreate, onClick, etc.).
 */
public class ZxLogicBlock implements Serializable {
    public String id = UUID.randomUUID().toString();
    public String opcode = "SHOW_TOAST";
    public String category = "UI"; // VIEW, CONTROL, INTENT, UI, DATA
    public String colorHex = "#00E5FF";
    public String param1 = "";
    public String param2 = "";
    public boolean enabled = true;

    public ZxLogicBlock() {}

    public ZxLogicBlock(String opcode, String category, String colorHex, String param1, String param2) {
        this.opcode = opcode;
        this.category = category;
        this.colorHex = colorHex;
        this.param1 = param1 != null ? param1 : "";
        this.param2 = param2 != null ? param2 : "";
    }

    public String summary() {
        switch (opcode) {
            case "SHOW_TOAST": return "Toast \"" + param1 + "\"";
            case "SHOW_DIALOG": return "Dialog: " + param1 + " (" + param2 + ")";
            case "OPEN_SCREEN": return "Open Screen → " + param1;
            case "GO_BACK": return "Close Screen (finish)";
            case "OPEN_URL": return "Open URL: " + param1;
            case "SHARE_TEXT": return "Share \"" + param1 + "\"";
            case "DIAL_PHONE": return "Dial: " + param1;
            case "SEND_EMAIL": return "Email: " + param1;
            case "SET_TEXT": return "Set text [" + param1 + "] = \"" + param2 + "\"";
            case "SET_VISIBILITY": return "Set visibility [" + param1 + "] = " + param2;
            case "COPY_CLIPBOARD": return "Copy \"" + param1 + "\"";
            case "DELAY_MS": return "After " + (param1.isEmpty() ? "500" : param1) + " ms: " + param2;
            case "IF_NOT_EMPTY": return "If [" + param1 + "] not empty → " + param2;
            case "SAVE_PREF": return "Save pref [" + param1 + "] = \"" + param2 + "\"";
            case "READ_PREF": return "Read pref [" + param1 + "] → Toast";
            case "FIREBASE_PUSH": return "Firebase push /" + param1 + " = \"" + param2 + "\"";
            case "SUPABASE_GET": return "Supabase GET /rest/v1/" + param1;
            case "HTTP_GET": return "HTTP GET " + param1;
            default: return opcode + (param1.isEmpty() ? "" : ": " + param1);
        }
    }
}
