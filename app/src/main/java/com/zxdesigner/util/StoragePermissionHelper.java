package com.zxdesigner.util;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;

/**
 * Requests & checks storage permissions so ZX Designer can save projects directly
 * in the visible Sketchware-style folder: /storage/emulated/0/ZX Designer/600/.
 * Falls back cleanly to app-specific external storage if permission is not yet granted.
 */
public final class StoragePermissionHelper {
    public static final int REQ_STORAGE = 2026;

    private StoragePermissionHelper() {}

    public static boolean hasStorageAccess(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void requestStorageAccess(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(i);
            } catch (Exception e) {
                activity.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            ActivityCompat.requestPermissions(activity, new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_STORAGE);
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
