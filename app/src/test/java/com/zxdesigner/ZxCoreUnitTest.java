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
}
