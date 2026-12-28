package com.zxdesigner;

import com.zxdesigner.activity.ActivityTemplates;
import com.zxdesigner.backend.BackendValidator;
import com.zxdesigner.builder.BuildAutoFixer;
import com.zxdesigner.codegen.ProjectCodeGenerator;
import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxEventLogic;
import com.zxdesigner.model.ZxLogicBlock;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxWidgetSpec;
import com.zxtemplates.ZxTemplateCatalog;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class ZxCoreUnitTest {

    @Test
    public void templatesCatalogHasExactlyTenTemplates() {
        assertEquals(10, ZxTemplateCatalog.all().size());
        assertNotNull(ZxTemplateCatalog.find("SIMPLE_APP"));
        assertNotNull(ZxTemplateCatalog.find("SHOP_FIREBASE"));
        assertNotNull(ZxTemplateCatalog.find("LOGIN_BACKEND"));
    }

    @Test
    public void autoFixerRepairsInvalidPackageAndStartActivity() {
        ZxProject p = new ZxProject();
        p.appName = "My Test App!";
        p.packageName = "bad package";
        p.versionName = "";
        p.versionCode = 0;
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        for (ZxActivitySpec a : p.activities) {
            a.enabled = false;
            a.isStartActivity = false;
        }

        BuildAutoFixer.FixReport r = BuildAutoFixer.autoFixProjectAndEnv(null, p, null);
        assertTrue(r.changedProject);
        assertTrue(p.packageName.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$"));
        assertEquals("1.0.0", p.versionName);
        assertEquals(1, p.versionCode);
        assertNotNull(p.findStartActivity());
    }

    @Test
    public void autoFixerRepairsManifestPackageAttribute() throws Exception {
        File tmp = Files.createTempDirectory("zx_mf_test").toFile();
        File javaDir = new File(tmp, "app/src/main/java/com/zx/demo");
        javaDir.mkdirs();
        Files.write(new File(javaDir, "MainActivity.kt").toPath(), "class MainActivity".getBytes(StandardCharsets.UTF_8));
        File manifest = new File(tmp, "app/src/main/AndroidManifest.xml");
        Files.write(manifest.toPath(),
                "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"><application/></manifest>"
                        .getBytes(StandardCharsets.UTF_8));

        boolean patched = BuildAutoFixer.repairGeneratedManifestPackage(tmp);
        assertTrue(patched);
        String xml = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
        assertTrue(xml.contains("package=\"com.zx.demo\""));
    }

    @Test
    public void backendValidatorBlocksSupabaseServiceRoleKey() {
        BackendValidator.ValidationResult vr = BackendValidator.validateSupabaseKeys(
                "https://abc.supabase.co", "service_role_secret_key_1234567890");
        assertFalse(vr.ok);
    }

    @Test
    public void projectCodeGeneratorWorksNullContextAndMergesOnClickWithAction() throws Exception {
        ZxProject p = new ZxProject();
        p.id = "699";
        p.appName = "MergeTest";
        p.packageName = "com.zx.mergetest";
        p.projectFramework = ZxProject.FRAMEWORK_NATIVE_JAVA;
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        ZxActivitySpec home = p.activities.get(3);
        home.isStartActivity = true;

        ZxWidgetSpec btn = new ZxWidgetSpec("BUTTON", "BASIC", "Go", 20, 40, 200, 48);
        btn.action = new ZxActionSpec();
        btn.action.type = ZxActionSpec.OPEN_URL;
        btn.action.target = "https://example.com";
        home.widgets.add(btn);

        ZxEventLogic ev = new ZxEventLogic("onClick:" + btn.id, "onClick Go");
        ev.blocks.add(new ZxLogicBlock("SHOW_TOAST", "Component", "#00E5FF", "Hello", ""));
        home.eventLogic.add(ev);

        File out = Files.createTempDirectory("zx_gen_test").toFile();
        ProjectCodeGenerator.GeneratedOutput gen = ProjectCodeGenerator.generateProject(null, p, out);
        assertTrue(gen.activityCount > 0);
        assertTrue(gen.files.contains("app/src/main/AndroidManifest.xml"));

        File homeJava = new File(out, "app/src/main/java/com/zx/mergetest/HomeActivity.java");
        assertTrue(homeJava.exists());
        String code = new String(Files.readAllBytes(homeJava.toPath()), StandardCharsets.UTF_8);
        assertTrue("Expected lambda onClick", code.contains(".setOnClickListener(v -> {"));
        assertTrue("Expected merged toast block", code.contains("Hello"));
        assertTrue("Expected merged OPEN_URL action", code.contains("https://example.com"));
    }

    @Test
    public void composeCodeGeneratorEmitsManifestPackageAndNavHost() throws Exception {
        ZxProject p = new ZxProject();
        p.id = "700";
        p.appName = "ComposeDemo";
        p.packageName = "com.zx.composedemo";
        p.projectFramework = ZxProject.FRAMEWORK_JETPACK_COMPOSE;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_compose_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        File manifest = new File(out, "app/src/main/AndroidManifest.xml");
        assertTrue(manifest.exists());
        String xml = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
        assertTrue(xml.contains("package=\"com.zx.composedemo\""));
        assertTrue(new File(out, "app/src/main/java/com/zx/composedemo/MainActivity.kt").exists());
    }

    @Test
    public void localApkCompilerD8AndR8ReflectionApisCompileRealDex() throws Throwable {
        File ecjJar = new File("src/main/assets/toolchain/lib/ecj.jar");
        File d8Jar = new File("src/main/assets/toolchain/lib/d8.jar");
        File androidJar = new File("src/main/assets/toolchain/lib/android.jar");
        File lambdaStubs = new File("src/main/assets/toolchain/lib/core-lambda-stubs.jar");
        assertTrue("Missing ecj.jar: " + ecjJar.getAbsolutePath(), ecjJar.exists());
        assertTrue("Missing d8.jar: " + d8Jar.getAbsolutePath(), d8Jar.exists());
        assertTrue("Missing android.jar: " + androidJar.getAbsolutePath(), androidJar.exists());

        File tmp = Files.createTempDirectory("zx_d8r8_test").toFile();
        File src = new File(tmp, "com/zx/t/Demo.java");
        src.getParentFile().mkdirs();
        String code = "package com.zx.t;\n"
                + "import android.app.Activity;\n"
                + "import android.os.Bundle;\n"
                + "import android.widget.Button;\n"
                + "import android.widget.Toast;\n"
                + "public class Demo extends Activity {\n"
                + "  @Override protected void onCreate(Bundle b) {\n"
                + "    super.onCreate(b);\n"
                + "    Button btn = new Button(this);\n"
                + "    btn.setOnClickListener(v -> Toast.makeText(this, \"OK\", Toast.LENGTH_SHORT).show());\n"
                + "    setContentView(btn);\n"
                + "  }\n"
                + "}\n";
        Files.write(src.toPath(), code.getBytes(StandardCharsets.UTF_8));

        File clsDir = new File(tmp, "cls");
        clsDir.mkdirs();
        java.net.URLClassLoader ecjCl = new java.net.URLClassLoader(new java.net.URL[]{ecjJar.toURI().toURL()});
        Class<?> ecjMain = ecjCl.loadClass("org.eclipse.jdt.internal.compiler.batch.Main");
        Class<?> progressCls = ecjCl.loadClass("org.eclipse.jdt.core.compiler.CompilationProgress");
        java.io.StringWriter err = new java.io.StringWriter();
        Object ok = ecjMain.getMethod("compile", String[].class, java.io.PrintWriter.class, java.io.PrintWriter.class, progressCls)
                .invoke(null, new String[]{
                        "-1.8", "-proc:none", "-nowarn", "-encoding", "UTF-8",
                        "-bootclasspath", androidJar.getAbsolutePath() + File.pathSeparator + lambdaStubs.getAbsolutePath(),
                        "-d", clsDir.getAbsolutePath(), src.getAbsolutePath()
                }, new java.io.PrintWriter(new java.io.StringWriter(), true), new java.io.PrintWriter(err, true), null);
        assertEquals("ECJ failed: " + err, Boolean.TRUE, ok);

        java.util.List<File> classes = new java.util.ArrayList<>();
        Files.walk(clsDir.toPath()).filter(p -> p.toString().endsWith(".class")).forEach(p -> classes.add(p.toFile()));
        assertFalse(classes.isEmpty());

        java.net.URLClassLoader d8Cl = new java.net.URLClassLoader(new java.net.URL[]{d8Jar.toURI().toURL()});
        java.util.List<File> libs = java.util.Arrays.asList(androidJar, lambdaStubs);

        // 1. Test D8 programmatic API (Collection.class fix!)
        File d8Out = new File(tmp, "d8_out");
        d8Out.mkdirs();
        com.zxdesigner.builder.LocalApkCompiler.runD8WithClassLoader(
                d8Cl, classes, java.util.Collections.emptyList(), java.util.Collections.emptyList(), libs, d8Out, false);
        assertTrue("D8 must emit classes.dex", new File(d8Out, "classes.dex").exists());

        // 2. Test R8 programmatic API (Collection.class + keep rules!)
        File r8Out = new File(tmp, "r8_out");
        r8Out.mkdirs();
        com.zxdesigner.builder.LocalApkCompiler.runR8WithClassLoader(
                d8Cl, classes, java.util.Collections.emptyList(), java.util.Collections.emptyList(), libs, r8Out);
        assertTrue("R8 must emit classes.dex", new File(r8Out, "classes.dex").exists());

        ecjCl.close();
        d8Cl.close();
    }

    @Test
    public void multiDexPackagerIncludesAllClassesDexEntries() throws Exception {
        File tmp = Files.createTempDirectory("zx_multidex_test").toFile();
        File baseApk = new File(tmp, "base.apk");
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(baseApk))) {
            zos.putNextEntry(new java.util.zip.ZipEntry("AndroidManifest.xml"));
            zos.write(new byte[]{1, 2, 3, 4});
            zos.closeEntry();
            byte[] arsc = new byte[]{10, 20, 30, 40};
            java.util.zip.ZipEntry ze = new java.util.zip.ZipEntry("resources.arsc");
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(arsc);
            ze.setMethod(java.util.zip.ZipEntry.STORED);
            ze.setSize(arsc.length);
            ze.setCompressedSize(arsc.length);
            ze.setCrc(crc.getValue());
            zos.putNextEntry(ze);
            zos.write(arsc);
            zos.closeEntry();
        }
        File d1 = new File(tmp, "classes.dex");
        File d2 = new File(tmp, "classes2.dex");
        Files.write(d1.toPath(), new byte[]{5, 6, 7});
        Files.write(d2.toPath(), new byte[]{8, 9, 10});

        File outApk = new File(tmp, "out.apk");
        com.zxdesigner.builder.LocalApkCompiler.addAllDexToApk(baseApk,
                com.zxdesigner.builder.LocalApkCompiler.collectDexFiles(tmp), outApk);

        java.util.Set<String> names = new java.util.HashSet<>();
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(outApk)) {
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) names.add(en.nextElement().getName());
            assertEquals(java.util.zip.ZipEntry.STORED, zf.getEntry("resources.arsc").getMethod());
        }
        assertTrue(names.contains("classes.dex"));
        assertTrue(names.contains("classes2.dex"));
        assertTrue(names.contains("AndroidManifest.xml"));
    }

    @Test
    public void buildErrorParserExtractsEcjAndAaptLocations() {
        String ecjErr = "IllegalStateException: ECJ compilation failed:\n----------\n"
                + "1. ERROR in /data/data/com.zxdesigner/files/builds/605/project_src/app/src/main/java/com/zx/smarthome/HomeActivity.java (at line 71)\n"
                + "    w0.setText(\"Energy Usage: 4.2 kWh\");\n"
                + "    ^^^^^^^^^^\n"
                + "The method setText(String) is undefined for the type LinearLayout\n";
        com.zxdesigner.builder.BuildErrorParser.ParsedError p = com.zxdesigner.builder.BuildErrorParser.parse(ecjErr, "", 0);
        assertTrue(p.hasLocation());
        assertEquals(71, p.lineNumber);
        assertEquals("HomeActivity.java", p.shortFileName());
        assertTrue(p.message.contains("setText"));

        String aaptErr = "/tmp/res/values/strings.xml:12: error: resource not found";
        com.zxdesigner.builder.BuildErrorParser.ParsedError p2 = com.zxdesigner.builder.BuildErrorParser.parse(aaptErr, "", 0);
        assertTrue(p2.hasLocation());
        assertEquals(12, p2.lineNumber);
        assertEquals("strings.xml", p2.shortFileName());
    }

    @Test
    public void allWidgetTypesCompileCleanlyWithEcj461() throws Throwable {
        File ecjJar = new File("src/main/assets/toolchain/lib/ecj.jar");
        File androidJar = new File("src/main/assets/toolchain/lib/android.jar");
        File lambdaStubs = new File("src/main/assets/toolchain/lib/core-lambda-stubs.jar");
        assertTrue(ecjJar.exists() && androidJar.exists());

        ZxProject p = new ZxProject();
        p.id = "605";
        p.appName = "Smart Home All Widgets";
        p.packageName = "com.zx.allwidgets";
        p.projectFramework = ZxProject.FRAMEWORK_NATIVE_JAVA;
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        ZxActivitySpec home = p.activities.get(3);
        home.isStartActivity = true;
        home.widgets.clear();

        String[] allTypes = new String[]{
                "TEXT", "BUTTON", "GRADIENT_BUTTON", "ANIMATED_BUTTON", "FLOATING_BUTTON",
                "INPUT", "SWITCH", "CHECKBOX", "RADIO", "PROGRESS", "SEEKBAR", "RATING",
                "IMAGE", "IMAGE_CARD", "ICON", "DIVIDER", "BANNER_CARD", "BASIC_CARD",
                "PRODUCT_CARD", "PROFILE_CARD", "FEATURE_CARD", "CATEGORY_CARD", "GLASS_CARD",
                "PREMIUM_BANNER", "CUSTOM_NAV", "HEADER", "MENU", "SEARCH", "CHIPS", "TABS",
                "LISTVIEW", "GRIDVIEW", "BOTTOM_NAV", "FORM", "LOGIN_FORM", "API_DATA",
                "FIREBASE_LOGIN", "FIREBASE_DATA", "SUPABASE_LOGIN", "SUPABASE_DATA"
        };
        for (int i = 0; i < allTypes.length; i++) {
            ZxWidgetSpec w = new ZxWidgetSpec(allTypes[i], "BASIC", "W" + i, 16, i * 40, 300, 48);
            w.setProp("title", "Title " + i);
            w.setProp("subtitle", "Subtitle " + i);
            w.setProp("text", "Text " + i);
            home.widgets.add(w);
        }

        File out = Files.createTempDirectory("zx_allw_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        // Minimal R.java stub matching layout IDs referenced by generated Activities
        File rJava = new File(out, "app/src/main/java/com/zx/allwidgets/R.java");
        StringBuilder rCode = new StringBuilder();
        rCode.append("package com.zx.allwidgets;\npublic final class R {\n");
        rCode.append("  public static final class id { public static final int zx_root = 1; public static final int zx_drawer_panel = 2; public static final int zx_drawer_scrim = 3; }\n");
        rCode.append("  public static final class drawable { public static final int zx_icon_menu = 1; }\n");
        rCode.append("  public static final class layout {\n");
        for (ZxActivitySpec a : p.activities) {
            String cn = ProjectCodeGenerator.sanitizeClassName(a.name);
            String ln = "activity_" + cn.replaceAll("([a-z])([A-Z]+)", "$1_$2").toLowerCase();
            rCode.append("    public static final int ").append(ln).append(" = 1;\n");
        }
        rCode.append("  }\n}\n");
        Files.write(rJava.toPath(), rCode.toString().getBytes(StandardCharsets.UTF_8));

        java.util.List<File> javaFiles = new java.util.ArrayList<>();
        Files.walk(new File(out, "app/src/main/java").toPath())
                .filter(fp -> fp.toString().endsWith(".java"))
                .forEach(fp -> javaFiles.add(fp.toFile()));
        File clsDir = new File(out, "cls");
        clsDir.mkdirs();

        java.util.List<String> args = new java.util.ArrayList<>();
        args.add("-1.8");
        args.add("-proc:none");
        args.add("-nowarn");
        args.add("-encoding");
        args.add("UTF-8");
        args.add("-bootclasspath");
        args.add(androidJar.getAbsolutePath() + File.pathSeparator + lambdaStubs.getAbsolutePath());
        args.add("-d");
        args.add(clsDir.getAbsolutePath());
        for (File jf : javaFiles) args.add(jf.getAbsolutePath());

        java.net.URLClassLoader ecjCl = new java.net.URLClassLoader(new java.net.URL[]{ecjJar.toURI().toURL()});
        Class<?> ecjMain = ecjCl.loadClass("org.eclipse.jdt.internal.compiler.batch.Main");
        Class<?> progressCls = ecjCl.loadClass("org.eclipse.jdt.core.compiler.CompilationProgress");
        java.io.StringWriter err = new java.io.StringWriter();
        Object ok = ecjMain.getMethod("compile", String[].class, java.io.PrintWriter.class, java.io.PrintWriter.class, progressCls)
                .invoke(null, args.toArray(new String[0]),
                        new java.io.PrintWriter(new java.io.StringWriter(), true),
                        new java.io.PrintWriter(err, true), null);
        ecjCl.close();
        assertEquals("ECJ failed compiling all 40 widget types:\n" + err, Boolean.TRUE, ok);
    }
}
