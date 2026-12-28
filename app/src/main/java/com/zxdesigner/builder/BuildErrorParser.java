package com.zxdesigner.builder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts exact file path, line number, and concise error message from ECJ, aapt2,
 * and generic compiler errors so BuildErrorLogActivity and CodeViewerActivity can
 * highlight the exact failing line(s) in red and jump straight to them.
 */
public final class BuildErrorParser {
    public static class ParsedError {
        public final String filePath;
        public final int lineNumber;
        public final String message;

        public ParsedError(String filePath, int lineNumber, String message) {
            this.filePath = filePath != null ? filePath : "";
            this.lineNumber = Math.max(0, lineNumber);
            this.message = message != null ? message : "";
        }

        public boolean hasLocation() {
            return !filePath.isEmpty() && lineNumber > 0;
        }

        public String shortFileName() {
            if (filePath.isEmpty()) return "";
            int idx = Math.max(filePath.lastIndexOf('/'), filePath.lastIndexOf('\\'));
            return idx >= 0 ? filePath.substring(idx + 1) : filePath;
        }

        public String displayText() {
            if (hasLocation()) return shortFileName() + ":" + lineNumber + " — " + message;
            return message;
        }
    }

    private static final Pattern ECJ_ERR = Pattern.compile("ERROR\\s+in\\s+([^\\s]+)\\s*\\(at line\\s+(\\d+)\\)");
    private static final Pattern AAPT_ERR = Pattern.compile("(/[^\\s:]+\\.(?:xml|java|kt)):(\\d+):\\s*(?:error|ERROR):?\\s*(.*)");
    private static final Pattern GENERIC_ERR = Pattern.compile("File:\\s*([^\\s:]+):(\\d+)");

    private BuildErrorParser() {}

    public static ParsedError parse(String errorText, String fallbackFile, int fallbackLine) {
        List<ParsedError> all = parseAll(errorText, fallbackFile, fallbackLine);
        return all.isEmpty()
                ? new ParsedError(fallbackFile != null ? fallbackFile : "", fallbackLine, firstLine(errorText))
                : all.get(0);
    }

    /** Extracts ALL distinct compiler/aapt2 errors from a build error string or full log. */
    public static List<ParsedError> parseAll(String errorText, String fallbackFile, int fallbackLine) {
        List<ParsedError> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (errorText == null) errorText = "";

        Matcher ecj = ECJ_ERR.matcher(errorText);
        while (ecj.find()) {
            String path = ecj.group(1);
            int line = safeInt(ecj.group(2), 0);
            String msg = extractFirstMeaningfulLine(errorText, ecj.end());
            String key = path + ":" + line + ":" + msg;
            if (seen.add(key)) out.add(new ParsedError(path, line, msg));
        }

        Matcher aapt = AAPT_ERR.matcher(errorText);
        while (aapt.find()) {
            String path = aapt.group(1);
            int line = safeInt(aapt.group(2), 0);
            String msg = aapt.group(3).trim();
            String key = path + ":" + line + ":" + msg;
            if (seen.add(key)) out.add(new ParsedError(path, line, msg));
        }

        if (out.isEmpty()) {
            Matcher gen = GENERIC_ERR.matcher(errorText);
            while (gen.find()) {
                String path = gen.group(1);
                int line = safeInt(gen.group(2), 0);
                String msg = firstLine(errorText);
                String key = path + ":" + line;
                if (seen.add(key)) out.add(new ParsedError(path, line, msg));
            }
        }

        if (out.isEmpty()) {
            String first = firstLine(errorText);
            if (!first.isEmpty() || (fallbackFile != null && !fallbackFile.isEmpty())) {
                out.add(new ParsedError(fallbackFile != null ? fallbackFile : "", fallbackLine, first));
            }
        }
        return out;
    }

    private static String extractFirstMeaningfulLine(String text, int startIdx) {
        String tail = startIdx < text.length() ? text.substring(startIdx) : text;
        String[] lines = tail.split("\\r?\\n");
        for (String l : lines) {
            String t = l.trim();
            if (t.isEmpty() || t.startsWith("^") || t.startsWith("---") || t.contains("^^^^")) continue;
            if (t.toLowerCase().contains("undefined") || t.toLowerCase().contains("cannot")
                    || t.toLowerCase().contains("syntax") || t.toLowerCase().contains("type mismatch")
                    || t.toLowerCase().contains("symbol") || t.toLowerCase().contains("error")) {
                return t;
            }
        }
        return firstLine(tail);
    }

    private static String firstLine(String text) {
        if (text == null) return "";
        for (String l : text.split("\\r?\\n")) {
            String t = l.trim();
            if (!t.isEmpty() && !t.startsWith("---")) return t;
        }
        return "";
    }

    private static int safeInt(String s, int fb) {
        try { return Integer.parseInt(s); } catch (Exception e) { return fb; }
    }
}
