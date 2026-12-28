package com.zxdesigner.codegen;

import android.content.Context;

import com.google.gson.GsonBuilder;
import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxLibrarySpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.model.ZxWidgetSpec;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generates a complete, standalone, compilable Android project from a ZxProject JSON schema.
 * Supports both Gradle/GitHub Actions builds and the portable ZX Toolchain script (aapt2+ecj+d8+apksigner).
 */
public final class ProjectCodeGenerator {
    private ProjectCodeGenerator() {}

    public static class GeneratedOutput {
        public final File rootDir;
        public final int activityCount;
        public final int widgetCount;
        public final List<String> files = new ArrayList<>();

        public GeneratedOutput(File rootDir, int activityCount, int widgetCount) {
            this.rootDir = rootDir;
            this.activityCount = activityCount;
            this.widgetCount = widgetCount;
        }
    }

    public static GeneratedOutput generateProject(Context ctx, ZxProject project, File outRoot) throws Exception {
        if (project != null && project.backend != null && project.backend.adsEnabled
                && com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB.equals(project.backend.adsProvider)
                && !project.backend.adsTestMode) {
            com.zxdesigner.backend.BackendValidator.ValidationResult adsCheck =
                    com.zxdesigner.backend.BackendValidator.validateAdMobIds(project.backend.admobAppId,
                            project.backend.admobBannerId, project.backend.admobInterstitialId, project.backend.admobRewardedId);
            if (!adsCheck.ok) throw new IllegalArgumentException(adsCheck.message);
        }
        if (outRoot.exists()) deleteRecursive(outRoot);
        outRoot.mkdirs();

        String pkg = sanitizePackage(project.packageName);
        String pkgPath = pkg.replace('.', '/');

        File appDir = new File(outRoot, "app");
        File mainDir = new File(appDir, "src/main");
        File javaDir = new File(mainDir, "java/" + pkgPath);
        File resLayout = new File(mainDir, "res/layout");
        File resValues = new File(mainDir, "res/values");
        File resDrawable = new File(mainDir, "res/drawable");
        File assetsDir = new File(mainDir, "assets");
        File wfDir = new File(outRoot, ".github/workflows");

        javaDir.mkdirs();
        resLayout.mkdirs();
        resValues.mkdirs();
        resDrawable.mkdirs();
        assetsDir.mkdirs();
        wfDir.mkdirs();

        List<ZxActivitySpec> active = new ArrayList<>();
        for (ZxActivitySpec a : project.activities) {
            if (a.enabled && a.included) active.add(a);
        }
        ZxActivitySpec startAct = project.findStartActivity();
        if (active.isEmpty() && startAct != null) active.add(startAct);

        int widgetTotal = 0;

        // 0. Auto-sync backend permissions & components whenever backend is enabled
        com.zxdesigner.backend.BackendCodeGenerator.ensurePermissionsAndComponents(project);

        // 1. Save full schema JSON inside assets
        File schemaFile = new File(assetsDir, "zx_project.json");
        writeText(schemaFile, new GsonBuilder().setPrettyPrinting().create().toJson(project));

        if (ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework)) {
            widgetTotal = ComposeCodeGenerator.generate(project, active, startAct, outRoot);
            if (ctx == null || com.zxdesigner.util.ZxPrefs.autoBackendHelpers(ctx)) {
                com.zxdesigner.backend.BackendCodeGenerator.generateHelpers(project, pkg, javaDir, appDir, assetsDir);
            }
            if (ctx != null) {
                copyAssetIfExists(ctx, "toolchain/ci/build-apk.yml", new File(wfDir, "build-apk.yml"));
            }
        } else {
            // 2. Write AndroidManifest.xml
            String manifest = buildManifest(pkg, project, active, startAct);
            File manifestFile = new File(mainDir, "AndroidManifest.xml");
            writeText(manifestFile, manifest);

            // 3. Write values (strings.xml, colors.xml, styles.xml)
            writeText(new File(resValues, "strings.xml"), buildStringsXml(project));
            writeText(new File(resValues, "colors.xml"), buildColorsXml(project.globalTheme));
            writeText(new File(resValues, "styles.xml"), buildStylesXml(project.globalTheme));

            // 4. Write safe launcher icon drawable XML (works on API 24+ with aapt2)
            writeText(new File(resDrawable, "zx_app_icon.xml"), buildIconDrawable(project.globalTheme.primaryColor));
            boolean hasUserIcon = false;
            if (ctx != null && project.iconPath != null && !project.iconPath.isEmpty()) {
                File iconSrc = new File(project.iconPath);
                String low = iconSrc.getName().toLowerCase();
                if (iconSrc.exists() && iconSrc.isFile() && (low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg"))) {
                    hasUserIcon = true;
                }
            }
            if (hasUserIcon) {
                writeText(new File(mainDir, "AndroidManifest.xml"), manifest.replace("@drawable/zx_app_icon", "@drawable/zx_app_icon_img"));
            }

            // 4b. Convert bundled Lucide icon-pack SVGs into vector drawables used by
            // generated HEADER/MENU/ICON widgets, so the APK ships real Material-style icons.
            try {
                // Guaranteed fallbacks so generated R.drawable references always resolve,
                // even if an SVG has no <path> elements or the pack entry is missing.
                writeText(new File(resDrawable, "zx_icon_menu.xml"), buildFallbackIconDrawable("menu"));
                writeText(new File(resDrawable, "zx_icon_close.xml"), buildFallbackIconDrawable("close"));
                writeText(new File(resDrawable, "zx_icon_search.xml"), buildFallbackIconDrawable("search"));
                writeText(new File(resDrawable, "zx_icon_chevron_right.xml"), buildFallbackIconDrawable("chevron"));
                if (ctx == null) throw new IllegalStateException("no context for icon pack");
                com.zxdesigner.icons.IconPackManager iconMgr = new com.zxdesigner.icons.IconPackManager(ctx);
                String menuXml = iconMgr.toVectorDrawableXml("svg/menu.svg", "#FFFFFF");
                if (menuXml != null && menuXml.contains("<path")) writeText(new File(resDrawable, "zx_icon_menu.xml"), menuXml);
                String closeXml = iconMgr.toVectorDrawableXml("svg/x.svg", "#FFFFFF");
                if (closeXml != null && closeXml.contains("<path")) writeText(new File(resDrawable, "zx_icon_close.xml"), closeXml);
                String searchXml = iconMgr.toVectorDrawableXml("svg/search.svg", "#9AA4B2");
                if (searchXml != null && searchXml.contains("<path")) writeText(new File(resDrawable, "zx_icon_search.xml"), searchXml);
                String chevXml = iconMgr.toVectorDrawableXml("svg/chevron-right.svg", "#00FF87");
                if (chevXml != null && chevXml.contains("<path")) writeText(new File(resDrawable, "zx_icon_chevron_right.xml"), chevXml);
                java.util.Set<String> iconFiles = new java.util.LinkedHashSet<>();
                for (ZxActivitySpec a : project.activities) {
                    if (a.widgets == null) continue;
                    for (ZxWidgetSpec w : a.widgets) {
                        String f = w.prop("iconPackFile", "");
                        if (f != null && !f.trim().isEmpty()) iconFiles.add(f.trim());
                    }
                }
                int iconIdx = 0;
                for (String f : iconFiles) {
                    String hex = "#00FF87";
                    String xml = iconMgr.toVectorDrawableXml(f, hex);
                    if (xml != null && xml.contains("<path")) {
                        writeText(new File(resDrawable, "zx_icon_user_" + iconIdx + ".xml"), xml);
                    }
                    iconIdx++;
                }
            } catch (Exception ignored) {}

            // 5. Generate XML layout + pure Android SDK Java Activity for each enabled activity
            for (ZxActivitySpec act : active) {
                String className = sanitizeClassName(act.name);
                String layoutName = "activity_" + toSnakeCase(className);
                ZxThemeSpec theme = act.useCustomTheme ? act.themeOverride : project.globalTheme;

                writeText(new File(resLayout, layoutName + ".xml"), buildLayoutXml(act, theme));
                writeText(new File(javaDir, className + ".java"),
                        buildActivityJava(pkg, className, layoutName, act, theme, project));
                widgetTotal += act.widgets != null ? act.widgets.size() : 0;
            }

            // 5b. Auto-generate ZxUiHelper.java + active backend helper (Firebase/Supabase/REST/Other)
            //     and safely copy client-only google-services.json if configured.
            if (ctx == null || com.zxdesigner.util.ZxPrefs.autoBackendHelpers(ctx)) {
                com.zxdesigner.backend.BackendCodeGenerator.generateHelpers(project, pkg, javaDir, appDir, assetsDir);
            }

            // 6. Write Gradle files (for Android Studio & GitHub Actions)
            writeText(new File(outRoot, "settings.gradle"),
                    "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n" +
                    "dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\n" +
                    "rootProject.name = \"" + escapeJava(project.appName) + "\"\ninclude ':app'\n");
            writeText(new File(outRoot, "build.gradle"),
                    "plugins { id 'com.android.application' version '8.6.1' apply false }\n");
            writeText(new File(outRoot, "gradle.properties"),
                    "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\n" +
                    "android.useAndroidX=true\n");
            writeText(new File(appDir, "build.gradle"), buildAppGradle(pkg, project));

            // 6b. Copy project-local libraries (public ZX Designer/<id>/libs + legacy filesDir/projects/<id>/libs)
            if (ctx != null) {
                try {
                    File dstLibsDir = new File(appDir, "libs");
                    File pubLibsDir = new File(new File(com.zxdesigner.util.StoragePermissionHelper.getPreferredZxRoot(ctx), project.id), "libs");
                    File legacyLibsDir = new File(ctx.getFilesDir(), "projects/" + project.id + "/libs");
                    copyMatchingFiles(pubLibsDir, dstLibsDir, ".jar", ".aar");
                    copyMatchingFiles(legacyLibsDir, dstLibsDir, ".jar", ".aar");
                } catch (Exception ignored) {}

                // 6c. Copy user-imported project assets & real app icon into assets/zx_assets/
                try {
                    File zxAssetsOut = new File(assetsDir, "zx_assets");
                    if (project.iconPath != null && !project.iconPath.isEmpty()) {
                        File iconSrc = new File(project.iconPath);
                        if (iconSrc.exists() && iconSrc.isFile()) {
                            String low = iconSrc.getName().toLowerCase();
                            if (low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg")) {
                                String ext = low.endsWith(".png") ? ".png" : ".jpg";
                                copyFile(iconSrc, new File(resDrawable, "zx_app_icon_img" + ext));
                            }
                            if (!zxAssetsOut.exists()) zxAssetsOut.mkdirs();
                            copyFile(iconSrc, new File(zxAssetsOut, iconSrc.getName()));
                        }
                    }
                    if (project.assets != null) {
                        for (com.zxdesigner.model.ZxAssetSpec asset : project.assets) {
                            if (asset == null || asset.filePath == null || asset.filePath.isEmpty()) continue;
                            File af = new File(asset.filePath);
                            if (af.exists() && af.isFile() && af.length() <= 10 * 1024 * 1024) {
                                if (!zxAssetsOut.exists()) zxAssetsOut.mkdirs();
                                copyFile(af, new File(zxAssetsOut, af.getName()));
                            }
                        }
                    }
                } catch (Exception ignored) {}

                // 7. Copy CI workflow & portable build script from assets/toolchain if available
                copyAssetIfExists(ctx, "toolchain/ci/build-apk.yml", new File(wfDir, "build-apk.yml"));
                copyAssetIfExists(ctx, "toolchain/template/zx_build.sh", new File(outRoot, "zx_build.sh"));
                new File(outRoot, "zx_build.sh").setExecutable(true);
            }
        }

        // 8. README
        boolean generatedAdMob = project.backend != null && project.backend.adsEnabled
                && ZxBackendSpec.ADS_ADMOB.equals(project.backend.adsProvider);
        String buildInstructions = ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework)
                ? "Import this folder in Android Studio and build with Gradle, or push to GitHub to run `.github/workflows/build-apk.yml`.\n"
                : "Push to GitHub to run `.github/workflows/build-apk.yml`, or import this folder in Android Studio and run `assembleDebug`.\n";
        String backendNotes = ""
                + "## Backend Setup\n"
                + "- Firebase: register the exact Android package in Firebase, enable the providers/services you use, import its matching `google-services.json`, and configure secure Realtime Database / Firestore rules. Generated REST helpers cover Email/Password Auth, RTDB, and Firestore. Storage and FCM switches currently add setup scaffolding, not complete upload/receive workflows.\n"
                + "- Supabase: use the project URL and public publishable/legacy anon key only; enable Auth as needed, create tables, and configure Row Level Security policies. Generated helpers cover Auth and PostgREST requests; Storage currently provides a public-bucket URL helper, not a general upload client.\n\n";
        String adsNotes = generatedAdMob
                ? "\n## Google AdMob\nThe official Google Mobile Ads SDK is included in Gradle builds. Test mode uses Google's sample App ID and test banner/interstitial/rewarded units. For live ads, turn test mode off and enter your own AdMob App ID and all three ad-unit IDs. The bundled offline compiler does not download Google Maven AARs; use Android Studio or the included GitHub Actions Gradle workflow. Actual serving also depends on valid AdMob setup, app approval, network availability, and policy compliance.\n"
                : "";
        writeText(new File(outRoot, "README.md"),
                "# " + project.appName + "\n\n" +
                "Generated by **ZX Designer v2**.\n\n" +
                "- Package: `" + pkg + "`\n" +
                "- Version: `" + project.versionName + "` (" + project.versionCode + ")\n" +
                "- Activities: " + active.size() + "\n" +
                "- Widgets: " + widgetTotal + "\n" +
                "- Backend: " + (project.backend != null ? project.backend.displayLabel() : "None") + "\n\n" +
                "## Security Note\nNo Firebase private credentials or Supabase `service_role` keys are embedded in this project. Never put server secrets in a mobile client.\n\n" +
                backendNotes +
                "## Build APK\n" + buildInstructions + adsNotes);

        // 9. Sketchware-style project lib/ folder: copy every bundled dependency
        //    (jar + aar) into <project>/lib/ so the exported project is fully
        //    self-contained and the on-device compiler resolves deps from the
        //    project itself (LocalApkCompiler reads lib/ and libs/). This is the
        //    same layout Sketchware uses: all of a project's libraries live in
        //    its lib folder, not scattered in the toolchain.
        if (ctx != null) {
            copyBundledDepsToLib(ctx, outRoot);
        }

        GeneratedOutput out = new GeneratedOutput(outRoot, active.size(), widgetTotal);
        collectFiles(outRoot, outRoot, out.files);
        return out;
    }

    /**
     * Copies all bundled toolchain dependencies (toolchain/deps/*.{jar,aar}) into
     * the generated project's lib/ folder. Source preference: the already-extracted
     * toolchain on disk (fast, SHA-verified), falling back to raw assets.
     * Best-effort: any failure is swallowed so generation never breaks because of lib/.
     */
    private static void copyBundledDepsToLib(Context ctx, File outRoot) {
        try {
            File libDir = new File(outRoot, "lib");
            if (!libDir.exists()) libDir.mkdirs();
            // 1) From extracted toolchain deps dir (preferred)
            File extractedDeps = new File(ctx.getFilesDir(), "toolchain/deps");
            File[] files = extractedDeps.listFiles();
            if (files != null && files.length > 0) {
                for (File f : files) {
                    String n = f.getName().toLowerCase();
                    if (f.isFile() && (n.endsWith(".jar") || n.endsWith(".aar"))) {
                        copyFile(f, new File(libDir, f.getName()));
                    }
                }
                return;
            }
            // 2) Fallback: copy straight from assets
            String[] assetFiles = ctx.getAssets().list("toolchain/deps");
            if (assetFiles != null) {
                for (String name : assetFiles) {
                    String n = name.toLowerCase();
                    if (n.endsWith(".jar") || n.endsWith(".aar")) {
                        copyAssetIfExists(ctx, "toolchain/deps/" + name, new File(libDir, name));
                    }
                }
            }
        } catch (Exception ignored) {
            // lib/ copy is best-effort; on-device build also reads toolchain deps/
        }
    }

    public static File zipDirectory(File sourceDir, File destZip) throws Exception {
        if (destZip.getParentFile() != null && !destZip.getParentFile().exists()) {
            destZip.getParentFile().mkdirs();
        }
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(destZip))) {
            zipRecursive(sourceDir, sourceDir, zos);
        }
        return destZip;
    }

    private static void zipRecursive(File root, File current, ZipOutputStream zos) throws Exception {
        File[] children = current.listFiles();
        if (children == null) return;
        byte[] buf = new byte[8192];
        for (File f : children) {
            String rel = root.toURI().relativize(f.toURI()).getPath();
            if (f.isDirectory()) {
                zipRecursive(root, f, zos);
            } else {
                zos.putNextEntry(new ZipEntry(rel));
                try (FileInputStream in = new FileInputStream(f)) {
                    int n;
                    while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                }
                zos.closeEntry();
            }
        }
    }

    private static void copyFile(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static String buildManifest(String pkg, ZxProject project, List<ZxActivitySpec> active, ZxActivitySpec start) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"\n");
        sb.append("    package=\"").append(pkg).append("\"\n");
        sb.append("    android:versionCode=\"").append(Math.max(1, project.versionCode)).append("\"\n");
        sb.append("    android:versionName=\"").append(escapeXml(project.versionName)).append("\">\n\n");
        sb.append("    <uses-sdk android:minSdkVersion=\"24\" android:targetSdkVersion=\"34\" />\n");
        for (String perm : project.permissions) {
            sb.append("    <uses-permission android:name=\"").append(escapeXml(perm)).append("\" />\n");
        }
        sb.append("\n    <application\n");
        sb.append("        android:label=\"@string/app_name\"\n");
        sb.append("        android:icon=\"@drawable/zx_app_icon\"\n");
        sb.append("        android:theme=\"@style/ZxAppTheme\">\n");

        if (project.backend != null && project.backend.adsEnabled
                && com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB.equals(project.backend.adsProvider)) {
            String appId = project.backend.adsTestMode
                    ? "ca-app-pub-3940256099942544~3347511713"
                    : (project.backend.admobAppId == null || project.backend.admobAppId.trim().isEmpty()
                        ? "ca-app-pub-3940256099942544~3347511713" : project.backend.admobAppId.trim());
            sb.append("        <meta-data\n");
            sb.append("            android:name=\"com.google.android.gms.ads.APPLICATION_ID\"\n");
            sb.append("            android:value=\"").append(escapeXml(appId)).append("\" />\n");
        }

        for (ZxActivitySpec a : active) {
            String cls = sanitizeClassName(a.name);
            boolean isLauncher = (start != null && start.id.equals(a.id));
            sb.append("        <activity android:name=\".").append(cls).append("\"");
            sb.append(" android:exported=\"").append(isLauncher ? "true" : "false").append("\"");
            if (isLauncher) {
                sb.append(">\n            <intent-filter>\n");
                sb.append("                <action android:name=\"android.intent.action.MAIN\" />\n");
                sb.append("                <category android:name=\"android.intent.category.LAUNCHER\" />\n");
                sb.append("            </intent-filter>\n        </activity>\n");
            } else {
                sb.append(" />\n");
            }
        }
        sb.append("    </application>\n</manifest>\n");
        return sb.toString();
    }

    private static String buildStringsXml(ZxProject p) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");
        sb.append("    <string name=\"app_name\">").append(escapeXml(p.appName)).append("</string>\n");
        sb.append("    <string name=\"app_description\">").append(escapeXml(p.description)).append("</string>\n");
        if (p.customStrings != null) {
            for (java.util.Map.Entry<String, String> e : p.customStrings.entrySet()) {
                if (e.getKey() == null || e.getKey().trim().isEmpty()) continue;
                String safeKey = e.getKey().trim().toLowerCase().replaceAll("[^a-z0-9_]", "_");
                if (safeKey.isEmpty() || Character.isDigit(safeKey.charAt(0))) safeKey = "str_" + safeKey;
                sb.append("    <string name=\"").append(safeKey).append("\">")
                        .append(escapeXml(e.getValue() != null ? e.getValue() : "")).append("</string>\n");
            }
        }
        sb.append("</resources>\n");
        return sb.toString();
    }

    private static String buildColorsXml(ZxThemeSpec t) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n" +
                "    <color name=\"zx_bg\">" + safeHex(t.backgroundColor, "#060608") + "</color>\n" +
                "    <color name=\"zx_primary\">" + safeHex(t.primaryColor, "#00FF87") + "</color>\n" +
                "    <color name=\"zx_accent\">" + safeHex(t.accentColor, "#00E5FF") + "</color>\n" +
                "    <color name=\"zx_card\">" + safeHex(t.cardColor, "#13161B") + "</color>\n" +
                "    <color name=\"zx_text\">" + safeHex(t.textColor, "#F5F7FA") + "</color>\n" +
                "</resources>\n";
    }

    private static String buildStylesXml(ZxThemeSpec t) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n" +
                "    <style name=\"ZxAppTheme\" parent=\"@android:style/Theme.Material.NoActionBar\">\n" +
                "        <item name=\"android:windowBackground\">@color/zx_bg</item>\n" +
                "        <item name=\"android:colorPrimary\">@color/zx_primary</item>\n" +
                "        <item name=\"android:colorAccent\">@color/zx_accent</item>\n" +
                "        <item name=\"android:statusBarColor\">@color/zx_bg</item>\n" +
                "        <item name=\"android:navigationBarColor\">@color/zx_bg</item>\n" +
                "    </style>\n</resources>\n";
    }

    private static String buildIconDrawable(String primaryHex) {
        String p = safeHex(primaryHex, "#00FF87");
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\" android:shape=\"rectangle\">\n" +
                "    <solid android:color=\"#0B120E\" />\n" +
                "    <corners android:radius=\"24dp\" />\n" +
                "    <stroke android:width=\"4dp\" android:color=\"" + p + "\" />\n" +
                "</shape>\n";
    }

    private static String buildLayoutXml(ZxActivitySpec act, ZxThemeSpec theme) {
        String bg = safeHex(theme.backgroundColor, "#060608");
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<FrameLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
                "    android:layout_width=\"match_parent\"\n" +
                "    android:layout_height=\"match_parent\"\n" +
                "    android:background=\"" + bg + "\">\n" +
                "    <ScrollView\n" +
                "        android:layout_width=\"match_parent\"\n" +
                "        android:layout_height=\"match_parent\"\n" +
                "        android:fillViewport=\"true\">\n" +
                "        <LinearLayout\n" +
                "            android:id=\"@+id/zx_root\"\n" +
                "            android:layout_width=\"match_parent\"\n" +
                "            android:layout_height=\"wrap_content\"\n" +
                "            android:orientation=\"vertical\"\n" +
                "            android:padding=\"16dp\" />\n" +
                "    </ScrollView>\n" +
                "    <LinearLayout\n" +
                "        android:id=\"@+id/zx_drawer_panel\"\n" +
                "        android:layout_width=\"300dp\"\n" +
                "        android:layout_height=\"match_parent\"\n" +
                "        android:layout_gravity=\"start\"\n" +
                "        android:orientation=\"vertical\"\n" +
                "        android:visibility=\"gone\"\n" +
                "        android:background=\"#10141B\"\n" +
                "        android:padding=\"16dp\" />\n" +
                "    <View\n" +
                "        android:id=\"@+id/zx_drawer_scrim\"\n" +
                "        android:layout_width=\"match_parent\"\n" +
                "        android:layout_height=\"match_parent\"\n" +
                "        android:background=\"#AA000000\"\n" +
                "        android:visibility=\"gone\" />\n" +
                "</FrameLayout>\n";
    }

    private static String buildActivityJava(String pkg, String cls, String layoutName,
                                            ZxActivitySpec act, ZxThemeSpec theme, ZxProject project) {
        StringBuilder sb = new StringBuilder();
        sb.append("package ").append(pkg).append(";\n\n");
        sb.append("import android.app.Activity;\n");
        sb.append("import android.content.Intent;\n");
        sb.append("import android.graphics.Color;\n");
        sb.append("import android.graphics.Typeface;\n");
        sb.append("import android.graphics.drawable.GradientDrawable;\n");
        sb.append("import android.net.Uri;\n");
        sb.append("import android.os.Bundle;\n");
        sb.append("import android.view.Gravity;\n");
        sb.append("import android.view.View;\n");
        sb.append("import android.widget.Button;\n");
        sb.append("import android.widget.EditText;\n");
        sb.append("import android.widget.LinearLayout;\n");
        sb.append("import android.widget.Switch;\n");
        sb.append("import android.widget.TextView;\n");
        sb.append("import android.widget.Toast;\n");
        sb.append("import android.widget.CheckBox;\n");
        sb.append("import android.widget.ImageView;\n");
        sb.append("import android.widget.ProgressBar;\n");
        sb.append("import android.widget.RadioButton;\n");
        sb.append("import android.widget.RatingBar;\n");
        sb.append("import android.widget.SeekBar;\n");
        sb.append("import android.text.InputType;\n");
        sb.append("import android.view.ViewGroup;\n");
        sb.append("import android.graphics.BitmapFactory;\n");
        sb.append("import android.os.Handler;\n");
        sb.append("import android.os.Looper;\n");
        sb.append("import android.text.Editable;\n");
        sb.append("import android.text.TextWatcher;\n");
        sb.append("import android.widget.FrameLayout;\n");
        sb.append("import android.widget.HorizontalScrollView;\n");
        sb.append("import android.widget.ImageButton;\n");
        sb.append("import android.widget.ScrollView;\n");
        sb.append("import android.widget.Spinner;\n");
        sb.append("import android.widget.ArrayAdapter;\n");
        sb.append("import java.io.BufferedReader;\n");
        sb.append("import java.io.InputStreamReader;\n");
        sb.append("import java.net.HttpURLConnection;\n");
        sb.append("import java.net.URL;\n");
        sb.append("import java.io.File;\n\n");
        sb.append("public class ").append(cls).append(" extends Activity {\n");
        sb.append("    private boolean zxDrawerOpen = false;\n");
        sb.append("    private final java.util.Map<String, View> zxViews = new java.util.HashMap<String, View>();\n");
        sb.append("    private void zxToggleDrawer() {\n");
        sb.append("        View panel = findViewById(R.id.zx_drawer_panel);\n");
        sb.append("        View scrim = findViewById(R.id.zx_drawer_scrim);\n");
        sb.append("        if (panel == null) return;\n");
        sb.append("        zxDrawerOpen = !zxDrawerOpen;\n");
        sb.append("        panel.setVisibility(zxDrawerOpen ? View.VISIBLE : View.GONE);\n");
        sb.append("        if (scrim != null) { scrim.setVisibility(zxDrawerOpen ? View.VISIBLE : View.GONE); scrim.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (zxDrawerOpen) zxToggleDrawer(); } }); }\n");
        sb.append("    }\n");
        sb.append("    @Override\n");
        sb.append("    protected void onCreate(Bundle savedInstanceState) {\n");
        sb.append("        super.onCreate(savedInstanceState);\n");
        sb.append("        setContentView(R.layout.").append(layoutName).append(");\n");
        sb.append("        LinearLayout root = findViewById(R.id.zx_root);\n");
        if ("GRADIENT".equals(theme.backgroundType)) {
            sb.append("        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.parseColor(\"")
                    .append(safeHex(theme.gradientStart, "#050507")).append("\"), Color.parseColor(\"")
                    .append(safeHex(theme.gradientEnd, "#0D2B1D")).append("\")});\n");
            sb.append("        root.setBackground(bg);\n");
        }
        sb.append("        float d = getResources().getDisplayMetrics().density;\n\n");

        for (int i = 0; i < act.widgets.size(); i++) {
            ZxWidgetSpec w = act.widgets.get(i);
            String var = "w" + i;
            String wtype = w.type != null ? w.type : "TEXT";
            if ("HEADER".equals(wtype)) {
                String hTitle = escapeJava(w.prop("title", w.label));
                String hSub = escapeJava(w.prop("subtitle", ""));
                String hBg = safeHex(w.prop("bgColor", "#0D2F20"), "#0D2F20");
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.HORIZONTAL);\n");
                sb.append("        ").append(var).append(".setGravity(Gravity.CENTER_VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(10*d), (int)(8*d), (int)(14*d), (int)(8*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(hBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(14 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                if ("true".equalsIgnoreCase(w.prop("showMenu", "true"))) {
                    sb.append("        ImageButton ").append(var).append("Menu = new ImageButton(this);\n");
                    sb.append("        ").append(var).append("Menu.setImageResource(R.drawable.zx_icon_menu);\n");
                    sb.append("        ").append(var).append("Menu.setBackgroundColor(Color.TRANSPARENT);\n");
                    sb.append("        LinearLayout.LayoutParams ").append(var).append("MenuLp = new LinearLayout.LayoutParams((int)(44*d), (int)(44*d));\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("Menu, ").append(var).append("MenuLp);\n");
                    sb.append("        ").append(var).append("Menu.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { zxToggleDrawer();");
                    if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type) && !ZxActionSpec.TOGGLE_DRAWER.equals(w.action.type)) {
                        appendActionBody(sb, " ", w.action, project);
                    }
                    sb.append(" } });\n");
                }
                sb.append("        LinearLayout ").append(var).append("Col = new LinearLayout(this);\n");
                sb.append("        ").append(var).append("Col.setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        TextView ").append(var).append("Title = new TextView(this);\n");
                sb.append("        ").append(var).append("Title.setText(\"").append(hTitle).append("\");\n");
                sb.append("        ").append(var).append("Title.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("Title.setTextSize(17f);\n");
                sb.append("        ").append(var).append("Title.setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append("Col.addView(").append(var).append("Title);\n");
                if (!hSub.isEmpty()) {
                    sb.append("        TextView ").append(var).append("Sub = new TextView(this);\n");
                    sb.append("        ").append(var).append("Sub.setText(\"").append(hSub).append("\");\n");
                    sb.append("        ").append(var).append("Sub.setTextColor(Color.parseColor(\"#B9C4D6\"));\n");
                    sb.append("        ").append(var).append("Sub.setTextSize(12f);\n");
                    sb.append("        ").append(var).append("Col.addView(").append(var).append("Sub);\n");
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("ColLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);\n");
                sb.append("        ").append(var).append("ColLp.leftMargin = (int)(8*d);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Col, ").append(var).append("ColLp);\n");
                appendActionJava(sb, var + "Title", w.action, project);
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(58*d));\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, 0, 0, (int)(10*d));\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("MENU_DRAWER".equals(wtype)) {
                String mTitle = escapeJava(w.prop("title", "Menu"));
                String mBg = safeHex(w.prop("bgColor", "#10141B"), "#10141B");
                String mAccent = safeHex(w.prop("accentColor", theme.primaryColor), "#00FF87");
                String[] mItems = splitItems(w.prop("items", "Home,Profile,Settings,About"));
                sb.append("        { LinearLayout zxPanel = findViewById(R.id.zx_drawer_panel);\n");
                sb.append("        if (zxPanel != null) {\n");
                sb.append("        zxPanel.setBackgroundColor(Color.parseColor(\"").append(mBg).append("\"));\n");
                sb.append("        LinearLayout zxHead = new LinearLayout(this); zxHead.setOrientation(LinearLayout.HORIZONTAL); zxHead.setGravity(Gravity.CENTER_VERTICAL);\n");
                sb.append("        TextView zxPanelTitle = new TextView(this); zxPanelTitle.setText(\"").append(mTitle).append("\"); zxPanelTitle.setTextColor(Color.parseColor(\"").append(mAccent).append("\")); zxPanelTitle.setTextSize(20f); zxPanelTitle.setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        zxHead.addView(zxPanelTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));\n");
                sb.append("        ImageButton zxClose = new ImageButton(this); zxClose.setImageResource(R.drawable.zx_icon_close); zxClose.setBackgroundColor(Color.TRANSPARENT);\n");
                sb.append("        zxClose.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { zxToggleDrawer(); } });\n");
                sb.append("        zxHead.addView(zxClose, new LinearLayout.LayoutParams((int)(40*d), (int)(40*d)));\n");
                sb.append("        zxPanel.addView(zxHead);\n");
                appendActionJava(sb, "zxPanelTitle", w.action, project);
                for (int mi = 0; mi < mItems.length; mi++) {
                    String item = mItems[mi];
                    String itVar = var + "Item" + mi;
                    sb.append("        TextView ").append(itVar).append(" = new TextView(this);\n");
                    sb.append("        ").append(itVar).append(".setText(\"").append(escapeJava(item)).append("\");\n");
                    sb.append("        ").append(itVar).append(".setTextColor(Color.WHITE);\n");
                    sb.append("        ").append(itVar).append(".setTextSize(15f);\n");
                    sb.append("        ").append(itVar).append(".setPadding((int)(12*d), (int)(14*d), (int)(12*d), (int)(14*d));\n");
                    sb.append("        ").append(itVar).append(".setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {\n");
                    ZxActivitySpec tgt = findActivityForMenuItem(project, item);
                    if (tgt != null && !tgt.id.equals(act.id)) {
                        sb.append("            startActivity(new Intent(v.getContext(), ").append(sanitizeClassName(tgt.name)).append(".class));\n");
                    } else if (tgt != null) {
                        sb.append("            Toast.makeText(v.getContext(), \"You are already on ").append(escapeJava(item)).append("\", Toast.LENGTH_SHORT).show();\n");
                    } else {
                        sb.append("            Toast.makeText(v.getContext(), \"").append(escapeJava(item)).append(" - screen not created yet\", Toast.LENGTH_LONG).show();\n");
                    }
                    sb.append("            if (zxDrawerOpen) zxToggleDrawer();\n");
                    sb.append("        } });\n");
                    sb.append("        zxPanel.addView(").append(itVar).append(");\n");
                    sb.append("        View ").append(itVar).append("Div = new View(this); ").append(itVar).append("Div.setBackgroundColor(Color.parseColor(\"#232B36\"));\n");
                    sb.append("        zxPanel.addView(").append(itVar).append("Div, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)d));\n");
                }
                sb.append("        } }\n\n");
            } else if ("SEARCH_BAR".equals(wtype)) {
                String sHint = escapeJava(w.prop("hint", "Search..."));
                String sTarget = escapeJava(w.prop("targetText", "Type to filter"));
                String sBg = safeHex(w.prop("bgColor", "#12151B"), "#12151B");
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        LinearLayout ").append(var).append("Row = new LinearLayout(this);\n");
                sb.append("        ").append(var).append("Row.setOrientation(LinearLayout.HORIZONTAL);\n");
                sb.append("        ").append(var).append("Row.setGravity(Gravity.CENTER_VERTICAL);\n");
                sb.append("        ").append(var).append("Row.setPadding((int)(12*d), (int)(4*d), (int)(12*d), (int)(4*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(sBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(24 * d);\n");
                sb.append("        ").append(var).append("Bg.setStroke((int)d, Color.parseColor(\"#2B3442\"));\n");
                sb.append("        ").append(var).append("Row.setBackground(").append(var).append("Bg);\n");
                sb.append("        ImageView ").append(var).append("Icon = new ImageView(this);\n");
                sb.append("        ").append(var).append("Icon.setImageResource(R.drawable.zx_icon_search);\n");
                sb.append("        ").append(var).append("Row.addView(").append(var).append("Icon, new LinearLayout.LayoutParams((int)(20*d), (int)(20*d)));\n");
                sb.append("        EditText ").append(var).append("Input = new EditText(this);\n");
                sb.append("        ").append(var).append("Input.setHint(\"").append(sHint).append("\");\n");
                sb.append("        ").append(var).append("Input.setHintTextColor(Color.parseColor(\"#808B9A\"));\n");
                sb.append("        ").append(var).append("Input.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("Input.setBackgroundColor(Color.TRANSPARENT);\n");
                sb.append("        ").append(var).append("Input.setSingleLine(true);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("InputLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);\n");
                sb.append("        ").append(var).append("InputLp.leftMargin = (int)(8*d);\n");
                sb.append("        ").append(var).append("Row.addView(").append(var).append("Input, ").append(var).append("InputLp);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Row);\n");
                sb.append("        TextView ").append(var).append("Status = new TextView(this);\n");
                sb.append("        ").append(var).append("Status.setText(\"").append(sTarget).append("\");\n");
                sb.append("        ").append(var).append("Status.setTextColor(Color.parseColor(\"#9AA4B2\"));\n");
                sb.append("        ").append(var).append("Status.setTextSize(12f);\n");
                sb.append("        ").append(var).append("Status.setPadding((int)(14*d), (int)(6*d), (int)(14*d), 0);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Status);\n");
                sb.append("        ").append(var).append("Input.addTextChangedListener(new TextWatcher() {\n");
                sb.append("            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}\n");
                sb.append("            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}\n");
                sb.append("            @Override public void afterTextChanged(Editable e) { String q = e.toString().trim(); ").append(var).append("Status.setText(q.isEmpty() ? \"").append(sTarget).append("\" : \"Searching for: \" + q); }\n");
                sb.append("        });\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("CAROUSEL".equals(wtype)) {
                String cTitle = escapeJava(w.prop("title", ""));
                String cBg = safeHex(w.prop("bgColor", "#10241A"), "#10241A");
                String[] cItems = splitItems(w.prop("items", "Sale 50% OFF,New Arrivals,Best Sellers"));
                boolean cAuto = "true".equalsIgnoreCase(w.prop("autoSlide", "true"));
                int cInterval = safeInt(w.prop("intervalMs", "3000"), 3000);
                if (cInterval < 800) cInterval = 3000;
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                if (!cTitle.isEmpty()) {
                    sb.append("        TextView ").append(var).append("Title = new TextView(this);\n");
                    sb.append("        ").append(var).append("Title.setText(\"").append(cTitle).append("\");\n");
                    sb.append("        ").append(var).append("Title.setTextColor(Color.WHITE);\n");
                    sb.append("        ").append(var).append("Title.setTextSize(16f);\n");
                    sb.append("        ").append(var).append("Title.setTypeface(Typeface.DEFAULT_BOLD);\n");
                    sb.append("        ").append(var).append(".setPadding(0, 0, 0, (int)(8*d));\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("Title);\n");
                }
                sb.append("        HorizontalScrollView ").append(var).append("Scroll = new HorizontalScrollView(this);\n");
                sb.append("        ").append(var).append("Scroll.setHorizontalScrollBarEnabled(false);\n");
                sb.append("        LinearLayout ").append(var).append("Row = new LinearLayout(this);\n");
                sb.append("        ").append(var).append("Row.setOrientation(LinearLayout.HORIZONTAL);\n");
                for (int ci = 0; ci < cItems.length; ci++) {
                    String itVar = var + "Slide" + ci;
                    sb.append("        TextView ").append(itVar).append(" = new TextView(this);\n");
                    sb.append("        ").append(itVar).append(".setText(\"").append(escapeJava(cItems[ci])).append("\");\n");
                    sb.append("        ").append(itVar).append(".setGravity(Gravity.CENTER);\n");
                    sb.append("        ").append(itVar).append(".setTextColor(Color.WHITE);\n");
                    sb.append("        ").append(itVar).append(".setTextSize(16f);\n");
                    sb.append("        ").append(itVar).append(".setTypeface(Typeface.DEFAULT_BOLD);\n");
                    sb.append("        ").append(itVar).append(".setPadding((int)(16*d), (int)(16*d), (int)(16*d), (int)(16*d));\n");
                    sb.append("        GradientDrawable ").append(itVar).append("Bg = new GradientDrawable();\n");
                    sb.append("        ").append(itVar).append("Bg.setColor(Color.parseColor(\"").append(cBg).append("\"));\n");
                    sb.append("        ").append(itVar).append("Bg.setCornerRadius(16 * d);\n");
                    sb.append("        ").append(itVar).append("Bg.setStroke((int)d, Color.parseColor(\"#00FF87\"));\n");
                    sb.append("        ").append(itVar).append(".setBackground(").append(itVar).append("Bg);\n");
                    sb.append("        ").append(itVar).append(".setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {\n");
                    if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                        appendActionBody(sb, "            ", w.action, project);
                    } else {
                        sb.append("            Toast.makeText(v.getContext(), \"").append(escapeJava(cItems[ci])).append("\", Toast.LENGTH_SHORT).show();\n");
                    }
                    sb.append("        } });\n");
                    sb.append("        LinearLayout.LayoutParams ").append(itVar).append("Lp = new LinearLayout.LayoutParams((int)(250*d), (int)(110*d));\n");
                    sb.append("        ").append(itVar).append("Lp.rightMargin = (int)(10*d);\n");
                    sb.append("        ").append(var).append("Row.addView(").append(itVar).append(", ").append(itVar).append("Lp);\n");
                }
                sb.append("        ").append(var).append("Scroll.addView(").append(var).append("Row);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Scroll);\n");
                if (cAuto && cItems.length > 1) {
                    sb.append("        final Handler ").append(var).append("Handler = new Handler(Looper.getMainLooper());\n");
                    sb.append("        final int[] zxSlideIdx = new int[]{0};\n");
                    sb.append("        ").append(var).append("Handler.postDelayed(new Runnable() { @Override public void run() { zxSlideIdx[0] = (zxSlideIdx[0] + 1) % ").append(Math.max(1, cItems.length)).append("; ").append(var).append("Scroll.smoothScrollTo(zxSlideIdx[0] * (int)(260*d), 0); ").append(var).append("Handler.postDelayed(this, ").append(cInterval).append("); } }, ").append(cInterval).append(");\n");
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("TABS".equals(wtype)) {
                String tContent = escapeJava(w.prop("content", ""));
                String tBg = safeHex(w.prop("bgColor", "#12151B"), "#12151B");
                String tAccent = safeHex(w.prop("accentColor", theme.primaryColor), "#00FF87");
                String[] tItems = splitItems(w.prop("items", "Overview,Details,Reviews"));
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(tBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(14 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        LinearLayout ").append(var).append("TabRow = new LinearLayout(this);\n");
                sb.append("        ").append(var).append("TabRow.setOrientation(LinearLayout.HORIZONTAL);\n");
                sb.append("        TextView ").append(var).append("Content = new TextView(this);\n");
                sb.append("        ").append(var).append("Content.setText(\"").append(tContent).append("\");\n");
                sb.append("        ").append(var).append("Content.setTextColor(Color.parseColor(\"#C2CAD6\"));\n");
                sb.append("        ").append(var).append("Content.setTextSize(13f);\n");
                sb.append("        ").append(var).append("Content.setPadding((int)(14*d), (int)(12*d), (int)(14*d), (int)(14*d));\n");
                sb.append("        TextView[] ").append(var).append("Tabs = new TextView[").append(Math.max(1, tItems.length)).append("];\n");
                for (int ti = 0; ti < tItems.length; ti++) {
                    String tabVar = var + "Tab" + ti;
                    sb.append("        TextView ").append(tabVar).append(" = new TextView(this);\n");
                    sb.append("        ").append(tabVar).append(".setText(\"").append(escapeJava(tItems[ti])).append("\");\n");
                    sb.append("        ").append(tabVar).append(".setGravity(Gravity.CENTER);\n");
                    sb.append("        ").append(tabVar).append(".setTextSize(13f);\n");
                    sb.append("        ").append(tabVar).append(".setTypeface(").append(ti == 0 ? "Typeface.DEFAULT_BOLD" : "Typeface.DEFAULT").append(");\n");
                    sb.append("        ").append(tabVar).append(".setTextColor(Color.parseColor(\"").append(ti == 0 ? tAccent : "#8A94A6").append("\"));\n");
                    sb.append("        ").append(tabVar).append(".setPadding((int)(10*d), (int)(12*d), (int)(10*d), (int)(12*d));\n");
                    sb.append("        ").append(var).append("Tabs[").append(ti).append("] = ").append(tabVar).append(";\n");
                    sb.append("        ").append(tabVar).append(".setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { for (int k = 0; k < ").append(var).append("Tabs.length; k++) { ").append(var).append("Tabs[k].setTextColor(Color.parseColor(\"#8A94A6\")); ").append(var).append("Tabs[k].setTypeface(Typeface.DEFAULT); } ").append(tabVar).append(".setTextColor(Color.parseColor(\"").append(tAccent).append("\")); ").append(tabVar).append(".setTypeface(Typeface.DEFAULT_BOLD); ").append(var).append("Content.setText(\"").append(escapeJava(tItems[ti])).append("\\n").append(tContent).append("\"); } });\n");
                    sb.append("        ").append(var).append("TabRow.addView(").append(tabVar).append(", new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));\n");
                }
                sb.append("        ").append(var).append(".addView(").append(var).append("TabRow);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Content);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("LIST_VIEW".equals(wtype)) {
                String lTitle = escapeJava(w.prop("title", ""));
                String lBg = safeHex(w.prop("bgColor", "#11161F"), "#11161F");
                String[] lItems = splitItems(w.prop("items", "Item One,Item Two,Item Three"));
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(14*d), (int)(12*d), (int)(14*d), (int)(12*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(lBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(14 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                if (!lTitle.isEmpty()) {
                    sb.append("        TextView ").append(var).append("Title = new TextView(this);\n");
                    sb.append("        ").append(var).append("Title.setText(\"").append(lTitle).append("\");\n");
                    sb.append("        ").append(var).append("Title.setTextColor(Color.WHITE);\n");
                    sb.append("        ").append(var).append("Title.setTextSize(16f);\n");
                    sb.append("        ").append(var).append("Title.setTypeface(Typeface.DEFAULT_BOLD);\n");
                    sb.append("        ").append(var).append("Title.setPadding(0, 0, 0, (int)(8*d));\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("Title);\n");
                }
                for (int li = 0; li < lItems.length; li++) {
                    String rowVar = var + "Row" + li;
                    sb.append("        TextView ").append(rowVar).append(" = new TextView(this);\n");
                    sb.append("        ").append(rowVar).append(".setText(\"").append(escapeJava(lItems[li])).append("\");\n");
                    sb.append("        ").append(rowVar).append(".setTextColor(Color.WHITE);\n");
                    sb.append("        ").append(rowVar).append(".setTextSize(14f);\n");
                    sb.append("        ").append(rowVar).append(".setPadding((int)(6*d), (int)(12*d), (int)(6*d), (int)(12*d));\n");
                    sb.append("        ").append(rowVar).append(".setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {\n");
                    if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                        appendActionBody(sb, "            ", w.action, project);
                    } else {
                        ZxActivitySpec tgt = findActivityForMenuItem(project, lItems[li]);
                        if (tgt != null && !tgt.id.equals(act.id)) {
                            sb.append("            startActivity(new Intent(v.getContext(), ").append(sanitizeClassName(tgt.name)).append(".class));\n");
                        } else {
                            sb.append("            Toast.makeText(v.getContext(), \"").append(escapeJava(lItems[li])).append("\", Toast.LENGTH_SHORT).show();\n");
                        }
                    }
                    sb.append("        } });\n");
                    sb.append("        ").append(var).append(".addView(").append(rowVar).append(");\n");
                    if (li < lItems.length - 1) {
                        sb.append("        View ").append(rowVar).append("Div = new View(this); ").append(rowVar).append("Div.setBackgroundColor(Color.parseColor(\"#232B36\"));\n");
                        sb.append("        ").append(var).append(".addView(").append(rowVar).append("Div, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)d));\n");
                    }
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("GRID_VIEW".equals(wtype)) {
                String gTitle = escapeJava(w.prop("title", ""));
                String gBg = safeHex(w.prop("bgColor", "#11161F"), "#11161F");
                String[] gItems = splitItems(w.prop("items", "Food,Travel,Music,Sports,Tech,Health"));
                int gCols = safeInt(w.prop("columns", "3"), 3);
                if (gCols < 1) gCols = 3;
                if (gCols > 4) gCols = 4;
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(14*d), (int)(12*d), (int)(14*d), (int)(12*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(gBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(14 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                if (!gTitle.isEmpty()) {
                    sb.append("        TextView ").append(var).append("Title = new TextView(this);\n");
                    sb.append("        ").append(var).append("Title.setText(\"").append(gTitle).append("\");\n");
                    sb.append("        ").append(var).append("Title.setTextColor(Color.WHITE);\n");
                    sb.append("        ").append(var).append("Title.setTextSize(16f);\n");
                    sb.append("        ").append(var).append("Title.setTypeface(Typeface.DEFAULT_BOLD);\n");
                    sb.append("        ").append(var).append("Title.setPadding(0, 0, 0, (int)(8*d));\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("Title);\n");
                }
                int gRows = (int) Math.ceil(gItems.length / (double) gCols);
                for (int gr = 0; gr < gRows; gr++) {
                    String rowVar = var + "GridRow" + gr;
                    sb.append("        LinearLayout ").append(rowVar).append(" = new LinearLayout(this);\n");
                    sb.append("        ").append(rowVar).append(".setOrientation(LinearLayout.HORIZONTAL);\n");
                    for (int gc = 0; gc < gCols; gc++) {
                        int gi = gr * gCols + gc;
                        if (gi >= gItems.length) break;
                        String cellVar = var + "Cell" + gi;
                        sb.append("        TextView ").append(cellVar).append(" = new TextView(this);\n");
                        sb.append("        ").append(cellVar).append(".setText(\"").append(escapeJava(gItems[gi])).append("\");\n");
                        sb.append("        ").append(cellVar).append(".setGravity(Gravity.CENTER);\n");
                        sb.append("        ").append(cellVar).append(".setTextColor(Color.WHITE);\n");
                        sb.append("        ").append(cellVar).append(".setTextSize(13f);\n");
                        sb.append("        ").append(cellVar).append(".setPadding((int)(8*d), (int)(16*d), (int)(8*d), (int)(16*d));\n");
                        sb.append("        GradientDrawable ").append(cellVar).append("Bg = new GradientDrawable();\n");
                        sb.append("        ").append(cellVar).append("Bg.setColor(Color.parseColor(\"#1A2230\"));\n");
                        sb.append("        ").append(cellVar).append("Bg.setCornerRadius(12 * d);\n");
                        sb.append("        ").append(cellVar).append(".setBackground(").append(cellVar).append("Bg);\n");
                        sb.append("        ").append(cellVar).append(".setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {\n");
                        if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                            appendActionBody(sb, "            ", w.action, project);
                        } else {
                            ZxActivitySpec tgt = findActivityForMenuItem(project, gItems[gi]);
                            if (tgt != null && !tgt.id.equals(act.id)) {
                                sb.append("            startActivity(new Intent(v.getContext(), ").append(sanitizeClassName(tgt.name)).append(".class));\n");
                            } else {
                                sb.append("            Toast.makeText(v.getContext(), \"").append(escapeJava(gItems[gi])).append("\", Toast.LENGTH_SHORT).show();\n");
                            }
                        }
                        sb.append("        } });\n");
                        sb.append("        LinearLayout.LayoutParams ").append(cellVar).append("Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);\n");
                        sb.append("        ").append(cellVar).append("Lp.setMargins((int)(4*d), (int)(4*d), (int)(4*d), (int)(4*d));\n");
                        sb.append("        ").append(rowVar).append(".addView(").append(cellVar).append(", ").append(cellVar).append("Lp);\n");
                    }
                    sb.append("        ").append(var).append(".addView(").append(rowVar).append(");\n");
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("BOTTOM_NAV".equals(wtype) || "CUSTOM_NAV".equals(wtype)) {
                String nBg = safeHex(w.prop("bgColor", "#12151B"), "#12151B");
                String nAccent = safeHex(w.prop("accentColor", theme.primaryColor), "#00FF87");
                String[] nItems = splitItems(w.prop("items", "Home,Search,Saved,Profile"));
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.HORIZONTAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(6*d), (int)(8*d), (int)(6*d), (int)(8*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(nBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(16 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        TextView[] ").append(var).append("NavTabs = new TextView[").append(Math.max(1, nItems.length)).append("];\n");
                for (int ni = 0; ni < nItems.length; ni++) {
                    String tabVar = var + "Nav" + ni;
                    sb.append("        TextView ").append(tabVar).append(" = new TextView(this);\n");
                    sb.append("        ").append(tabVar).append(".setText(\"").append(escapeJava(nItems[ni])).append("\");\n");
                    sb.append("        ").append(tabVar).append(".setGravity(Gravity.CENTER);\n");
                    sb.append("        ").append(tabVar).append(".setTextSize(12f);\n");
                    sb.append("        ").append(tabVar).append(".setTypeface(").append(ni == 0 ? "Typeface.DEFAULT_BOLD" : "Typeface.DEFAULT").append(");\n");
                    sb.append("        ").append(tabVar).append(".setTextColor(Color.parseColor(\"").append(ni == 0 ? nAccent : "#8A94A6").append("\"));\n");
                    sb.append("        ").append(tabVar).append(".setPadding((int)(8*d), (int)(10*d), (int)(8*d), (int)(10*d));\n");
                    sb.append("        ").append(var).append("NavTabs[").append(ni).append("] = ").append(tabVar).append(";\n");
                    sb.append("        ").append(tabVar).append(".setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { for (int k = 0; k < ").append(var).append("NavTabs.length; k++) { ").append(var).append("NavTabs[k].setTextColor(Color.parseColor(\"#8A94A6\")); ").append(var).append("NavTabs[k].setTypeface(Typeface.DEFAULT); } ").append(tabVar).append(".setTextColor(Color.parseColor(\"").append(nAccent).append("\")); ").append(tabVar).append(".setTypeface(Typeface.DEFAULT_BOLD);\n");
                    if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type) && ZxActionSpec.OPEN_ACTIVITY.equals(w.action.type)) {
                        appendActionBody(sb, "            ", w.action, project);
                    } else {
                        ZxActivitySpec tgt = findActivityForMenuItem(project, nItems[ni]);
                        if (tgt != null && !tgt.id.equals(act.id)) {
                            sb.append("            startActivity(new Intent(v.getContext(), ").append(sanitizeClassName(tgt.name)).append(".class));\n");
                        } else if (tgt != null) {
                            sb.append("            Toast.makeText(v.getContext(), \"").append(escapeJava(nItems[ni])).append(" - current screen\", Toast.LENGTH_SHORT).show();\n");
                        } else {
                            sb.append("            Toast.makeText(v.getContext(), \"").append(escapeJava(nItems[ni])).append("\", Toast.LENGTH_SHORT).show();\n");
                        }
                    }
                    sb.append("        } });\n");
                    sb.append("        ").append(var).append(".addView(").append(tabVar).append(", new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));\n");
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(58*d));\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("FORM".equals(wtype)) {
                String fTitle = escapeJava(w.prop("title", "Form"));
                String fBtn = escapeJava(w.prop("buttonText", "Submit"));
                String fBg = safeHex(w.prop("bgColor", "#11161F"), "#11161F");
                String[] fFieldsRaw = splitItems(w.prop("fields", "Name|TEXT,Email|EMAIL,Message|TEXT"));
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(16*d), (int)(14*d), (int)(16*d), (int)(14*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(fBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(16 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        TextView ").append(var).append("Title = new TextView(this);\n");
                sb.append("        ").append(var).append("Title.setText(\"").append(fTitle).append("\");\n");
                sb.append("        ").append(var).append("Title.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("Title.setTextSize(17f);\n");
                sb.append("        ").append(var).append("Title.setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append("Title.setPadding(0, 0, 0, (int)(10*d));\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Title);\n");
                sb.append("        EditText[] ").append(var).append("Fields = new EditText[").append(Math.max(1, fFieldsRaw.length)).append("];\n");
                sb.append("        String[] zxLabels").append(var).append(" = new String[]{");
                for (int fi = 0; fi < fFieldsRaw.length; fi++) {
                    String[] parts = fFieldsRaw[fi].split("\\|");
                    if (fi > 0) sb.append(", ");
                    sb.append("\"").append(escapeJava(parts[0].trim())).append("\"");
                }
                sb.append("};\n");
                sb.append("        String[] zxTypes").append(var).append(" = new String[]{");
                for (int fi = 0; fi < fFieldsRaw.length; fi++) {
                    String[] parts = fFieldsRaw[fi].split("\\|");
                    String ft = parts.length > 1 ? parts[1].trim().toUpperCase() : "TEXT";
                    if (fi > 0) sb.append(", ");
                    sb.append("\"").append(escapeJava(ft)).append("\"");
                }
                sb.append("};\n");
                for (int fi = 0; fi < fFieldsRaw.length; fi++) {
                    String[] parts = fFieldsRaw[fi].split("\\|");
                    String flabel = parts[0].trim();
                    String ftype = parts.length > 1 ? parts[1].trim().toUpperCase() : "TEXT";
                    String fv = var + "Field" + fi;
                    sb.append("        TextView ").append(fv).append("Label = new TextView(this);\n");
                    sb.append("        ").append(fv).append("Label.setText(\"").append(escapeJava(flabel)).append("\");\n");
                    sb.append("        ").append(fv).append("Label.setTextColor(Color.parseColor(\"#9AA4B2\"));\n");
                    sb.append("        ").append(fv).append("Label.setTextSize(12f);\n");
                    sb.append("        ").append(var).append(".addView(").append(fv).append("Label);\n");
                    sb.append("        EditText ").append(fv).append(" = new EditText(this);\n");
                    sb.append("        ").append(fv).append(".setHint(\"").append(escapeJava(flabel)).append("\");\n");
                    sb.append("        ").append(fv).append(".setHintTextColor(Color.parseColor(\"#808B9A\"));\n");
                    sb.append("        ").append(fv).append(".setTextColor(Color.WHITE);\n");
                    if ("EMAIL".equals(ftype)) sb.append("        ").append(fv).append(".setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);\n");
                    else if ("PASSWORD".equals(ftype)) sb.append("        ").append(fv).append(".setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);\n");
                    else if ("NUMBER".equals(ftype)) sb.append("        ").append(fv).append(".setInputType(InputType.TYPE_CLASS_NUMBER);\n");
                    sb.append("        ").append(fv).append(".setPadding((int)(12*d), (int)(10*d), (int)(12*d), (int)(10*d));\n");
                    sb.append("        GradientDrawable ").append(fv).append("Bg = new GradientDrawable();\n");
                    sb.append("        ").append(fv).append("Bg.setColor(Color.parseColor(\"#13171E\"));\n");
                    sb.append("        ").append(fv).append("Bg.setCornerRadius(12 * d);\n");
                    sb.append("        ").append(fv).append("Bg.setStroke((int)d, Color.parseColor(\"#2B3442\"));\n");
                    sb.append("        ").append(fv).append(".setBackground(").append(fv).append("Bg);\n");
                    sb.append("        ").append(var).append("Fields[").append(fi).append("] = ").append(fv).append(";\n");
                    sb.append("        LinearLayout.LayoutParams ").append(fv).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                    sb.append("        ").append(fv).append("Lp.setMargins(0, (int)(4*d), 0, (int)(10*d));\n");
                    sb.append("        ").append(var).append(".addView(").append(fv).append(", ").append(fv).append("Lp);\n");
                }
                sb.append("        Button ").append(var).append("Submit = new Button(this);\n");
                sb.append("        ").append(var).append("Submit.setText(\"").append(fBtn).append("\");\n");
                sb.append("        ").append(var).append("Submit.setAllCaps(false);\n");
                sb.append("        ").append(var).append("Submit.setTextColor(Color.parseColor(\"#04120A\"));\n");
                sb.append("        GradientDrawable ").append(var).append("SubmitBg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("SubmitBg.setColor(Color.parseColor(\"").append(safeHex(theme.primaryColor, "#00FF87")).append("\"));\n");
                sb.append("        ").append(var).append("SubmitBg.setCornerRadius(12 * d);\n");
                sb.append("        ").append(var).append("Submit.setBackground(").append(var).append("SubmitBg);\n");
                sb.append("        ").append(var).append("Submit.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { boolean ok = true; StringBuilder summary = new StringBuilder(); for (int fi = 0; fi < ").append(var).append("Fields.length; fi++) { String val = ").append(var).append("Fields[fi].getText().toString().trim(); if (val.isEmpty()) { ").append(var).append("Fields[fi].setError(zxLabels").append(var).append("[fi] + \" is required\"); ok = false; } else if (\"EMAIL\".equals(zxTypes").append(var).append("[fi]) && !val.contains(\"@\")) { ").append(var).append("Fields[fi].setError(\"Enter a valid email\"); ok = false; } else { ").append(var).append("Fields[fi].setError(null); if (summary.length() > 0) summary.append(\", \"); summary.append(zxLabels").append(var).append("[fi]).append(\": \").append(val); } } if (ok) {\n");
                if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                    appendActionBody(sb, "            ", w.action, project);
                }
                sb.append("            Toast.makeText(v.getContext(), \"✓ \" + summary.toString(), Toast.LENGTH_LONG).show(); } } });\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("SubmitLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(50*d));\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Submit, ").append(var).append("SubmitLp);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("LOGIN_FORM".equals(wtype)) {
                String lfTitle = escapeJava(w.prop("title", "Welcome Back"));
                String lfBtn = escapeJava(w.prop("buttonText", "Login"));
                String lfBg = safeHex(w.prop("bgColor", "#11161F"), "#11161F");
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(16*d), (int)(14*d), (int)(16*d), (int)(14*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(lfBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(16 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        TextView ").append(var).append("Title = new TextView(this);\n");
                sb.append("        ").append(var).append("Title.setText(\"").append(lfTitle).append("\");\n");
                sb.append("        ").append(var).append("Title.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("Title.setTextSize(19f);\n");
                sb.append("        ").append(var).append("Title.setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append("Title.setPadding(0, 0, 0, (int)(12*d));\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Title);\n");
                sb.append("        EditText ").append(var).append("Email = new EditText(this);\n");
                sb.append("        ").append(var).append("Email.setHint(\"Email address\");\n");
                sb.append("        ").append(var).append("Email.setHintTextColor(Color.parseColor(\"#808B9A\"));\n");
                sb.append("        ").append(var).append("Email.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("Email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);\n");
                sb.append("        ").append(var).append("Email.setPadding((int)(12*d), (int)(10*d), (int)(12*d), (int)(10*d));\n");
                sb.append("        GradientDrawable ").append(var).append("EmailBg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("EmailBg.setColor(Color.parseColor(\"#13171E\"));\n");
                sb.append("        ").append(var).append("EmailBg.setCornerRadius(12 * d);\n");
                sb.append("        ").append(var).append("EmailBg.setStroke((int)d, Color.parseColor(\"#2B3442\"));\n");
                sb.append("        ").append(var).append("Email.setBackground(").append(var).append("EmailBg);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Email, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));\n");
                sb.append("        EditText ").append(var).append("Pass = new EditText(this);\n");
                sb.append("        ").append(var).append("Pass.setHint(\"Password (min 6 characters)\");\n");
                sb.append("        ").append(var).append("Pass.setHintTextColor(Color.parseColor(\"#808B9A\"));\n");
                sb.append("        ").append(var).append("Pass.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("Pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);\n");
                sb.append("        ").append(var).append("Pass.setPadding((int)(12*d), (int)(10*d), (int)(12*d), (int)(10*d));\n");
                sb.append("        GradientDrawable ").append(var).append("PassBg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("PassBg.setColor(Color.parseColor(\"#13171E\"));\n");
                sb.append("        ").append(var).append("PassBg.setCornerRadius(12 * d);\n");
                sb.append("        ").append(var).append("PassBg.setStroke((int)d, Color.parseColor(\"#2B3442\"));\n");
                sb.append("        ").append(var).append("Pass.setBackground(").append(var).append("PassBg);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("PassLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("PassLp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Pass, ").append(var).append("PassLp);\n");
                sb.append("        Button ").append(var).append("Btn = new Button(this);\n");
                sb.append("        ").append(var).append("Btn.setText(\"").append(lfBtn).append("\");\n");
                sb.append("        ").append(var).append("Btn.setAllCaps(false);\n");
                sb.append("        ").append(var).append("Btn.setTextColor(Color.parseColor(\"#04120A\"));\n");
                sb.append("        GradientDrawable ").append(var).append("BtnBg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("BtnBg.setColor(Color.parseColor(\"").append(safeHex(theme.primaryColor, "#00FF87")).append("\"));\n");
                sb.append("        ").append(var).append("BtnBg.setCornerRadius(12 * d);\n");
                sb.append("        ").append(var).append("Btn.setBackground(").append(var).append("BtnBg);\n");
                sb.append("        ").append(var).append("Btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { String em = ").append(var).append("Email.getText().toString().trim(); String pw = ").append(var).append("Pass.getText().toString(); boolean ok = true; if (em.isEmpty() || !em.contains(\"@\")) { ").append(var).append("Email.setError(\"Enter a valid email\"); ok = false; } else ").append(var).append("Email.setError(null); if (pw.length() < 6) { ").append(var).append("Pass.setError(\"Password must be at least 6 characters\"); ok = false; } else ").append(var).append("Pass.setError(null); if (ok) {\n");
                if (w.action != null && !ZxActionSpec.NONE.equals(w.action.type)) {
                    appendActionBody(sb, "            ", w.action, project);
                } else {
                    ZxActivitySpec home = findActivityByNameFragment(project, "home");
                    if (home == null) home = findActivityByNameFragment(project, "dashboard");
                    if (home != null && !home.id.equals(act.id)) {
                        sb.append("            startActivity(new Intent(v.getContext(), ").append(sanitizeClassName(home.name)).append(".class));\n");
                    }
                }
                sb.append("            Toast.makeText(v.getContext(), \"✓ Welcome! Logged in as \" + em, Toast.LENGTH_LONG).show(); } } });\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("BtnLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(50*d));\n");
                sb.append("        ").append(var).append("BtnLp.setMargins(0, (int)(14*d), 0, 0);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Btn, ").append(var).append("BtnLp);\n");
                sb.append("        TextView ").append(var).append("Forgot = new TextView(this);\n");
                sb.append("        ").append(var).append("Forgot.setText(\"Forgot password?\");\n");
                sb.append("        ").append(var).append("Forgot.setTextColor(Color.parseColor(\"#00E5FF\"));\n");
                sb.append("        ").append(var).append("Forgot.setTextSize(13f);\n");
                sb.append("        ").append(var).append("Forgot.setGravity(Gravity.CENTER);\n");
                sb.append("        ").append(var).append("Forgot.setPadding(0, (int)(10*d), 0, 0);\n");
                sb.append("        ").append(var).append("Forgot.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Toast.makeText(v.getContext(), \"Password reset link sent to your email\", Toast.LENGTH_SHORT).show(); } });\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Forgot);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("FLOATING_BUTTON".equals(wtype)) {
                String fabTxt = escapeJava(w.prop("iconName", "+"));
                if (fabTxt.isEmpty()) fabTxt = "+";
                String fabBg = safeHex(w.prop("bgColor", theme.primaryColor), "#00FF87");
                String fabTc = safeHex(w.prop("textColor", "#04120A"), "#04120A");
                sb.append("        { Button ").append(var).append(" = new Button(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(fabTxt).append("\");\n");
                sb.append("        ").append(var).append(".setTextSize(22f);\n");
                sb.append("        ").append(var).append(".setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append(".setTextColor(Color.parseColor(\"").append(fabTc).append("\"));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(fabBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(29 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        ").append(var).append(".setElevation(6 * d);\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams((int)(58*d), (int)(58*d));\n");
                sb.append("        ").append(var).append("Lp.gravity = Gravity.END;\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("API_DATA".equals(wtype)) {
                String aTitle = escapeJava(w.prop("title", w.label));
                String aSub = escapeJava(w.prop("subtitle", ""));
                String aBg = safeHex(w.prop("bgColor", "#101A24"), "#101A24");
                String aUrl = escapeJava(w.prop("url", "https://jsonplaceholder.typicode.com/posts/1"));
                sb.append("        { LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(16*d), (int)(14*d), (int)(16*d), (int)(14*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(aBg).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(14 * d);\n");
                sb.append("        ").append(var).append("Bg.setStroke((int)d, Color.parseColor(\"#40C4FF\"));\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        TextView ").append(var).append("T = new TextView(this);\n");
                sb.append("        ").append(var).append("T.setText(\"").append(aTitle).append("\");\n");
                sb.append("        ").append(var).append("T.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("T.setTextSize(16f);\n");
                sb.append("        ").append(var).append("T.setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("T);\n");
                if (!aSub.isEmpty()) {
                    sb.append("        TextView ").append(var).append("S = new TextView(this);\n");
                    sb.append("        ").append(var).append("S.setText(\"").append(aSub).append("\");\n");
                    sb.append("        ").append(var).append("S.setTextColor(Color.parseColor(\"#9AA4B2\"));\n");
                    sb.append("        ").append(var).append("S.setTextSize(12f);\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("S);\n");
                }
                sb.append("        TextView ").append(var).append("Out = new TextView(this);\n");
                sb.append("        ").append(var).append("Out.setText(\"Loading...\");\n");
                sb.append("        ").append(var).append("Out.setTextColor(Color.parseColor(\"#40C4FF\"));\n");
                sb.append("        ").append(var).append("Out.setTextSize(12f);\n");
                sb.append("        ").append(var).append("Out.setPadding(0, (int)(8*d), 0, 0);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("Out);\n");
                sb.append("        final String zxApiUrl = \"").append(aUrl).append("\";\n");
                sb.append("        final TextView zxOutView = ").append(var).append("Out;\n");
                sb.append("        new Thread(new Runnable() { @Override public void run() { String result; try { HttpURLConnection conn = (HttpURLConnection) new URL(zxApiUrl).openConnection(); conn.setConnectTimeout(8000); conn.setReadTimeout(8000); conn.setRequestProperty(\"Accept\", \"application/json\"); BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream())); StringBuilder b = new StringBuilder(); String line; while ((line = br.readLine()) != null && b.length() < 600) b.append(line); br.close(); result = b.toString(); } catch (Exception e) { result = \"API error: \" + e.getMessage(); } final String fr = result; runOnUiThread(new Runnable() { @Override public void run() { zxOutView.setText(fr); } }); } }).start();\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp); }\n\n");
            } else if ("BUTTON".equals(wtype) || "GRADIENT_BUTTON".equals(wtype) || "ANIMATED_BUTTON".equals(wtype)) {
                String txt = escapeJava(w.prop("text", w.label));
                String bgCol = safeHex(w.prop("bgColor", w.prop("gradientStart", theme.primaryColor)), "#00FF87");
                String tc = safeHex(w.prop("textColor", "#04120A"), "#04120A");
                sb.append("        Button ").append(var).append(" = new Button(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(txt).append("\");\n");
                sb.append("        ").append(var).append(".setAllCaps(false);\n");
                sb.append("        ").append(var).append(".setTextColor(Color.parseColor(\"").append(tc).append("\"));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(bgCol).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(14 * d);\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(50 * d));\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10 * d), 0, 0);\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else if ("INPUT".equals(wtype)) {
                String hint = escapeJava(w.prop("hint", "Enter text"));
                sb.append("        EditText ").append(var).append(" = new EditText(this);\n");
                sb.append("        ").append(var).append(".setHint(\"").append(hint).append("\");\n");
                sb.append("        ").append(var).append(".setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append(".setHintTextColor(Color.parseColor(\"#808B9A\"));\n");
                String it = w.prop("inputType", "TEXT");
                if ("PASSWORD".equalsIgnoreCase(it)) sb.append("        ").append(var).append(".setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);\n");
                else if ("EMAIL".equalsIgnoreCase(it)) sb.append("        ").append(var).append(".setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);\n");
                else if ("NUMBER".equalsIgnoreCase(it)) sb.append("        ").append(var).append(".setInputType(InputType.TYPE_CLASS_NUMBER);\n");
                sb.append("        ").append(var).append(".setPadding((int)(14*d), (int)(12*d), (int)(14*d), (int)(12*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"#13171E\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(12 * d);\n");
                sb.append("        ").append(var).append("Bg.setStroke((int)d, Color.parseColor(\"#2B3442\"));\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10 * d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else if ("SWITCH".equals(wtype)) {
                sb.append("        Switch ").append(var).append(" = new Switch(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(escapeJava(w.prop("text", w.label))).append("\");\n");
                sb.append("        ").append(var).append(".setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append(".setChecked(").append("true".equalsIgnoreCase(w.prop("checked", "true"))).append(");\n");
                sb.append("        ").append(var).append(".setPadding(0, (int)(10*d), 0, (int)(10*d));\n");
                sb.append("        root.addView(").append(var).append(");\n\n");
            } else if ("CHECKBOX".equals(wtype)) {
                sb.append("        CheckBox ").append(var).append(" = new CheckBox(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(escapeJava(w.prop("text", w.label))).append("\");\n");
                sb.append("        ").append(var).append(".setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append(".setChecked(").append("true".equalsIgnoreCase(w.prop("checked", "false"))).append(");\n");
                sb.append("        ").append(var).append(".setPadding(0, (int)(10*d), 0, (int)(10*d));\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(");\n\n");
            } else if ("RADIO".equals(wtype)) {
                sb.append("        RadioButton ").append(var).append(" = new RadioButton(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(escapeJava(w.prop("text", w.label))).append("\");\n");
                sb.append("        ").append(var).append(".setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append(".setChecked(").append("true".equalsIgnoreCase(w.prop("checked", "false"))).append(");\n");
                sb.append("        ").append(var).append(".setPadding(0, (int)(10*d), 0, (int)(10*d));\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(");\n\n");
            } else if ("PROGRESS".equals(wtype)) {
                sb.append("        ProgressBar ").append(var).append(" = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);\n");
                sb.append("        ").append(var).append(".setMax(100);\n");
                sb.append("        ").append(var).append(".setProgress(").append(safeInt(w.prop("progress", "65"), 65)).append(");\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(8 * d));\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10 * d), 0, (int)(10 * d));\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else if ("SEEKBAR".equals(wtype)) {
                sb.append("        SeekBar ").append(var).append(" = new SeekBar(this);\n");
                sb.append("        ").append(var).append(".setMax(100);\n");
                sb.append("        ").append(var).append(".setProgress(").append(safeInt(w.prop("progress", "50"), 50)).append(");\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10 * d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else if ("RATING".equals(wtype)) {
                sb.append("        RatingBar ").append(var).append(" = new RatingBar(this);\n");
                sb.append("        ").append(var).append(".setNumStars(5);\n");
                sb.append("        ").append(var).append(".setRating(").append(safeFloat(w.prop("rating", "4"), 4)).append("f);\n");
                sb.append("        root.addView(").append(var).append(");\n\n");
            } else if ("IMAGE".equals(wtype) || "IMAGE_CARD".equals(wtype)) {
                sb.append("        ImageView ").append(var).append(" = new ImageView(this);\n");
                String imgPath = escapeJava(w.prop("imagePath", ""));
                if (!imgPath.isEmpty()) {
                    sb.append("        { java.io.File f = new java.io.File(\"").append(imgPath).append("\"); if (f.exists()) ").append(var).append(".setImageBitmap(android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath())); }\n");
                } else {
                    sb.append("        ").append(var).append(".setImageBitmap(android.graphics.BitmapFactory.decodeResource(getResources(), android.R.drawable.ic_menu_gallery));\n");
                }
                sb.append("        ").append(var).append(".setScaleType(ImageView.ScaleType.CENTER_CROP);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(160 * d));\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10 * d), 0, 0);\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else if ("ICON".equals(wtype)) {
                sb.append("        TextView ").append(var).append(" = new TextView(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(escapeJava(w.prop("iconName", "★"))).append("\");\n");
                sb.append("        ").append(var).append(".setTextSize(28f);\n");
                sb.append("        ").append(var).append(".setTextColor(Color.parseColor(\"").append(safeHex(w.prop("color", theme.primaryColor), "#00FF87")).append("\"));\n");
                sb.append("        ").append(var).append(".setGravity(Gravity.CENTER);\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams((int)(56 * d), (int)(56 * d));\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10 * d), 0, 0);\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else if ("TEXT".equals(wtype)) {
                String txt = escapeJava(w.prop("text", w.label));
                String tc = safeHex(w.prop("color", theme.textColor), "#FFFFFF");
                sb.append("        TextView ").append(var).append(" = new TextView(this);\n");
                sb.append("        ").append(var).append(".setText(\"").append(txt).append("\");\n");
                sb.append("        ").append(var).append(".setTextColor(Color.parseColor(\"").append(tc).append("\"));\n");
                sb.append("        ").append(var).append(".setTextSize(").append(safeFloat(w.prop("fontSize", "16"), 16)).append("f);\n");
                if ("BOLD".equalsIgnoreCase(w.prop("fontWeight", ""))) {
                    sb.append("        ").append(var).append(".setTypeface(Typeface.DEFAULT_BOLD);\n");
                }
                sb.append("        ").append(var).append(".setPadding(0, (int)(8*d), 0, (int)(4*d));\n");
                sb.append("        root.addView(").append(var).append(");\n\n");
            } else if ("DIVIDER".equals(wtype)) {
                sb.append("        View ").append(var).append(" = new View(this);\n");
                sb.append("        ").append(var).append(".setBackgroundColor(Color.parseColor(\"").append(safeHex(w.prop("color", "#262B35"), "#262B35")).append("\"));\n");
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)d);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, (int)(10*d));\n");
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            } else {
                // All card/container/backend/layout widget types render as a styled card.
                String title = escapeJava(w.prop("title", w.label));
                String sub = escapeJava(w.prop("subtitle", ""));
                String bgCol = safeHex(w.prop("bgColor", theme.cardColor), "#14181F");
                sb.append("        LinearLayout ").append(var).append(" = new LinearLayout(this);\n");
                sb.append("        ").append(var).append(".setOrientation(LinearLayout.VERTICAL);\n");
                sb.append("        ").append(var).append(".setPadding((int)(16*d), (int)(16*d), (int)(16*d), (int)(16*d));\n");
                sb.append("        GradientDrawable ").append(var).append("Bg = new GradientDrawable();\n");
                sb.append("        ").append(var).append("Bg.setColor(Color.parseColor(\"").append(bgCol).append("\"));\n");
                sb.append("        ").append(var).append("Bg.setCornerRadius(16 * d);\n");
                sb.append("        ").append(var).append("Bg.setStroke((int)d, Color.parseColor(\"#28313E\"));\n");
                sb.append("        ").append(var).append(".setBackground(").append(var).append("Bg);\n");
                sb.append("        TextView ").append(var).append("T = new TextView(this);\n");
                sb.append("        ").append(var).append("T.setText(\"").append(title).append("\");\n");
                sb.append("        ").append(var).append("T.setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append("T.setTextSize(16f);\n");
                sb.append("        ").append(var).append("T.setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("T);\n");
                if (!sub.isEmpty()) {
                    sb.append("        TextView ").append(var).append("S = new TextView(this);\n");
                    sb.append("        ").append(var).append("S.setText(\"").append(sub).append("\");\n");
                    sb.append("        ").append(var).append("S.setTextColor(Color.parseColor(\"#9AA4B2\"));\n");
                    sb.append("        ").append(var).append("S.setTextSize(13f);\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("S);\n");
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            }
            if (!"MENU_DRAWER".equals(wtype)) {
                sb.append("        if (root.getChildCount() > 0) { View _zxv = root.getChildAt(root.getChildCount() - 1); ");
                sb.append("zxViews.put(\"").append(var).append("\", _zxv); ");
                if (w.id != null && !w.id.isEmpty()) {
                    sb.append("zxViews.put(\"").append(escapeJava(w.id)).append("\", _zxv); ");
                }
                if (w.label != null && !w.label.trim().isEmpty()) {
                    sb.append("zxViews.put(\"").append(escapeJava(w.label.trim().toLowerCase())).append("\", _zxv); ");
                }
                sb.append("}\n");
            }
        }
        // Auto-init & banner for Ads SDK when enabled in Backend Manager
        if (project.backend != null && project.backend.adsEnabled
                && com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB.equals(project.backend.adsProvider)) {
            sb.append("        // Auto-wired Ads SDK (" + escapeJava(project.backend.adsProvider) + ")\n");
            sb.append("        ZxAdsHelper.init(this);\n");
            if (!"SPLASH".equalsIgnoreCase(act.type) && !act.name.toLowerCase().contains("splash")) {
                sb.append("        ZxAdsHelper.attachBanner(this, root);\n");
            }
        }

        // Emit Sketchware-style visual logic blocks bound to onCreate and onClick:<widgetId>
        // Merged with w.action inside ONE listener so logic blocks never overwrite navigation!
        java.util.Set<String> widgetsWithClickBlocks = new java.util.HashSet<>();
        if (act.eventLogic != null) {
            for (com.zxdesigner.model.ZxEventLogic ev : act.eventLogic) {
                if ("onCreate".equals(ev.eventName) && ev.blocks != null && !ev.blocks.isEmpty()) {
                    StringBuilder blockBuf = new StringBuilder();
                    for (com.zxdesigner.model.ZxLogicBlock b : ev.blocks) {
                        String code = com.zxdesigner.logic.LogicBlockCatalog.toJavaSnippet(b);
                        if (!code.isEmpty()) blockBuf.append("        ").append(code).append("\n");
                    }
                    sb.append("        // Logic Blocks: onCreate\n");
                    sb.append("        {\n");
                    appendAutoDeclaredVars(sb, "            ", blockBuf.toString());
                    sb.append(blockBuf);
                    sb.append("        }\n");
                } else if (ev.eventName != null && ev.eventName.startsWith("onClick:") && ev.blocks != null && !ev.blocks.isEmpty()) {
                    String wid = ev.eventName.substring("onClick:".length());
                    int idx = -1;
                    for (int k = 0; k < act.widgets.size(); k++) {
                        if (wid.equals(act.widgets.get(k).id)) { idx = k; break; }
                    }
                    if (idx >= 0) {
                        widgetsWithClickBlocks.add(wid);
                        ZxWidgetSpec targetW = act.widgets.get(idx);
                        StringBuilder blockBuf = new StringBuilder();
                        for (com.zxdesigner.model.ZxLogicBlock b : ev.blocks) {
                            String code = com.zxdesigner.logic.LogicBlockCatalog.toJavaSnippet(b);
                            if (!code.isEmpty()) blockBuf.append("            ").append(code).append("\n");
                        }
                        sb.append("        w").append(idx).append(".setOnClickListener(v -> {\n");
                        appendAutoDeclaredVars(sb, "            ", blockBuf.toString());
                        sb.append(blockBuf);
                        if (targetW.action != null && targetW.action.type != null && !ZxActionSpec.NONE.equals(targetW.action.type)) {
                            appendActionBody(sb, "            ", targetW.action, project);
                        }
                        sb.append("        });\n");
                    }
                }
            }
        }

        // Smart Auto-Detect Login / Register Screens when Firebase or Supabase is enabled!
        if (project.backend != null && project.backend.autoDetectAuthScreens
                && (ZxBackendSpec.TYPE_FIREBASE.equals(project.backend.type)
                || ZxBackendSpec.TYPE_SUPABASE.equals(project.backend.type))) {
            String actLow = (act.type + " " + act.name).toLowerCase();
            boolean isLogin = actLow.contains("login") || actLow.contains("signin");
            boolean isRegister = actLow.contains("register") || actLow.contains("signup");
            if (isLogin || isRegister) {
                ZxActivitySpec homeAct = findHomeActivityForAutoRoute(project, act);
                String homeCls = homeAct != null ? sanitizeClassName(homeAct.name) : "";
                boolean isFb = ZxBackendSpec.TYPE_FIREBASE.equals(project.backend.type);
                for (int k = 0; k < act.widgets.size(); k++) {
                    ZxWidgetSpec w = act.widgets.get(k);
                    if (widgetsWithClickBlocks.contains(w.id)) continue;
                    if (w.action != null && w.action.type != null && !ZxActionSpec.NONE.equals(w.action.type)) continue;
                    String wt = w.type != null ? w.type.toUpperCase() : "";
                    if (!wt.contains("BUTTON")) continue;
                    String wl = (w.label + " " + w.prop("text", "")).toLowerCase();
                    boolean looksSubmit = isLogin
                            ? (wl.contains("login") || wl.contains("sign in") || wl.contains("continue") || wl.contains("submit"))
                            : (wl.contains("register") || wl.contains("sign up") || wl.contains("create") || wl.contains("submit"));
                    if (looksSubmit) {
                        sb.append("        // Auto-wired " + (isRegister ? "Sign Up" : "Login") + " → " + (isFb ? "Firebase" : "Supabase") + " + SharedPrefs + Home\n");
                        sb.append("        w").append(k).append(".setOnClickListener(v -> {\n");
                        sb.append("            final String _zxEmail = ZxUiHelper.findInputText(zxViews, \"email\", \"\");\n");
                        sb.append("            final String _zxPass = ZxUiHelper.findInputText(zxViews, \"password\", \"\");\n");
                        if (isRegister) {
                            sb.append("            final String _zxName = ZxUiHelper.findInputText(zxViews, \"name\", \"User\");\n");
                            sb.append("            ZxUiHelper.signUp(this, _zxName, _zxEmail, _zxPass, (_ok, _msg) -> {\n");
                        } else {
                            sb.append("            ZxUiHelper.login(this, _zxEmail, _zxPass, (_ok, _msg) -> {\n");
                        }
                        sb.append("                if (_ok) {\n");
                        sb.append("                    ZxUiHelper.saveUserSession(this, _zxEmail, \"ok\");\n");
                        sb.append("                    ZxUiHelper.toast(this, _msg);\n");
                        if (!homeCls.isEmpty()) {
                            sb.append("                    startActivity(new Intent(this, ").append(homeCls).append(".class));\n");
                            sb.append("                    finish();\n");
                        }
                        sb.append("                } else {\n");
                        sb.append("                    ZxUiHelper.showDialog(this, \"Auth Failed\", _msg, \"Retry\", null);\n");
                        sb.append("                }\n");
                        sb.append("            });\n");
                        sb.append("        });\n");
                    }
                }
            }
        }
        sb.append("    }\n}\n");
        return sb.toString();
    }

    /**
     * Prevents "cannot be resolved to a variable" ECJ errors when users paste or add
     * snippets referencing email, password, fullName, or jsonResponse directly.
     */
    private static void appendAutoDeclaredVars(StringBuilder sb, String ind, String code) {
        if (code == null || code.isEmpty()) return;
        if (needsVar(code, "email")) {
            sb.append(ind).append("final String email = ZxUiHelper.findInputText(zxViews, \"email\", ZxUiHelper.getSavedEmail(this));\n");
        }
        if (needsVar(code, "password")) {
            sb.append(ind).append("final String password = ZxUiHelper.findInputText(zxViews, \"password\", \"\");\n");
        }
        if (needsVar(code, "fullName")) {
            sb.append(ind).append("final String fullName = ZxUiHelper.findInputText(zxViews, \"name\", \"User\");\n");
        }
        if (needsVar(code, "jsonResponse")) {
            sb.append(ind).append("final String jsonResponse = ZxUiHelper.readPref(this, \"last_json\", \"{}\");\n");
        }
    }

    private static boolean needsVar(String code, String varName) {
        // Strip string literals first so "email" inside quotes doesn't trigger false positives
        String stripped = code.replaceAll("\"(?:\\\\.|[^\"\\\\])*\"", "\"\"");
        boolean used = java.util.regex.Pattern.compile("\\b" + varName + "\\b").matcher(stripped).find();
        if (!used) return false;
        boolean declared = java.util.regex.Pattern.compile("\\bString\\s+" + varName + "\\b").matcher(stripped).find();
        return !declared;
    }

    private static ZxActivitySpec findHomeActivityForAutoRoute(ZxProject project, ZxActivitySpec exclude) {
        if (project == null || project.activities == null) return null;
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled || !a.included || (exclude != null && exclude.id.equals(a.id))) continue;
            if (a.name.toLowerCase().contains("home") || a.name.toLowerCase().contains("main") || "DASHBOARD".equalsIgnoreCase(a.type)) {
                return a;
            }
        }
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled || !a.included || (exclude != null && exclude.id.equals(a.id))) continue;
            if (!a.name.toLowerCase().contains("splash") && !a.name.toLowerCase().contains("login")) {
                return a;
            }
        }
        return null;
    }

    private static void appendActionJava(StringBuilder sb, String var, ZxActionSpec action, ZxProject project) {
        if (action == null || action.type == null || ZxActionSpec.NONE.equals(action.type)) return;
        sb.append("        ").append(var).append(".setOnClickListener(new View.OnClickListener() {\n");
        sb.append("            @Override public void onClick(View v) {\n");
        appendActionBody(sb, "                ", action, project);
        sb.append("            }\n        });\n");
    }

    private static void appendActionBody(StringBuilder sb, String ind, ZxActionSpec action, ZxProject project) {
        if (action == null || action.type == null || ZxActionSpec.NONE.equals(action.type)) return;
        if (ZxActionSpec.OPEN_ACTIVITY.equals(action.type)) {
            ZxActivitySpec target = project.findActivityById(action.target);
            if (target != null && target.enabled && target.included) {
                sb.append(ind).append("startActivity(new Intent(v.getContext(), ")
                        .append(sanitizeClassName(target.name)).append(".class));\n");
            } else {
                sb.append(ind).append("Toast.makeText(v.getContext(), \"Target screen not enabled\", Toast.LENGTH_SHORT).show();\n");
            }
        } else if (ZxActionSpec.OPEN_URL.equals(action.type) && !action.target.isEmpty()) {
            sb.append(ind).append("try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(\"")
                    .append(escapeJava(action.target)).append("\")));\n");
            sb.append(ind).append("} catch (Exception e) { Toast.makeText(v.getContext(), \"Cannot open link\", Toast.LENGTH_SHORT).show(); }\n");
        } else if (ZxActionSpec.TOGGLE_DRAWER.equals(action.type)) {
            sb.append(ind).append("zxToggleDrawer();\n");
        } else if (ZxActionSpec.OPEN_EXTERNAL_APP.equals(action.type) && !action.target.isEmpty()) {
            sb.append(ind).append("{ Intent li = getPackageManager().getLaunchIntentForPackage(\"")
                    .append(escapeJava(action.target)).append("\"); if (li != null) startActivity(li); else Toast.makeText(v.getContext(), \"App not installed: ")
                    .append(escapeJava(action.target)).append("\", Toast.LENGTH_SHORT).show(); }\n");
        } else if (ZxActionSpec.OPEN_LOGIN.equals(action.type) || ZxActionSpec.OPEN_PROFILE.equals(action.type)) {
            String frag = ZxActionSpec.OPEN_LOGIN.equals(action.type) ? "login" : "profile";
            String label = ZxActionSpec.OPEN_LOGIN.equals(action.type) ? "Login" : "Profile";
            ZxActivitySpec t = findActivityByNameFragment(project, frag);
            if (t != null) {
                sb.append(ind).append("startActivity(new Intent(v.getContext(), ").append(sanitizeClassName(t.name)).append(".class));\n");
            } else {
                sb.append(ind).append("Toast.makeText(v.getContext(), \"").append(label).append(" screen not found - create one and it will connect automatically\", Toast.LENGTH_LONG).show();\n");
            }
        } else if (ZxActionSpec.GO_BACK.equals(action.type)) {
            sb.append(ind).append("finish();\n");
        } else if (ZxActionSpec.SHARE.equals(action.type)) {
            sb.append(ind).append("Intent s = new Intent(Intent.ACTION_SEND); s.setType(\"text/plain\"); s.putExtra(Intent.EXTRA_TEXT, \"")
                    .append(escapeJava(action.target.isEmpty() ? project.appName : action.target))
                    .append("\"); startActivity(Intent.createChooser(s, \"Share\"));\n");
        } else if (ZxActionSpec.CALL.equals(action.type)) {
            sb.append(ind).append("try { startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(\"tel:")
                    .append(escapeJava(action.target)).append("\"))); } catch (Exception e) { Toast.makeText(v.getContext(), \"Cannot place call\", Toast.LENGTH_SHORT).show(); }\n");
        } else if (ZxActionSpec.SEND_EMAIL.equals(action.type)) {
            sb.append(ind).append("try { startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse(\"mailto:")
                    .append(escapeJava(action.target)).append("\"))); } catch (Exception e) { Toast.makeText(v.getContext(), \"No email app found\", Toast.LENGTH_SHORT).show(); }\n");
        } else if (ZxActionSpec.INTERNAL_ACTION.equals(action.type)) {
            sb.append(ind).append("Toast.makeText(v.getContext(), \"")
                    .append(escapeJava(action.target.isEmpty() ? action.summary() : action.target))
                    .append("\", Toast.LENGTH_SHORT).show();\n");
        } else {
            sb.append(ind).append("Toast.makeText(v.getContext(), \"Action: ")
                    .append(escapeJava(action.summary())).append("\", Toast.LENGTH_SHORT).show();\n");
        }
    }

    private static ZxActivitySpec findActivityByNameFragment(ZxProject project, String fragment) {
        if (project == null || fragment == null) return null;
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled || !a.included) continue;
            if (sanitizeClassName(a.name).toLowerCase().contains(fragment.toLowerCase())) return a;
        }
        return null;
    }

    private static ZxActivitySpec findActivityForMenuItem(ZxProject project, String item) {
        if (project == null || item == null) return null;
        String clean = item.trim().replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        if (clean.isEmpty()) return null;
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled || !a.included) continue;
            String cn = sanitizeClassName(a.name).replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
            String dn = a.displayTitle != null ? a.displayTitle.replaceAll("[^a-zA-Z0-9]", "").toLowerCase() : "";
            if (cn.equals(clean) || dn.equals(clean) || cn.contains(clean) || clean.contains(cn)) return a;
        }
        return null;
    }

    private static int iconDrawableIndex(ZxProject project, String file) {
        if (project == null || file == null || file.trim().isEmpty()) return -1;
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        for (ZxActivitySpec a : project.activities) {
            if (a.widgets == null) continue;
            for (ZxWidgetSpec w : a.widgets) {
                String f = w.prop("iconPackFile", "");
                if (f != null && !f.trim().isEmpty()) seen.add(f.trim());
            }
        }
        int i = 0;
        for (String f : seen) {
            if (f.equals(file.trim())) return i;
            i++;
        }
        return -1;
    }

    private static String buildAppGradle(String pkg, ZxProject p) {
        StringBuilder sb = new StringBuilder();
        sb.append("plugins { id 'com.android.application' }\n\n");
        sb.append("android {\n");
        sb.append("    namespace '").append(pkg).append("'\n");
        sb.append("    compileSdk 35\n");
        sb.append("    defaultConfig {\n");
        sb.append("        applicationId '").append(pkg).append("'\n");
        sb.append("        minSdk 24\n");
        sb.append("        targetSdk 34\n");
        sb.append("        versionCode ").append(Math.max(1, p.versionCode)).append("\n");
        sb.append("        versionName '").append(escapeJava(p.versionName)).append("'\n");
        sb.append("    }\n");
        sb.append("    compileOptions { sourceCompatibility JavaVersion.VERSION_17; targetCompatibility JavaVersion.VERSION_17 }\n");
        sb.append("}\n\ndependencies {\n");
        for (ZxLibrarySpec lib : p.libraries) {
            if (lib.enabled && lib.compatible && ZxLibrarySpec.TYPE_MAVEN.equals(lib.type)) {
                sb.append("    implementation '").append(lib.coordinate).append("'\n");
            }
        }
        String backendDeps = com.zxdesigner.backend.BackendCodeGenerator.buildGradleDependencies(p);
        if (!backendDeps.isEmpty()) {
            sb.append(backendDeps);
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static String buildFallbackIconDrawable(String kind) {
        String pathData;
        if ("menu".equals(kind)) {
            pathData = "M3,6 L21,6 M3,12 L21,12 M3,18 L21,18";
        } else if ("close".equals(kind)) {
            pathData = "M6,6 L18,18 M18,6 L6,18";
        } else if ("search".equals(kind)) {
            pathData = "M11,4 a7,7 0 1,0 0.001,0 M16,16 L21,21";
        } else {
            pathData = "M9,5 L16,12 L9,19";
        }
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
                "    android:width=\"24dp\" android:height=\"24dp\" android:viewportWidth=\"24\" android:viewportHeight=\"24\">\n" +
                "    <path android:pathData=\"" + pathData + "\" android:strokeColor=\"#FFFFFF\" android:strokeWidth=\"2\" android:strokeLineCap=\"round\" android:strokeLineJoin=\"round\" android:fillColor=\"#00000000\" />\n" +
                "</vector>\n";
    }

    private static String[] splitItems(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new String[0];
        String[] parts = raw.split(",");
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String part : parts) {
            String t = part.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out.toArray(new String[0]);
    }

    public static String sanitizePackage(String pkg) {
        if (pkg == null || !pkg.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")) {
            return "com.example.zxapp";
        }
        return pkg;
    }

    public static String sanitizeClassName(String name) {
        if (name == null || name.trim().isEmpty()) return "MainActivity";
        String c = name.replaceAll("[^a-zA-Z0-9_]", "");
        if (c.isEmpty() || Character.isDigit(c.charAt(0))) c = "Screen" + c;
        return Character.toUpperCase(c.charAt(0)) + c.substring(1);
    }

    private static String toSnakeCase(String s) {
        return s.replaceAll("([a-z])([A-Z]+)", "$1_$2").toLowerCase();
    }

    private static String safeHex(String hex, String fallback) {
        if (hex == null) return fallback;
        String c = hex.trim();
        if (!c.startsWith("#")) c = "#" + c;
        return c.matches("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{8})$") ? c : fallback;
    }

    private static int safeInt(String s, int fb) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fb; }
    }

    private static float safeFloat(String s, float fb) {
        try { return Float.parseFloat(s); } catch (Exception e) { return fb; }
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "\\'");
    }

    private static String escapeJava(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static void writeText(File file, String content) throws Exception {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write(content);
        }
    }

    private static void copyAssetIfExists(Context ctx, String assetPath, File out) {
        try (InputStream in = ctx.getAssets().open(assetPath);
             FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } catch (Exception ignored) {}
    }

    private static void copyMatchingFiles(File srcDir, File dstDir, String... exts) {
        if (srcDir == null || !srcDir.exists() || !srcDir.isDirectory()) return;
        File[] list = srcDir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (!f.isFile()) continue;
            String low = f.getName().toLowerCase();
            boolean match = false;
            for (String e : exts) if (low.endsWith(e)) { match = true; break; }
            if (match) {
                try {
                    if (!dstDir.exists()) dstDir.mkdirs();
                    copyFile(f, new File(dstDir, f.getName()));
                } catch (Exception ignored) {}
            }
        }
    }

    private static void collectFiles(File root, File dir, List<String> out) {
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) collectFiles(root, f, out);
            else out.add(root.toURI().relativize(f.toURI()).getPath());
        }
    }

    private static void deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteRecursive(c);
        }
        f.delete();
    }
}
