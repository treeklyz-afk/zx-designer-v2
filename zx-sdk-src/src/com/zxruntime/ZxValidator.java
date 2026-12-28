package com.zxruntime;
public final class ZxValidator {
    private ZxValidator() {}
    public static boolean isValidEmail(String s) {
        return s != null && s.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }
    public static boolean isValidPackage(String s) {
        return s != null && s.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$");
    }
    public static boolean isStrongPassword(String s) {
        return s != null && s.length() >= 6;
    }
    public static boolean isSafeHex(String s) {
        return s != null && s.trim().matches("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{8})$");
    }
}
