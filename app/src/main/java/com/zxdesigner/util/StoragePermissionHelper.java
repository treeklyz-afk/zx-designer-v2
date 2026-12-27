package com.zxdesigner.util;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;

/**
 * Friendly, lifecycle-safe storage permission handler for ZX Designer V2.
 * Prompts cleanly on launch (once per app session) so projects save directly to
 * the visible Sketchware-style folder: /storage/emulated/0/ZX Designer/600/.
 * Gracefully falls back to app-specific external storage if denied.
 */
public final class StoragePermissionHelper {
    public static final int REQ_STORAGE = 2026;
    private static boolean promptedThisSession = false;

    private StoragePermissionHelper() {}

    public static boolean hasStorageAccess(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Shows a friendly Material-style dialog once per session when app opens without storage access. */
    public static void promptOnLaunchIfNeeded(Activity activity) {
        if (activity == null || activity.isFinishing() || hasStorageAccess(activity)) return;
        if (promptedThisSession) return;
        promptedThisSession = true;

        String msg = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? "ZX Designer stores your projects in:\n/ZX Designer/600/, 601/, 602/...\n\nPlease allow 'All Files Access' on the next screen so you can easily view, edit, backup & build your apps."
                : "ZX Designer needs Storage permission to save your projects in:\n/ZX Designer/600/, 601/, 602/...";

        new AlertDialog.Builder(activity)
                .setTitle("Allow Project Storage")
                .setMessage(msg)
                .setCancelable(true)
                .setPositiveButton("Allow Access", (d, w) -> requestStorageAccess(activity))
                .setNegativeButton("Not Now", (d, w) ->
                        Toast.makeText(activity, "Using app-private folder. You can enable storage anytime in Settings.", Toast.LENGTH_SHORT).show())
                .show();
    }

    public static void requestStorageAccess(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(i);
            } catch (Exception e) {
                try {
                    activity.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception ex) {
                    Toast.makeText(activity, "Open Settings → Apps → ZX Designer → Files & media", Toast.LENGTH_LONG).show();
                }
            }
        } else {
            ActivityCompat.requestPermissions(activity, new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_STORAGE);
        }
    }

    public static void handlePermissionResult(Activity activity, int requestCode, int[] grantResults, Runnable onGranted) {
        if (requestCode != REQ_STORAGE) return;
        if (grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            getPreferredZxRoot(activity);
            Toast.makeText(activity, "✓ Storage active: /ZX Designer/600+", Toast.LENGTH_SHORT).show();
            if (onGranted != null) onGranted.run();
        } else {
            Toast.makeText(activity, "Storage denied — using private app folder.", Toast.LENGTH_SHORT).show();
        }
    }

    public static File getPreferredZxRoot(Context ctx) {
        if (hasStorageAccess(ctx)) {
            File pub = new File(Environment.getExternalStorageDirectory(), "ZX Designer");
            if (pub.exists() || pub.mkdirs()) {
                return pub;
            }
        }
        File ext = ctx.getExternalFilesDir(null);
        File fallback = new File(ext != null ? ext : ctx.getFilesDir(), "ZX Designer");
        if (!fallback.exists()) fallback.mkdirs();
        return fallback;
    }

    public static String describeActiveLocation(Context ctx) {
        return hasStorageAccess(ctx)
                ? "/storage/emulated/0/ZX Designer/"
                : "Android/data/com.zxdesigner/files/ZX Designer/";
    }
}
