package com.zxdesigner.icons;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import androidx.core.graphics.PathParser;

import com.google.gson.Gson;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Loads, searches, renders, and converts the 1,200+ bundled icons in assets/icon.pack.zip
 * directly into crisp Android Bitmaps or VectorDrawable XML files.
 */
public class IconPackManager {
    public static class IconItem {
        public String name;
        public String file;
        public String category;
    }

    public static class IconManifest {
        public String packName;
        public String license;
        public String version;
        public int totalIcons;
        public List<IconItem> icons = new ArrayList<>();
    }

    private static final Pattern PATH_D = Pattern.compile("<path[^>]*\\bd=\"([^\"]+)\"");
    private static final Pattern CIRCLE_P = Pattern.compile("<circle[^>]*\\bcx=\"([^\"]+)\"[^>]*\\bcy=\"([^\"]+)\"[^>]*\\br=\"([^\"]+)\"");
    private static final Pattern LINE_P = Pattern.compile("<line[^>]*\\bx1=\"([^\"]+)\"[^>]*\\by1=\"([^\"]+)\"[^>]*\\bx2=\"([^\"]+)\"[^>]*\\by2=\"([^\"]+)\"");
    private static final Pattern RECT_P = Pattern.compile("<rect[^>]*\\bx=\"([^\"]+)\"[^>]*\\by=\"([^\"]+)\"[^>]*\\bwidth=\"([^\"]+)\"[^>]*\\bheight=\"([^\"]+)\"");

    private final Context context;
    private IconManifest manifest;
    private final Map<String, String> svgCache = new HashMap<>();

    public IconPackManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public synchronized IconManifest loadManifest() {
        if (manifest != null) return manifest;
        try (InputStream is = context.getAssets().open("icon.pack.zip");
             ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if ("index.json".equals(e.getName())) {
                    manifest = new Gson().fromJson(new InputStreamReader(zis, StandardCharsets.UTF_8), IconManifest.class);
                    break;
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        if (manifest == null) manifest = new IconManifest();
        return manifest;
    }

    public List<String> getCategories() {
        Set<String> cats = new LinkedHashSet<>();
        cats.add("All");
        for (IconItem item : loadManifest().icons) {
            if (item.category != null && !item.category.isEmpty()) cats.add(item.category);
        }
        return new ArrayList<>(cats);
    }

    public List<IconItem> search(String query, String category) {
        String q = query == null ? "" : query.trim().toLowerCase();
        String cat = category == null ? "All" : category;
        List<IconItem> out = new ArrayList<>();
        for (IconItem item : loadManifest().icons) {
            if (!"All".equalsIgnoreCase(cat) && !cat.equalsIgnoreCase(item.category)) continue;
            if (!q.isEmpty() && !item.name.toLowerCase().contains(q)) continue;
            out.add(item);
        }
        return out;
    }

    public synchronized String readSvg(String entryPath) {
        if (svgCache.containsKey(entryPath)) return svgCache.get(entryPath);
        try (InputStream is = context.getAssets().open("icon.pack.zip");
             ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry e;
            byte[] buf = new byte[4096];
            while ((e = zis.getNextEntry()) != null) {
                if (entryPath.equals(e.getName())) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    int n;
                    while ((n = zis.read(buf)) > 0) out.write(buf, 0, n);
                    String svg = out.toString("UTF-8");
                    if (svgCache.size() < 250) svgCache.put(entryPath, svg);
                    return svg;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public Bitmap renderBitmap(String entryPath, int sizePx, int strokeColor) {
        Bitmap bm = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bm);
        float scale = sizePx / 24f;
        canvas.scale(scale, scale);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(strokeColor);
        p.setStrokeWidth(2.0f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        String svg = readSvg(entryPath);
        if (svg.isEmpty()) return bm;

        Matcher pm = PATH_D.matcher(svg);
        while (pm.find()) {
            try {
                Path path = PathParser.createPathFromPathData(pm.group(1));
                if (path != null) canvas.drawPath(path, p);
            } catch (Exception ignored) {}
        }
        Matcher cm = CIRCLE_P.matcher(svg);
        while (cm.find()) {
            canvas.drawCircle(f(cm.group(1)), f(cm.group(2)), f(cm.group(3)), p);
        }
        Matcher lm = LINE_P.matcher(svg);
        while (lm.find()) {
            canvas.drawLine(f(lm.group(1)), f(lm.group(2)), f(lm.group(3)), f(lm.group(4)), p);
        }
        Matcher rm = RECT_P.matcher(svg);
        while (rm.find()) {
            float x = f(rm.group(1)), y = f(rm.group(2)), w = f(rm.group(3)), h = f(rm.group(4));
            canvas.drawRoundRect(x, y, x + w, y + h, 2f, 2f, p);
        }
        return bm;
    }

    public String toVectorDrawableXml(String entryPath, String hexColor) {
        String svg = readSvg(entryPath);
        StringBuilder paths = new StringBuilder();
        Matcher pm = PATH_D.matcher(svg);
        while (pm.find()) {
            paths.append("    <path android:pathData=\"").append(pm.group(1))
                 .append("\" android:strokeColor=\"").append(hexColor)
                 .append("\" android:strokeWidth=\"2\" android:strokeLineCap=\"round\" android:strokeLineJoin=\"round\" />\n");
        }
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
               "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
               "    android:width=\"24dp\" android:height=\"24dp\" android:viewportWidth=\"24\" android:viewportHeight=\"24\">\n" +
               paths +
               "</vector>\n";
    }

    private float f(String s) {
        try { return Float.parseFloat(s); } catch (Exception e) { return 0f; }
    }
}
