package com.zxdesigner.data;

import android.content.Context;
import android.net.Uri;

import com.google.gson.Gson;
import com.zxdesigner.model.ZxProject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Full editable project Backup & Restore (.zx.zip) manager.
 * Protects against zip-slip path traversal when importing untrusted project archives.
 */
public final class ProjectBackupManager {
    private ProjectBackupManager() {}

    public static File exportBackup(Context ctx, ProjectRepository repo, ZxProject project) throws Exception {
        File folder = repo.getProjectFolder(project.id);
        File exportDir = new File(ctx.getFilesDir(), "exports");
        if (!exportDir.exists()) exportDir.mkdirs();
        String safe = (project.appName == null ? "zx_app" : project.appName)
                .trim().toLowerCase().replaceAll("[^a-z0-9]+", "_");
        File outZip = new File(exportDir, safe + "_" + project.id + ".zx.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outZip))) {
            zipFolder(folder, folder, zos, "");
        }
        return outZip;
    }

    public static ZxProject importBackup(Context ctx, ProjectRepository repo, Uri uri) throws Exception {
        if (uri == null) throw new IllegalArgumentException("No backup file selected.");
        String newId = repo.allocateNumericId();
        File destFolder = repo.getProjectFolder(newId);
        if (!destFolder.exists()) destFolder.mkdirs();
        String destCanonical = destFolder.getCanonicalPath() + File.separator;

        boolean hasProjectJson = false;
        byte[] buf = new byte[16384];
        try (InputStream rawIn = ctx.getContentResolver().openInputStream(uri);
             ZipInputStream zis = new ZipInputStream(rawIn)) {
            if (rawIn == null) throw new IllegalStateException("Could not open selected archive.");
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name == null || name.startsWith("src/") || name.startsWith("build_zx/")) continue;
                File out = new File(destFolder, name);
                if (!out.getCanonicalPath().startsWith(destCanonical)) {
                    throw new SecurityException("Blocked unsafe path in backup archive: " + name);
                }
                if (entry.isDirectory()) {
                    out.mkdirs();
                } else {
                    if (out.getParentFile() != null && !out.getParentFile().exists()) {
                        out.getParentFile().mkdirs();
                    }
                    if ("project.json".equals(name) || "zx_project.json".equals(name)) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        int n;
                        while ((n = zis.read(buf)) > 0) baos.write(buf, 0, n);
                        String json = baos.toString("UTF-8");
                        ZxProject imported = new Gson().fromJson(json, ZxProject.class);
                        if (imported == null) throw new IllegalStateException("Invalid project.json in archive.");
                        imported.id = newId;
                        imported.createdAt = System.currentTimeMillis();
                        imported.touch();
                        repo.saveProject(imported);
                        hasProjectJson = true;
                    } else {
                        try (FileOutputStream fos = new FileOutputStream(out)) {
                            int n;
                            while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                        }
                    }
                }
            }
        }
        if (!hasProjectJson) {
            throw new IllegalStateException("Selected archive does not contain project.json.");
        }
        return repo.loadProject(newId);
    }

    private static void zipFolder(File root, File cur, ZipOutputStream zos, String prefix) throws Exception {
        File[] list = cur.listFiles();
        if (list == null) return;
        byte[] buf = new byte[16384];
        for (File f : list) {
            String rel = prefix.isEmpty() ? f.getName() : prefix + "/" + f.getName();
            if (rel.startsWith("src/") || rel.equals("src") || rel.startsWith("build_zx")) continue;
            if (f.isDirectory()) {
                zipFolder(root, f, zos, rel);
            } else {
                zos.putNextEntry(new ZipEntry(rel));
                try (FileInputStream fis = new FileInputStream(f)) {
                    int n;
                    while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
                }
                zos.closeEntry();
            }
        }
    }
}
