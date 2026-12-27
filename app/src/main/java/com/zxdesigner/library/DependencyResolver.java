package com.zxdesigner.library;

import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxEventLogic;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxLogicBlock;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Automatically detects recommended/required Maven dependencies based on the project's
 * widgets, backend, logic blocks, and framework. Supports 1-tap Add, Maven Central link,
 * and direct JAR download from repo.maven.apache.org.
 */
public final class DependencyResolver {
    public static class Suggestion {
        public final String coordinate;
        public final String title;
        public final String reason;
        public final boolean jarDownloadable;

        public Suggestion(String coordinate, String title, String reason, boolean jarDownloadable) {
            this.coordinate = coordinate;
            this.title = title;
            this.reason = reason;
            this.jarDownloadable = jarDownloadable;
        }

        public String mavenPageUrl() {
            String[] p = coordinate.split(":");
            if (p.length >= 2) {
                return "https://central.sonatype.com/artifact/" + p[0] + "/" + p[1];
            }
            return "https://central.sonatype.com/";
        }

        public String directJarUrl() {
            String[] p = coordinate.split(":");
            if (p.length != 3) return "";
            String groupPath = p[0].replace('.', '/');
            return "https://repo.maven.apache.org/maven2/" + groupPath + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2] + ".jar";
        }
    }

    private DependencyResolver() {}

    public static List<Suggestion> detectMissing(ZxProject project) {
        Map<String, Suggestion> map = new LinkedHashMap<>();
        if (project == null) return new ArrayList<>();

        boolean hasApi = false, hasFb = false, hasSb = false, hasImg = false;
        if (project.backend != null) {
            hasFb |= ZxBackendSpec.TYPE_FIREBASE.equals(project.backend.type);
            hasSb |= ZxBackendSpec.TYPE_SUPABASE.equals(project.backend.type);
            hasApi |= ZxBackendSpec.TYPE_REST.equals(project.backend.type);
        }

        for (ZxActivitySpec a : project.activities) {
            for (ZxWidgetSpec w : a.widgets) {
                if (w.type.startsWith("FIREBASE_")) hasFb = true;
                if (w.type.startsWith("SUPABASE_")) hasSb = true;
                if ("API_DATA".equals(w.type)) hasApi = true;
                if (w.type.contains("IMAGE") || w.type.contains("BANNER")) hasImg = true;
            }
            if (a.eventLogic != null) {
                for (ZxEventLogic ev : a.eventLogic) {
                    if (ev.blocks == null) continue;
                    for (ZxLogicBlock b : ev.blocks) {
                        if ("HTTP_GET".equals(b.opcode)) hasApi = true;
                        if ("FIREBASE_PUSH".equals(b.opcode)) hasFb = true;
                        if ("SUPABASE_GET".equals(b.opcode)) hasSb = true;
                    }
                }
            }
        }

        if (hasApi || hasSb) {
            addIfMissing(project, map, new Suggestion("com.squareup.okhttp3:okhttp:4.12.0",
                    "OkHttp HTTP Client", "Needed for REST API / Supabase requests", true));
            addIfMissing(project, map, new Suggestion("com.google.code.gson:gson:2.11.0",
                    "Gson JSON Parser", "Recommended for parsing API JSON responses", true));
        }
        if (hasFb) {
            addIfMissing(project, map, new Suggestion("com.google.firebase:firebase-auth:23.1.0",
                    "Firebase Auth", "Used by Firebase Login widgets/backend", false));
            addIfMissing(project, map, new Suggestion("com.google.firebase:firebase-database:21.0.0",
                    "Firebase Realtime DB", "Used by Firebase Data widgets & push blocks", false));
        }
        if (hasImg) {
            addIfMissing(project, map, new Suggestion("com.github.bumptech.glide:glide:4.16.0",
                    "Glide Image Loader", "Optional smooth caching for Image/Banner cards", false));
        }
        if (ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework)) {
            addIfMissing(project, map, new Suggestion("androidx.navigation:navigation-compose:2.8.4",
                    "Navigation Compose", "Used for screen routing in Jetpack Compose projects", false));
        }
        return new ArrayList<>(map.values());
    }

    private static void addIfMissing(ZxProject project, Map<String, Suggestion> map, Suggestion s) {
        for (ZxLibrarySpec lib : project.libraries) {
            if (s.coordinate.equals(lib.coordinate) || (lib.coordinate != null && lib.coordinate.startsWith(s.coordinate.split(":")[0] + ":" + s.coordinate.split(":")[1] + ":"))) {
                return;
            }
        }
        map.put(s.coordinate, s);
    }

    public static File downloadJarToProject(Suggestion s, File libsDir) throws Exception {
        String urlStr = s.directJarUrl();
        if (urlStr.isEmpty()) throw new IllegalArgumentException("No direct JAR URL for " + s.coordinate);
        if (!libsDir.exists()) libsDir.mkdirs();
        String[] p = s.coordinate.split(":");
        File out = new File(libsDir, p[1] + "-" + p[2] + ".jar");
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setInstanceFollowRedirects(true);
        int code = conn.getResponseCode();
        if (code != 200) throw new IllegalStateException("Maven returned HTTP " + code + " (open Maven link for AAR)");
        try (InputStream in = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } finally {
            conn.disconnect();
        }
        return out;
    }
}
