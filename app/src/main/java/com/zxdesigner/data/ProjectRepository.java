package com.zxdesigner.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.zxdesigner.activity.ActivityTemplates;
import com.zxdesigner.codegen.ProjectCodeGenerator;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxAssetSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxtemplates.TemplateDef;
import com.zxtemplates.ZxTemplateCatalog;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sketchware-style numeric local storage:
 *   <externalFiles>/ZX Designer/600/
 *     ├── project.json   (full project schema)
 *     ├── logic.json     (all event logic blocks across screens)
 *     ├── meta.json      (display metadata)
 *     ├── assets/        (images, icons, backgrounds, fonts)
 *     └── src/           (auto-generated Java/Kotlin/XML source tree)
 * Project IDs increment starting at 600 (600, 601, 602, ...).
 * Automatically migrates/reads any older UUID projects in internal filesDir/projects/.
 */
public class ProjectRepository {
    private static final String PREFS = "zx_repo_meta";
    private static final String KEY_NEXT_ID = "next_project_num";

    private final Context context;
    private final SharedPreferences prefs;
    private final File projectsRoot;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public ProjectRepository(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.projectsRoot = com.zxdesigner.util.StoragePermissionHelper.getPreferredZxRoot(this.context);
    }

    public void refreshStorageRoot() {
        File fresh = com.zxdesigner.util.StoragePermissionHelper.getPreferredZxRoot(this.context);
        if (!fresh.exists()) fresh.mkdirs();
    }

    public File getProjectsRoot() {
        return projectsRoot;
    }

    public String allocateNumericId() {
        int next = prefs.getInt(KEY_NEXT_ID, 600);
        while (new File(projectsRoot, String.valueOf(next)).exists()) {
            next++;
        }
        prefs.edit().putInt(KEY_NEXT_ID, next + 1).apply();
        return String.valueOf(next);
    }

    public File getProjectFolder(String projectId) {
        File dir = new File(projectsRoot, projectId);
        if (!dir.exists()) {
            // Legacy internal fallback check
            File legacy = new File(context.getFilesDir(), "projects/" + projectId);
            if (legacy.exists()) return legacy;
            dir.mkdirs();
        }
        return dir;
    }

    public File getProjectAssetsFolder(String projectId) {
        File dir = new File(getProjectFolder(projectId), "assets");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getProjectSrcFolder(String projectId) {
        File dir = new File(getProjectFolder(projectId), "src");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getProjectJsonFile(String projectId) {
        File folder = getProjectFolder(projectId);
        File primary = new File(folder, "project.json");
        if (primary.exists()) return primary;
        File legacy = new File(folder, "zx_project.json");
        return legacy.exists() ? legacy : primary;
    }

    public String getDisplayPath(String projectId) {
        return "ZX Designer/" + projectId + "/";
    }

    public synchronized void saveProject(ZxProject project) {
        if (project == null) return;
        // Convert UUID to Sketchware-style numeric ID if new
        if (project.id == null || project.id.length() > 10 || project.id.contains("-")) {
            project.id = allocateNumericId();
        }
        project.touch();
        File activeRoot = com.zxdesigner.util.StoragePermissionHelper.getPreferredZxRoot(context);
        File folder = new File(activeRoot, project.id);
        if (!folder.exists()) folder.mkdirs();

        try (OutputStreamWriter w = new OutputStreamWriter(
                new FileOutputStream(new File(folder, "project.json")), StandardCharsets.UTF_8)) {
            gson.toJson(project, w);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Write dedicated Sketchware-style logic.json snapshot
        Map<String, Object> logicMap = new HashMap<>();
        for (ZxActivitySpec a : project.activities) {
            if (a.eventLogic != null && !a.eventLogic.isEmpty()) {
                logicMap.put(a.name, a.eventLogic);
            }
        }
        try (OutputStreamWriter w = new OutputStreamWriter(
                new FileOutputStream(new File(folder, "logic.json")), StandardCharsets.UTF_8)) {
            gson.toJson(logicMap, w);
        } catch (Exception ignored) {}

        // Write meta.json
        Map<String, Object> meta = new HashMap<>();
        meta.put("id", project.id);
        meta.put("appName", project.appName);
        meta.put("packageName", project.packageName);
        meta.put("versionName", project.versionName);
        meta.put("framework", project.projectFramework);
        meta.put("updatedAt", project.updatedAt);
        try (OutputStreamWriter w = new OutputStreamWriter(
                new FileOutputStream(new File(folder, "meta.json")), StandardCharsets.UTF_8)) {
            gson.toJson(meta, w);
        } catch (Exception ignored) {}
    }

    /** Generates ready-to-browse source tree directly inside ZX Designer/<id>/src/. */
    public void syncSourceFolder(ZxProject project) {
        try {
            ProjectCodeGenerator.generateProject(context, project, getProjectSrcFolder(project.id));
        } catch (Exception ignored) {}
    }

    public synchronized ZxProject loadProject(String projectId) {
        if (projectId == null || projectId.isEmpty()) return null;
        File f = getProjectJsonFile(projectId);
        if (!f.exists()) return null;
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            ZxProject p = gson.fromJson(r, ZxProject.class);
            if (p != null) {
                if (p.activities == null) p.activities = new ArrayList<>();
                for (ZxActivitySpec a : p.activities) {
                    if (a.widgets == null) a.widgets = new ArrayList<>();
                    if (a.eventLogic == null) a.eventLogic = new ArrayList<>();
                }
                if (p.assets == null) p.assets = new ArrayList<>();
                if (p.libraries == null) p.libraries = new ArrayList<>();
                if (p.apis == null) p.apis = new ArrayList<>();
                if (p.components == null) p.components = new ArrayList<>();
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
        collectFromDir(com.zxdesigner.util.StoragePermissionHelper.getPreferredZxRoot(context), list);
        File ext = context.getExternalFilesDir(null);
        if (ext != null) collectFromDir(new File(ext, "ZX Designer"), list);
        collectFromDir(new File(context.getFilesDir(), "projects"), list);
        Collections.sort(list, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return list;
    }

    private void collectFromDir(File root, List<ZxProject> out) {
        if (root == null || !root.exists()) return;
        File[] children = root.listFiles();
        if (children == null) return;
        for (File dir : children) {
            if (!dir.isDirectory()) continue;
            ZxProject p = loadProject(dir.getName());
            if (p != null) {
                boolean dup = false;
                for (ZxProject ex : out) {
                    if (ex.id.equals(p.id)) { dup = true; break; }
                }
                if (!dup) out.add(p);
            }
        }
    }

    public synchronized List<ZxProject> listRecentProjects(int limit) {
        List<ZxProject> all = listProjects();
        return all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }

    public synchronized void deleteProject(String projectId) {
        deleteRecursive(new File(projectsRoot, projectId));
        deleteRecursive(new File(context.getFilesDir(), "projects/" + projectId));
    }

    public synchronized ZxProject duplicateProject(String projectId) {
        ZxProject orig = loadProject(projectId);
        if (orig == null) return null;
        String json = gson.toJson(orig);
        ZxProject copy = gson.fromJson(json, ZxProject.class);
        copy.id = allocateNumericId();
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

    /** Creates a project directly from the compiled zx-templates.jar catalog! */
    public ZxProject createFromTemplate(String templateId) {
        TemplateDef def = ZxTemplateCatalog.find(templateId);
        ZxProject p = new ZxProject();
        p.id = allocateNumericId();
        p.appName = def.title;
        p.packageName = def.suggestedPackage;
        p.description = def.description;
        p.templateName = def.title;
        p.projectFramework = def.framework;
        if (def.backendType != null && !def.backendType.isEmpty()) {
            p.backend.type = def.backendType;
        }
        p.globalTheme.primaryColor = def.primaryHex;
        p.globalTheme.buttonColor = def.primaryHex;
        p.globalTheme.accentColor = def.accentHex;
        p.globalTheme.backgroundType = def.bgType;
        p.globalTheme.backgroundColor = def.bgStart;
        p.globalTheme.gradientStart = def.bgStart;
        p.globalTheme.gradientEnd = def.bgEnd;

        p.activities = ActivityTemplates.createDefaultProjectActivities();
        // Configure optional splash/login
        ZxActivitySpec splash = p.activities.get(0);
        ZxActivitySpec login = p.activities.get(1);
        ZxActivitySpec home = p.activities.get(3);
        splash.enabled = def.includeSplash;
        splash.included = def.includeSplash;
        login.enabled = def.includeLogin;
        login.included = def.includeLogin;

        if (!def.includeSplash) {
            splash.isStartActivity = false;
            home.isStartActivity = true;
        }

        // Populate rich widgets from zx-templates.jar
        if (!def.homeWidgets.isEmpty()) {
            home.widgets.clear();
            int z = 0;
            for (String[] row : def.homeWidgets) {
                ZxWidgetSpec w = new ZxWidgetSpec(
                        row[0], row[1], row[2],
                        Float.parseFloat(row[5]), Float.parseFloat(row[6]),
                        Float.parseFloat(row[7]), Float.parseFloat(row[8]));
                w.zIndex = z++;
                if ("TEXT".equals(row[0]) || row[0].contains("BUTTON")) {
                    w.setProp("text", row[3]);
                    w.setProp("bgColor", def.primaryHex);
                    w.setProp("gradientStart", def.primaryHex);
                    w.setProp("gradientEnd", def.accentHex);
                    w.setProp("textColor", "#04120A");
                    w.setProp("radius", "14");
                } else if ("INPUT".equals(row[0])) {
                    w.setProp("hint", row[3]);
                } else if ("SWITCH".equals(row[0])) {
                    w.setProp("text", row[3]);
                    w.setProp("checked", row[4]);
                } else if ("PROGRESS".equals(row[0])) {
                    w.setProp("progress", row[3]);
                    w.setProp("color", def.primaryHex);
                } else if ("CUSTOM_NAV".equals(row[0])) {
                    w.setProp("items", row[3]);
                    w.setProp("accentColor", def.primaryHex);
                } else if ("FLOATING_BUTTON".equals(row[0])) {
                    w.setProp("iconName", row[3]);
                    w.setProp("bgColor", def.primaryHex);
                } else {
                    w.setProp("title", row[3]);
                    w.setProp("subtitle", row[4]);
                    w.setProp("bgColor", "#14181F");
                    w.setProp("radius", "16");
                }
                home.widgets.add(w);
            }
        }

        // Pre-attach recommended Maven dependencies from template JAR
        for (String coord : def.requiredDeps) {
            com.zxdesigner.model.ZxLibrarySpec lib = new com.zxdesigner.model.ZxLibrarySpec();
            lib.type = com.zxdesigner.model.ZxLibrarySpec.TYPE_MAVEN;
            lib.coordinate = coord;
            lib.enabled = true;
            com.zxdesigner.library.LibraryValidator.validate(lib);
            p.libraries.add(lib);
        }

        saveProject(p);
        syncSourceFolder(p);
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
