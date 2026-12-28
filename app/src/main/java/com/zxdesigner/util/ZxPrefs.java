package com.zxdesigner.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Centralized persistent preferences for ZX Designer v2.9.
 * Every toggle in SettingsActivity reads & writes through this class so
 * Canvas, Code Editor, Build Engine, Backend Manager, and Preview stay synced.
 */
public final class ZxPrefs {
    private static final String NAME = "zx_designer_settings";

    public static final String SHOW_GRID = "show_grid";
    public static final String SNAP_TO_GRID = "snap_to_grid";
    public static final String AUTO_SAVE = "auto_save";
    public static final String HAPTIC_FEEDBACK = "haptic_feedback";
    public static final String SMOOTH_ANIMATIONS = "smooth_animations";
    public static final String DARK_NEON_DIALOGS = "dark_neon_dialogs";
    public static final String AUTO_FIX_BEFORE_BUILD = "auto_fix_before_build";
    public static final String AUTO_OPEN_ERROR_LOG = "auto_open_error_log";
    public static final String ENABLE_R8 = "enable_r8";
    public static final String VERBOSE_BUILD_LOGS = "verbose_build_logs";
    public static final String AUTO_BACKEND_HELPERS = "auto_backend_helpers";
    public static final String STRICT_KEY_GUARD = "strict_key_guard";
    public static final String EDITOR_LINE_NUMBERS = "editor_line_numbers";
    public static final String EDITOR_WORD_WRAP = "editor_word_wrap";
    public static final String AUTO_SYNC_STORAGE = "auto_sync_storage";
    public static final String CONFIRM_DELETE = "confirm_delete";
    public static final String LIVE_PREVIEW_CONSOLE = "live_preview_console";
    public static final String INCLUDE_ZX_RUNTIME = "include_zx_runtime";

    private ZxPrefs() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean get(Context ctx, String key, boolean defVal) {
        if (ctx == null) return defVal;
        return prefs(ctx).getBoolean(key, defVal);
    }

    public static void set(Context ctx, String key, boolean value) {
        if (ctx == null) return;
        prefs(ctx).edit().putBoolean(key, value).apply();
    }

    public static boolean showGrid(Context ctx) { return get(ctx, SHOW_GRID, true); }
    public static boolean snapToGrid(Context ctx) { return get(ctx, SNAP_TO_GRID, true); }
    public static boolean autoSave(Context ctx) { return get(ctx, AUTO_SAVE, true); }
    public static boolean hapticFeedback(Context ctx) { return get(ctx, HAPTIC_FEEDBACK, true); }
    public static boolean smoothAnimations(Context ctx) { return get(ctx, SMOOTH_ANIMATIONS, true); }
    public static boolean darkNeonDialogs(Context ctx) { return get(ctx, DARK_NEON_DIALOGS, true); }
    public static boolean autoFixBeforeBuild(Context ctx) { return get(ctx, AUTO_FIX_BEFORE_BUILD, true); }
    public static boolean autoOpenErrorLog(Context ctx) { return get(ctx, AUTO_OPEN_ERROR_LOG, true); }
    public static boolean enableR8(Context ctx) { return get(ctx, ENABLE_R8, false); }
    public static boolean verboseBuildLogs(Context ctx) { return get(ctx, VERBOSE_BUILD_LOGS, true); }
    public static boolean autoBackendHelpers(Context ctx) { return get(ctx, AUTO_BACKEND_HELPERS, true); }
    public static boolean strictKeyGuard(Context ctx) { return get(ctx, STRICT_KEY_GUARD, true); }
    public static boolean editorLineNumbers(Context ctx) { return get(ctx, EDITOR_LINE_NUMBERS, true); }
    public static boolean editorWordWrap(Context ctx) { return get(ctx, EDITOR_WORD_WRAP, false); }
    public static boolean autoSyncStorage(Context ctx) { return get(ctx, AUTO_SYNC_STORAGE, true); }
    public static boolean confirmDelete(Context ctx) { return get(ctx, CONFIRM_DELETE, true); }
    public static boolean livePreviewConsole(Context ctx) { return get(ctx, LIVE_PREVIEW_CONSOLE, true); }
    public static boolean includeZxRuntime(Context ctx) { return get(ctx, INCLUDE_ZX_RUNTIME, true); }

    public static void resetAll(Context ctx) {
        if (ctx != null) prefs(ctx).edit().clear().apply();
    }
}
