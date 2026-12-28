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
    public void firebaseConfigMustMatchExactApplicationPackage() {
        String json = "{\"project_info\":{\"project_id\":\"demo-project\"},\"client\":["
                + "{\"client_info\":{\"mobilesdk_app_id\":\"1:123:android:abc\","
                + "\"android_client_info\":{\"package_name\":\"com.example.other\"}}}]}";
        assertFalse(BackendValidator.validateFirebaseJson(json, "com.example.app").ok);
        String matching = json.replace("com.example.other", "com.example.app");
        assertTrue(BackendValidator.validateFirebaseJson(matching, "com.example.app").ok);
    }

    @Test
    public void supabaseAcceptsOnlyPublicPublishableKeyForNewKeyFormat() {
        assertTrue(BackendValidator.validateSupabaseKeys(
                "https://abc.supabase.co", "sb_publishable_1234567890abcdefghijkl").ok);
        assertFalse(BackendValidator.validateSupabaseKeys(
                "https://abc.supabase.co", "sb_secret_1234567890abcdefghijkl").ok);
        assertFalse(BackendValidator.validateSupabaseKeys(
                "https://abc.supabase.co/path", "sb_publishable_1234567890abcdefghijkl").ok);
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
        p.backend.adsEnabled = true;
        p.backend.adsProvider = com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB;
        p.backend.adsTestMode = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_compose_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        File manifest = new File(out, "app/src/main/AndroidManifest.xml");
        assertTrue(manifest.exists());
        String xml = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
        assertTrue(xml.contains("package=\"com.zx.composedemo\""));
        assertTrue(new File(out, "app/src/main/java/com/zx/composedemo/MainActivity.kt").exists());
        String gradle = new String(Files.readAllBytes(new File(out, "app/build.gradle.kts").toPath()), StandardCharsets.UTF_8);
        String main = new String(Files.readAllBytes(new File(out, "app/src/main/java/com/zx/composedemo/MainActivity.kt").toPath()), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("play-services-ads:25.6.0"));
        assertTrue(main.contains("AndroidView(factory = { context -> ZxAdsHelper.createBannerView(context) }"));
        assertTrue(xml.contains("ca-app-pub-3940256099942544~3347511713"));
        assertTrue(new File(out, "app/src/main/java/com/zx/composedemo/ZxAdsHelper.java").exists());
        String rootGradle = new String(Files.readAllBytes(new File(out, "build.gradle.kts").toPath()), StandardCharsets.UTF_8);
        assertTrue(rootGradle.contains("version \"8.6.1\""));
    }

    @Test
    public void generatedNativeAdMobUsesRealSdkCallsAndGoogleTestUnits() throws Exception {
        ZxProject p = new ZxProject();
        p.id = "701";
        p.appName = "AdsDemo";
        p.packageName = "com.zx.adsdemo";
        p.projectFramework = ZxProject.FRAMEWORK_NATIVE_JAVA;
        p.backend.adsEnabled = true;
        p.backend.adsProvider = com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB;
        p.backend.adsTestMode = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_admob_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        File helper = new File(out, "app/src/main/java/com/zx/adsdemo/ZxAdsHelper.java");
        assertTrue(helper.exists());
        String code = new String(Files.readAllBytes(helper.toPath()), StandardCharsets.UTF_8);
        String gradle = new String(Files.readAllBytes(new File(out, "app/build.gradle").toPath()), StandardCharsets.UTF_8);
        String rootGradle = new String(Files.readAllBytes(new File(out, "build.gradle").toPath()), StandardCharsets.UTF_8);
        String gradleProperties = new String(Files.readAllBytes(new File(out, "gradle.properties").toPath()), StandardCharsets.UTF_8);
        String manifest = new String(Files.readAllBytes(new File(out, "app/src/main/AndroidManifest.xml").toPath()), StandardCharsets.UTF_8);
        assertTrue(code.contains("MobileAds.initialize"));
        assertTrue(code.contains("AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize"));
        assertTrue(code.contains("InterstitialAd.load"));
        assertTrue(code.contains("RewardedAd.load"));
        assertTrue(code.contains("onUserEarnedReward"));
        assertTrue(code.contains("ca-app-pub-3940256099942544/9214589741"));
        assertTrue(gradle.contains("play-services-ads:25.6.0"));
        assertTrue(rootGradle.contains("version '8.6.1'"));
        assertTrue(gradleProperties.contains("android.useAndroidX=true"));
        assertTrue(manifest.contains("ca-app-pub-3940256099942544~3347511713"));
    }

    @Test
    public void generatedSupabaseDbUsesApiKeyAndCurrentUserBearerToken() throws Exception {
        ZxProject p = new ZxProject();
        p.id = "702";
        p.appName = "SupabaseAuthDemo";
        p.packageName = "com.zx.sbauthdemo";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_SUPABASE;
        p.backend.supabaseUrl = "https://demo.supabase.co";
        p.backend.supabaseAnonKey = "sb_publishable_1234567890abcdefghijkl";
        p.backend.supabaseAuth = true;
        p.backend.supabaseDatabase = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_supabase_auth_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);
        String code = new String(Files.readAllBytes(new File(out, "app/src/main/java/com/zx/sbauthdemo/ZxSupabaseHelper.java").toPath()), StandardCharsets.UTF_8);
        assertTrue(code.contains("\"apikey\", ANON_KEY"));
        assertTrue(code.contains("getString(\"access_token\""));
        assertTrue(code.contains("Bearer \" + token"));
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

    private void compileProjectWithEcj(File out, ZxProject p, String label) throws Throwable {
        File ecjJar = new File("src/main/assets/toolchain/lib/ecj.jar");
        File androidJar = new File("src/main/assets/toolchain/lib/android.jar");
        File lambdaStubs = new File("src/main/assets/toolchain/lib/core-lambda-stubs.jar");
        String pkg = ProjectCodeGenerator.sanitizePackage(p.packageName);
        String pkgPath = pkg.replace('.', '/');

        File rJava = new File(out, "app/src/main/java/" + pkgPath + "/R.java");
        rJava.getParentFile().mkdirs();
        StringBuilder rCode = new StringBuilder();
        rCode.append("package ").append(pkg).append(";\npublic final class R {\n");
        rCode.append("  public static final class id { public static final int zx_root = 1; public static final int zx_drawer_panel = 2; public static final int zx_drawer_scrim = 3; }\n");
        rCode.append("  public static final class drawable { public static final int zx_icon_menu = 1; public static final int zx_icon_close = 2; public static final int zx_icon_search = 3; }\n");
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
                .filter(fp -> fp.toString().endsWith(".java") && !"ZxAdsHelper.java".equals(fp.getFileName().toString()))
                .forEach(fp -> javaFiles.add(fp.toFile()));
        File adsStub = new File(out, "test_stubs/" + pkgPath + "/ZxAdsHelper.java");
        adsStub.getParentFile().mkdirs();
        String adsStubCode = "package " + pkg + ";\n"
                + "public final class ZxAdsHelper {\n"
                + " public static void init(android.app.Activity a) {}\n"
                + " public static void attachBanner(android.app.Activity a, android.view.ViewGroup v) {}\n"
                + " public static android.view.View createBannerView(android.content.Context c) { return new android.view.View(c); }\n"
                + " public static void showInterstitial(android.app.Activity a) {}\n"
                + " public static void showRewarded(android.app.Activity a, Runnable r) {}\n}\n";
        Files.write(adsStub.toPath(), adsStubCode.getBytes(StandardCharsets.UTF_8));
        javaFiles.add(adsStub);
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
        assertEquals("ECJ failed compiling " + label + ":\n" + err, Boolean.TRUE, ok);
    }

    @Test
    public void firebaseAutoBackendGeneratesHelpersPermissionsComponentsAndCompiles() throws Throwable {
        ZxProject p = new ZxProject();
        p.id = "801";
        p.appName = "FB Auto App";
        p.packageName = "com.zx.fbauto";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_FIREBASE;
        p.backend.firebaseProjectId = "demo-proj-123";
        p.backend.firebaseAuth = true;
        p.backend.firebaseRealtimeDb = true;
        p.backend.firebaseFirestore = true;
        p.backend.firebasePush = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_fb_auto").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        assertTrue(new File(out, "app/src/main/java/com/zx/fbauto/ZxUiHelper.java").exists());
        File firebaseHelper = new File(out, "app/src/main/java/com/zx/fbauto/ZxFirebaseHelper.java");
        assertTrue(firebaseHelper.exists());
        String firebaseCode = new String(Files.readAllBytes(firebaseHelper.toPath()), StandardCharsets.UTF_8);
        assertTrue(firebaseCode.contains("securetoken.googleapis.com/v1/token"));
        assertTrue(firebaseCode.contains("firebaseRequest(act"));
        assertTrue(p.permissions.contains("android.permission.ACCESS_NETWORK_STATE"));
        assertTrue(p.permissions.contains("android.permission.POST_NOTIFICATIONS"));
        String gradle = new String(Files.readAllBytes(new File(out, "app/build.gradle").toPath()), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("com.google.firebase:firebase-auth"));
        assertTrue(gradle.contains("com.google.firebase:firebase-database"));
        String manifest = new String(Files.readAllBytes(new File(out, "app/src/main/AndroidManifest.xml").toPath()), StandardCharsets.UTF_8);
        assertTrue(manifest.contains("POST_NOTIFICATIONS"));
        compileProjectWithEcj(out, p, "Firebase auto-backend");
    }

    @Test
    public void supabaseAutoBackendBlocksServiceRoleAndCompiles() throws Throwable {
        ZxProject p = new ZxProject();
        p.id = "802";
        p.appName = "SB Auto App";
        p.packageName = "com.zx.sbauto";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_SUPABASE;
        p.backend.supabaseUrl = "https://demo.supabase.co";
        p.backend.supabaseAnonKey = "service_role_NEVER_EMBED_THIS";
        p.backend.supabaseAuth = true;
        p.backend.supabaseDatabase = true;
        p.backend.supabaseStorage = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_sb_auto").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        File sbFile = new File(out, "app/src/main/java/com/zx/sbauto/ZxSupabaseHelper.java");
        assertTrue(sbFile.exists());
        String sbCode = new String(Files.readAllBytes(sbFile.toPath()), StandardCharsets.UTF_8);
        assertFalse("service_role key must NEVER be embedded", sbCode.contains("service_role_NEVER_EMBED_THIS"));
        assertTrue(sbCode.contains("grant_type=refresh_token"));
        assertTrue(sbCode.contains("sendDbRequest(act, method, url, body, fresh, cb)"));
        compileProjectWithEcj(out, p, "Supabase auto-backend");
    }

    @Test
    public void restAutoBackendGeneratesApiHelperAndCompiles() throws Throwable {
        ZxProject p = new ZxProject();
        p.id = "803";
        p.appName = "API Auto App";
        p.packageName = "com.zx.apiauto";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_REST;
        p.backend.restBaseUrl = "https://api.example.com/v1";
        p.backend.restAuthHeaderName = "Authorization";
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_api_auto").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        assertTrue(new File(out, "app/src/main/java/com/zx/apiauto/ZxApiHelper.java").exists());
        compileProjectWithEcj(out, p, "REST API auto-backend");
    }

    @Test
    public void allCuratedLogicBlocksCompileCleanlyWithEcj461() throws Throwable {
        String blocksJson = new String(Files.readAllBytes(new File("src/main/assets/blocks.json").toPath()), StandardCharsets.UTF_8);
        com.zxdesigner.logic.LogicBlockCatalog.BlocksFile bf = com.zxdesigner.logic.LogicBlockCatalog.loadFromJson(blocksJson);
        assertTrue("Expected curated block catalog (30-60 blocks)", bf.blocks.size() >= 30 && bf.blocks.size() <= 60);

        ZxProject p = new ZxProject();
        p.id = "804";
        p.appName = "All Curated Blocks";
        p.packageName = "com.zx.allblocks";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_NONE;
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        ZxActivitySpec home = p.activities.get(3);
        home.isStartActivity = true;

        ZxWidgetSpec btn = new ZxWidgetSpec("BUTTON", "BASIC", "Run All", 20, 20, 200, 48);
        home.widgets.add(btn);

        ZxEventLogic ev = new ZxEventLogic("onClick:" + btn.id, "onClick Run All");
        for (com.zxdesigner.logic.LogicBlockCatalog.BlockSpec spec : bf.blocks) {
            String p1 = "Sample";
            String p2 = "Value";
            if ("ADD_SOURCE_DIRECTLY".equals(spec.opcode)) {
                p1 = "ZxUiHelper.toast(this, \"Raw Java OK\");";
                p2 = "";
            } else if ("VIBRATE".equals(spec.opcode) || "DELAY_MS".equals(spec.opcode)) {
                p1 = "150";
                p2 = "Done";
            } else if ("SWITCH_ACTIVITY_DELAY".equals(spec.opcode)) {
                p1 = "HomeActivity";
                p2 = "1200";
            } else if ("SET_PROGRESS".equals(spec.opcode)) {
                p1 = "w0";
                p2 = "75";
            } else if ("SET_ALPHA".equals(spec.opcode)) {
                p1 = "w0";
                p2 = "0.8";
            } else if ("SET_TEXT_COLOR".equals(spec.opcode) || "SET_BG_COLOR".equals(spec.opcode)) {
                p1 = "w0";
                p2 = "#00FF87";
            } else if ("ANIMATE_FADE_IN".equals(spec.opcode)) {
                p1 = "w0";
                p2 = "400";
            }
            ev.blocks.add(new ZxLogicBlock(spec.opcode, spec.category, spec.color, p1, p2));
        }
        home.eventLogic.add(ev);

        File out = Files.createTempDirectory("zx_allblocks_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        // Even with backend=NONE, FB_* & SB_* blocks must auto-generate their helper classes!
        assertTrue(new File(out, "app/src/main/java/com/zx/allblocks/ZxFirebaseHelper.java").exists());
        assertTrue(new File(out, "app/src/main/java/com/zx/allblocks/ZxSupabaseHelper.java").exists());
        compileProjectWithEcj(out, p, "all " + bf.blocks.size() + " curated logic blocks");
    }

    @Test
    public void zxJarCatalogsLoadPermissionsSnippetsAndValidator() {
        assertTrue("Expected 90+ permissions in zx.jar", com.zxruntime.ZxPermissionCatalog.all().size() >= 90);
        assertTrue("Expected 35+ snippets in zx.jar", com.zxruntime.ZxSnippetCatalog.all().size() >= 35);
        assertFalse(com.zxruntime.ZxPermissionCatalog.filter("camera", "All").isEmpty());
        assertFalse(com.zxruntime.ZxSnippetCatalog.filter("firebase", "Firebase").isEmpty());
        assertTrue(com.zxruntime.ZxValidator.isValidEmail("dev@zxdesigner.app"));
        assertFalse(com.zxruntime.ZxValidator.isValidEmail("not-an-email"));
        assertTrue(new File("libs/zx.jar").exists());
        assertTrue(new File("libs/zx.aar").exists());
    }

    @Test
    public void buildErrorParserParseAllExtractsMultipleCompilerErrors() {
        String multi = "----------\n"
                + "1. ERROR in /tmp/src/HomeActivity.java (at line 42)\n"
                + "    foo.bar();\n"
                + "    ^^^^^^^\n"
                + "cannot find symbol foo\n"
                + "----------\n"
                + "2. ERROR in /tmp/src/LoginActivity.java (at line 88)\n"
                + "    int x = \"abc\";\n"
                + "            ^^^^^\n"
                + "Type mismatch: cannot convert from String to int\n";
        java.util.List<com.zxdesigner.builder.BuildErrorParser.ParsedError> all =
                com.zxdesigner.builder.BuildErrorParser.parseAll(multi, "", 0);
        assertEquals(2, all.size());
        assertEquals("HomeActivity.java", all.get(0).shortFileName());
        assertEquals(42, all.get(0).lineNumber);
        assertEquals("LoginActivity.java", all.get(1).shortFileName());
        assertEquals(88, all.get(1).lineNumber);
    }

    @Test
    public void customStringsExportToStringsXml() throws Exception {
        ZxProject p = new ZxProject();
        p.id = "901";
        p.appName = "Strings Demo";
        p.packageName = "com.zx.stringsdemo";
        p.customStrings.put("welcome_msg", "Hello from ZX!");
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        File out = Files.createTempDirectory("zx_strings_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        String xml = new String(Files.readAllBytes(new File(out, "app/src/main/res/values/strings.xml").toPath()), StandardCharsets.UTF_8);
        assertTrue(xml.contains("<string name=\"welcome_msg\">Hello from ZX!</string>"));
    }

    @Test
    public void animatedGifsAndRuntimeArchivesAreIntact() throws Exception {
        String[] gifs = new String[]{
                "src/main/assets/anim/zx_splash_loader.gif",
                "src/main/assets/anim/zx_welcome_hero.gif",
                "src/main/assets/anim/zx_build_pulse.gif",
                "src/main/assets/anim/zx_success_check.gif"
        };
        for (String path : gifs) {
            File f = new File(path);
            assertTrue("Missing GIF: " + path, f.exists() && f.length() > 10_000);
            byte[] hdr = new byte[6];
            try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                assertEquals(6, fis.read(hdr));
            }
            String sig = new String(hdr, StandardCharsets.US_ASCII);
            assertTrue("Invalid GIF header in " + path + ": " + sig, "GIF89a".equals(sig) || "GIF87a".equals(sig));
        }
        String[] zips = new String[]{
                "libs/zx.jar", "libs/zx.aar", "libs/zx-templates.jar", "libs/zx-widgets-1000.aar",
                "src/main/assets/icon.pack.zip",
                "src/main/assets/toolchain/dex/ecj-dex.jar",
                "src/main/assets/toolchain/dex/d8-dex.jar"
        };
        for (String zp : zips) {
            try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(new File(zp))) {
                assertTrue("Empty archive: " + zp, zf.size() > 0);
            }
        }
    }

    @Test
    public void splashWithLegacyUnboundEmailPasswordSnippetCompilesCleanly() throws Throwable {
        // Exact reproduction of user project #606 (com.mesell) SplashActivity.java:117 error!
        ZxProject p = new ZxProject();
        p.id = "606";
        p.appName = "MeSell";
        p.packageName = "com.mesell";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_FIREBASE;
        p.backend.firebaseAuth = true;
        p.backend.firebaseRealtimeDb = true;
        p.backend.adsEnabled = true;
        p.backend.adsProvider = com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB;
        p.backend.material3Enabled = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();

        ZxActivitySpec splash = p.activities.get(0);
        ZxEventLogic onCreate = splash.getOrCreateEvent("onCreate", "onCreate");
        onCreate.blocks.add(new ZxLogicBlock("ADD_SOURCE_DIRECTLY", "Core", "#00FF87",
                "ZxFirebaseHelper.login(this, email, password, (ok, msg) -> {\n"
                        + "    if (ok) ZxUiHelper.switchActivity(this, \"HomeActivity\");\n"
                        + "    else ZxUiHelper.showDialog(this, \"Failed\", msg, \"OK\", null);\n"
                        + "});", ""));

        File out = Files.createTempDirectory("zx_606_repro").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        // Verify SharedPreferences, Ads & Material 3 auto-wired
        boolean hasPrefs = false, hasAds = false, hasM3 = false;
        for (com.zxdesigner.model.ZxComponentSpec c : p.components) {
            if ("prefs".equals(c.name)) hasPrefs = true;
            if ("ads".equals(c.name)) hasAds = true;
            if ("material3".equals(c.name)) hasM3 = true;
        }
        assertTrue("SharedPreferences must auto-add when Firebase is ON", hasPrefs);
        assertTrue("Ads component must auto-add when Ads is ON", hasAds);
        assertTrue("Material3 component must auto-add when Material3 is ON", hasM3);
        assertTrue(new File(out, "app/src/main/java/com/mesell/ZxAdsHelper.java").exists());
        String mf = new String(Files.readAllBytes(new File(out, "app/src/main/AndroidManifest.xml").toPath()), StandardCharsets.UTF_8);
        assertTrue(mf.contains("com.google.android.gms.ads.APPLICATION_ID"));
        assertTrue(mf.contains("com.google.android.gms.permission.AD_ID"));
        String gradle = new String(Files.readAllBytes(new File(out, "app/build.gradle").toPath()), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("play-services-ads:25.6.0"));
        assertTrue(gradle.contains("material:1.12.0"));

        compileProjectWithEcj(out, p, "project #606 com.mesell reproduction");
    }

    @Test
    public void loginScreenAutoWiresFirebaseAuthAndHomeNavigationAndCompiles() throws Throwable {
        ZxProject p = new ZxProject();
        p.id = "902";
        p.appName = "Auto Auth Shop";
        p.packageName = "com.zx.autoauth";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_FIREBASE;
        p.backend.firebaseAuth = true;
        p.backend.autoDetectAuthScreens = true;
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        ZxActivitySpec login = p.activities.get(1);
        ZxWidgetSpec btn = new ZxWidgetSpec("BUTTON", "BASIC", "Login", 20, 200, 260, 48);
        btn.setProp("text", "Login");
        login.widgets.add(btn);

        File out = Files.createTempDirectory("zx_autoauth_test").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);

        String loginJava = new String(Files.readAllBytes(new File(out, "app/src/main/java/com/zx/autoauth/LoginActivity.java").toPath()), StandardCharsets.UTF_8);
        assertTrue("Expected auto-wired ZxUiHelper.login", loginJava.contains("ZxUiHelper.login("));
        assertTrue("Expected auto-saved session", loginJava.contains("saveUserSession("));
        assertTrue("Expected auto-route to HomeActivity", loginJava.contains("HomeActivity.class"));
        compileProjectWithEcj(out, p, "Auto-wired LoginActivity -> HomeActivity");
    }

    @Test
    public void allNewSelfContainedSnippetsCompileWithEcj461() throws Throwable {
        assertEquals(40, com.zxruntime.ZxSnippetCatalog.all().size());
        ZxProject p = new ZxProject();
        p.id = "903";
        p.appName = "Snippets Test";
        p.packageName = "com.zx.snipok";
        p.backend.type = com.zxdesigner.model.ZxBackendSpec.TYPE_FIREBASE;
        p.backend.firebaseAuth = true;
        p.backend.adsEnabled = true;
        p.backend.adsProvider = com.zxdesigner.model.ZxBackendSpec.ADS_ADMOB;
        p.activities = ActivityTemplates.createDefaultProjectActivities();
        ZxActivitySpec home = p.activities.get(3);
        ZxEventLogic ev = home.getOrCreateEvent("onCreate", "onCreate");
        for (com.zxruntime.ZxSnippetEntry s : com.zxruntime.ZxSnippetCatalog.all()) {
            if ("Firebase Login Logic".equals(s.title) || "Firebase Sign Up Logic".equals(s.title)
                    || "Firebase Reset Password".equals(s.title) || "Parse JSON Field".equals(s.title)
                    || "Attach Ads Banner".equals(s.title) || "Show Interstitial Ad".equals(s.title)
                    || "Show Rewarded Ad".equals(s.title)) {
                ev.blocks.add(new ZxLogicBlock("ADD_SOURCE_DIRECTLY", "Core", "#00FF87", "{\n" + s.code + "\n}", ""));
            }
        }
        File out = Files.createTempDirectory("zx_snips_ecj").toFile();
        ProjectCodeGenerator.generateProject(null, p, out);
        compileProjectWithEcj(out, p, "all fixed self-contained snippets");
    }
}
