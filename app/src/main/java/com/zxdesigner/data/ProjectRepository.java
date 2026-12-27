package com.zxdesigner.data;

import android.content.Context;
import android.net.Uri;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.zxdesigner.activity.ActivityTemplates;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxAssetSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Local JSON-based project repository. Supports offline editing, recent sorting,
 * templates creation, and importing gallery images/files directly into project asset folders.
 */
public class ProjectRepository {
    private final Context context;
    private final File projectsDir;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public ProjectRepository(Context context) {
        this.context = context.getApplicationContext();
        this.projectsDir = new File(this.context.getFilesDir(), "projects");
        if (!projectsDir.exists()) {
            projectsDir.mkdirs();
        }
    }

    public File getProjectFolder(String projectId) {
        File dir = new File(projectsDir, projectId);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getProjectAssetsFolder(String projectId) {
        File dir = new File(getProjectFolder(projectId), "assets");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getProjectJsonFile(String projectId) {
        return new File(getProjectFolder(projectId), "zx_project.json");
    }

    public synchronized void saveProject(ZxProject project) {
        if (project == null) return;
        project.touch();
        File f = getProjectJsonFile(project.id);
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            gson.toJson(project, w);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public synchronized ZxProject loadProject(String projectId) {
        if (projectId == null || projectId.isEmpty()) return null;
        File f = getProjectJsonFile(projectId);
        if (!f.exists()) return null;
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            ZxProject p = gson.fromJson(r, ZxProject.class);
            if (p != null) {
                if (p.activities == null) p.activities = new ArrayList<>();
                if (p.assets == null) p.assets = new ArrayList<>();
                if (p.libraries == null) p.libraries = new ArrayList<>();
                if (p.apis == null) p.apis = new ArrayList<>();
                if (p.permissions == null) p.permissions = new ArrayList<>();
            }
            return p;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public synchronized List<ZxProject> listProjects() {
        List<ZxProject> list = new ArrayList<>();
        File[] children = projectsDir.listFiles();
        if (children == null) return list;
        for (File dir : children) {
            if (!dir.isDirectory()) continue;
            File f = new File(dir, "zx_project.json");
            if (!f.exists()) continue;
            ZxProject p = loadProject(dir.getName());
            if (p != null) list.add(p);
        }
        Collections.sort(list, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return list;
    }

    public synchronized List<ZxProject> listRecentProjects(int limit) {
        List<ZxProject> all = listProjects();
        return all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }

    public synchronized void deleteProject(String projectId) {
        deleteRecursive(getProjectFolder(projectId));
    }

    public synchronized ZxProject duplicateProject(String projectId) {
        ZxProject orig = loadProject(projectId);
        if (orig == null) return null;
        String json = gson.toJson(orig);
        ZxProject copy = gson.fromJson(json, ZxProject.class);
        copy.id = UUID.randomUUID().toString();
        copy.appName = orig.appName + " Copy";
        copy.createdAt = System.currentTimeMillis();
        copy.updatedAt = copy.createdAt;
        saveProject(copy);
        return copy;
    }

    public String importUriToProjectAssets(String projectId, Uri uri, String preferredName, String assetType) {
        if (uri == null) return "";
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return "";
            String safeName = preferredName.replaceAll("[^a-zA-Z0-9._-]", "_");
            File dest = new File(getProjectAssetsFolder(projectId), System.currentTimeMillis() + "_" + safeName);
            long total = 0;
            try (FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    total += n;
                }
            }
            ZxProject p = loadProject(projectId);
            if (p != null) {
                p.assets.add(new ZxAssetSpec(safeName, assetType, dest.getAbsolutePath(), total));
                saveProject(p);
            }
            return dest.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }

    public String toJson(ZxProject project) {
        return gson.toJson(project);
    }

    public ZxProject createFromTemplate(String templateKey) {
        ZxProject p = new ZxProject();
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        switch (templateKey) {
            case "NEON_STORE":
                p.appName = "Neon Store";
                p.packageName = "com.zx.neonstore";
                p.description = "Modern dark e-commerce mobile storefront.";
                p.templateName = "Neon Store";
                p.globalTheme.primaryColor = "#00FF87";
                p.globalTheme.accentColor = "#00E5FF";
                ZxActivitySpec home = p.activities.get(3);
                ZxWidgetSpec prod = new ZxWidgetSpec("PRODUCT_CARD", "CARDS", "Product", 20, 474, 320, 128);
                prod.setProp("title", "Cyber Pulse Headset");
                prod.setProp("subtitle", "$129.00 • Free Shipping");
                prod.setProp("bgColor", "#141921");
                prod.setProp("radius", "16");
                home.widgets.add(prod);
                break;
            case "FINTECH_HUB":
                p.appName = "Pulse Wallet";
                p.packageName = "com.zx.pulsewallet";
                p.description = "Fintech analytics and card dashboard.";
                p.templateName = "Fintech Hub";
                p.globalTheme.primaryColor = "#7C4DFF";
                p.globalTheme.accentColor = "#00E5FF";
                p.globalTheme.gradientEnd = "#1B1238";
                p.globalTheme.backgroundType = "GRADIENT";
                break;
            case "CREATOR_BIO":
                p.appName = "Creator Bio";
                p.packageName = "com.zx.creatorbio";
                p.description = "Portfolio and social links app.";
                p.templateName = "Creator Bio";
                p.globalTheme.primaryColor = "#FF9100";
                p.globalTheme.accentColor = "#FF3D00";
                p.activities.get(0).isStartActivity = false;
                p.activities.get(5).isStartActivity = true;
                break;
            default:
                p.appName = "Starter App";
                p.packageName = "com.example.starterapp";
                p.templateName = "Clean Starter";
                break;
        }
        saveProject(p);
        return p;
    }

    private void deleteRecursive(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        file.delete();
    }
}
