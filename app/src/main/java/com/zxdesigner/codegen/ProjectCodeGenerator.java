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

        // 1. Save full schema JSON inside assets
        File schemaFile = new File(assetsDir, "zx_project.json");
        writeText(schemaFile, new GsonBuilder().setPrettyPrinting().create().toJson(project));

        if (ZxProject.FRAMEWORK_JETPACK_COMPOSE.equals(project.projectFramework)) {
            widgetTotal = ComposeCodeGenerator.generate(project, active, startAct, outRoot);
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

            // 6. Write Gradle files (for Android Studio & GitHub Actions)
            writeText(new File(outRoot, "settings.gradle"),
                    "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n" +
                    "dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\n" +
                    "rootProject.name = \"" + escapeJava(project.appName) + "\"\ninclude ':app'\n");
            writeText(new File(outRoot, "build.gradle"),
                    "plugins { id 'com.android.application' version '8.5.2' apply false }\n");
            writeText(new File(appDir, "build.gradle"), buildAppGradle(pkg, project));

            // 6b. Copy project-local libraries (libs/*.jar|*.aar downloaded via Library Manager)
            // into the generated project so both on-device and Gradle builds can use them.
            try {
                File srcLibsDir = new File(ctx.getFilesDir(), "projects/" + project.id + "/libs");
                if (ctx != null && srcLibsDir.exists()) {
                    File dstLibsDir = new File(appDir, "libs");
                    dstLibsDir.mkdirs();
                    File[] libFiles = srcLibsDir.listFiles();
                    if (libFiles != null) {
                        for (File lf : libFiles) {
                            if (lf.isFile() && (lf.getName().toLowerCase().endsWith(".jar") || lf.getName().toLowerCase().endsWith(".aar"))) {
                                copyFile(lf, new File(dstLibsDir, lf.getName()));
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}

            // 7. Copy CI workflow & portable build script from assets/toolchain if available
            if (ctx != null) {
                copyAssetIfExists(ctx, "toolchain/ci/build-apk.yml", new File(wfDir, "build-apk.yml"));
                copyAssetIfExists(ctx, "toolchain/template/zx_build.sh", new File(outRoot, "zx_build.sh"));
                new File(outRoot, "zx_build.sh").setExecutable(true);
            }
        }

        // 8. README
        writeText(new File(outRoot, "README.md"),
                "# " + project.appName + "\n\n" +
                "Generated by **ZX Designer v2**.\n\n" +
                "- Package: `" + pkg + "`\n" +
                "- Version: `" + project.versionName + "` (" + project.versionCode + ")\n" +
                "- Activities: " + active.size() + "\n" +
                "- Widgets: " + widgetTotal + "\n" +
                "- Backend: " + (project.backend != null ? project.backend.displayLabel() : "None") + "\n\n" +
                "## Security Note\nNo Firebase private credentials or Supabase `service_role` keys are embedded in this project.\n\n" +
                "## Build APK\n1. Push to GitHub to run `.github/workflows/build-apk.yml`\n" +
                "2. Or run `bash zx_build.sh . /path/to/toolchain`\n");

        GeneratedOutput out = new GeneratedOutput(outRoot, active.size(), widgetTotal);
        collectFiles(outRoot, outRoot, out.files);
        return out;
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
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n" +
                "    <string name=\"app_name\">" + escapeXml(p.appName) + "</string>\n" +
                "    <string name=\"app_description\">" + escapeXml(p.description) + "</string>\n" +
                "</resources>\n";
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
                "<ScrollView xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
                "    android:layout_width=\"match_parent\"\n" +
                "    android:layout_height=\"match_parent\"\n" +
                "    android:fillViewport=\"true\"\n" +
                "    android:background=\"" + bg + "\">\n" +
                "    <LinearLayout\n" +
                "        android:id=\"@+id/zx_root\"\n" +
                "        android:layout_width=\"match_parent\"\n" +
                "        android:layout_height=\"wrap_content\"\n" +
                "        android:orientation=\"vertical\"\n" +
                "        android:padding=\"16dp\" />\n" +
                "</ScrollView>\n";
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
        sb.append("import java.io.File;\n\n");
        sb.append("public class ").append(cls).append(" extends Activity {\n");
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
            if ("BUTTON".equals(wtype) || "GRADIENT_BUTTON".equals(wtype) || "ANIMATED_BUTTON".equals(wtype) || "FLOATING_BUTTON".equals(wtype)) {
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
                sb.append("        ").append(var).append(".setText(\"").append(title).append("\");\n");
                sb.append("        ").append(var).append(".setTextColor(Color.WHITE);\n");
                sb.append("        ").append(var).append(".setTextSize(16f);\n");
                sb.append("        ").append(var).append(".setTypeface(Typeface.DEFAULT_BOLD);\n");
                sb.append("        ").append(var).append(".addView(").append(var).append("T);\n");
                if (!sub.isEmpty()) {
                    sb.append("        TextView ").append(var).append("S = new TextView(this);\n");
                    sb.append("        ").append(var).append(".setText(\"").append(sub).append("\");\n");
                    sb.append("        ").append(var).append(".setTextColor(Color.parseColor(\"#9AA4B2\"));\n");
                    sb.append("        ").append(var).append(".setTextSize(13f);\n");
                    sb.append("        ").append(var).append(".addView(").append(var).append("S);\n");
                }
                sb.append("        LinearLayout.LayoutParams ").append(var).append("Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);\n");
                sb.append("        ").append(var).append("Lp.setMargins(0, (int)(10*d), 0, 0);\n");
                appendActionJava(sb, var, w.action, project);
                sb.append("        root.addView(").append(var).append(", ").append(var).append("Lp);\n\n");
            }
        }
        // Emit Sketchware-style visual logic blocks bound to onCreate and onClick:<widgetId>
        if (act.eventLogic != null) {
            for (com.zxdesigner.model.ZxEventLogic ev : act.eventLogic) {
                if ("onCreate".equals(ev.eventName) && ev.blocks != null) {
                    sb.append("        // Logic Blocks: onCreate\n");
                    for (com.zxdesigner.model.ZxLogicBlock b : ev.blocks) {
                        String code = com.zxdesigner.logic.LogicBlockCatalog.toJavaSnippet(b);
                        if (!code.isEmpty()) sb.append("        ").append(code).append("\n");
                    }
                } else if (ev.eventName != null && ev.eventName.startsWith("onClick:") && ev.blocks != null && !ev.blocks.isEmpty()) {
                    String wid = ev.eventName.substring("onClick:".length());
                    int idx = -1;
                    for (int k = 0; k < act.widgets.size(); k++) {
                        if (wid.equals(act.widgets.get(k).id)) { idx = k; break; }
                    }
                    if (idx >= 0) {
                        sb.append("        w").append(idx).append(".setOnClickListener(v -> {\n");
                        for (com.zxdesigner.model.ZxLogicBlock b : ev.blocks) {
                            String code = com.zxdesigner.logic.LogicBlockCatalog.toJavaSnippet(b);
                            if (!code.isEmpty()) sb.append("            ").append(code).append("\n");
                        }
                        sb.append("        });\n");
                    }
                }
            }
        }
        sb.append("    }\n}\n");
        return sb.toString();
    }

    private static void appendActionJava(StringBuilder sb, String var, ZxActionSpec action, ZxProject project) {
        if (action == null || action.type == null || ZxActionSpec.NONE.equals(action.type)) return;
        sb.append("        ").append(var).append(".setOnClickListener(new View.OnClickListener() {\n");
        sb.append("            @Override public void onClick(View v) {\n");
        if (ZxActionSpec.OPEN_ACTIVITY.equals(action.type)) {
            ZxActivitySpec target = project.findActivityById(action.target);
            if (target != null && target.enabled && target.included) {
                sb.append("                startActivity(new Intent(").append("v.getContext(), ")
                        .append(sanitizeClassName(target.name)).append(".class));\n");
            } else {
                sb.append("                Toast.makeText(v.getContext(), \"Target screen not enabled\", Toast.LENGTH_SHORT).show();\n");
            }
        } else if (ZxActionSpec.OPEN_URL.equals(action.type) && !action.target.isEmpty()) {
            sb.append("                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(\"")
                    .append(escapeJava(action.target)).append("\")));\n");
        } else if (ZxActionSpec.GO_BACK.equals(action.type)) {
            sb.append("                finish();\n");
        } else if (ZxActionSpec.SHARE.equals(action.type)) {
            sb.append("                Intent s = new Intent(Intent.ACTION_SEND); s.setType(\"text/plain\"); s.putExtra(Intent.EXTRA_TEXT, \"")
                    .append(escapeJava(action.target.isEmpty() ? project.appName : action.target))
                    .append("\"); startActivity(Intent.createChooser(s, \"Share\"));\n");
        } else if (ZxActionSpec.CALL.equals(action.type)) {
            sb.append("                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(\"tel:")
                    .append(escapeJava(action.target)).append("\")));\n");
        } else if (ZxActionSpec.SEND_EMAIL.equals(action.type)) {
            sb.append("                startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse(\"mailto:")
                    .append(escapeJava(action.target)).append("\")));\n");
        } else {
            sb.append("                Toast.makeText(v.getContext(), \"Action: ")
                    .append(escapeJava(action.summary())).append("\", Toast.LENGTH_SHORT).show();\n");
        }
        sb.append("            }\n        });\n");
    }

    private static String buildAppGradle(String pkg, ZxProject p) {
        StringBuilder sb = new StringBuilder();
        sb.append("plugins { id 'com.android.application' }\n\n");
        sb.append("android {\n");
        sb.append("    namespace '").append(pkg).append("'\n");
        sb.append("    compileSdk 34\n");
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
        if (p.backend != null && ZxBackendSpec.TYPE_FIREBASE.equals(p.backend.type)) {
            sb.append("    // Firebase client dependencies (requires google-services.json — never commit private keys)\n");
            if (p.backend.firebaseAuth) sb.append("    // implementation 'com.google.firebase:firebase-auth:23.0.0'\n");
            if (p.backend.firebaseFirestore) sb.append("    // implementation 'com.google.firebase:firebase-firestore:25.1.0'\n");
        }
        sb.append("}\n");
        return sb.toString();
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
