package com.zxdesigner.codegen;

import com.zxdesigner.model.ZxActionSpec;
import com.zxdesigner.model.ZxActivitySpec;
import com.zxdesigner.model.ZxBackendSpec;
import com.zxdesigner.model.ZxProject;
import com.zxdesigner.model.ZxThemeSpec;
import com.zxdesigner.model.ZxWidgetSpec;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Generates a complete Kotlin + Jetpack Compose + Material 3 Android project
 * from any ZxProject schema, ready for Android Studio or GitHub Actions CI APK builds.
 */
public final class ComposeCodeGenerator {
    private ComposeCodeGenerator() {}

    public static int generate(ZxProject project, List<ZxActivitySpec> active, ZxActivitySpec start, File outRoot) throws Exception {
        String pkg = ProjectCodeGenerator.sanitizePackage(project.packageName);
        String pkgPath = pkg.replace('.', '/');

        File appDir = new File(outRoot, "app");
        File mainDir = new File(appDir, "src/main");
        File ktDir = new File(mainDir, "java/" + pkgPath);
        File themeDir = new File(ktDir, "ui/theme");
        File screenDir = new File(ktDir, "ui/screens");
        File resValues = new File(mainDir, "res/values");
        File wfDir = new File(outRoot, ".github/workflows");

        themeDir.mkdirs();
        screenDir.mkdirs();
        resValues.mkdirs();
        wfDir.mkdirs();

        // settings.gradle.kts
        write(new File(outRoot, "settings.gradle.kts"),
                "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n" +
                "dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\n" +
                "rootProject.name = \"" + esc(project.appName) + "\"\ninclude(\":app\")\n");

        // root build.gradle.kts
        write(new File(outRoot, "build.gradle.kts"),
                "plugins {\n" +
                "    id(\"com.android.application\") version \"8.6.1\" apply false\n" +
                "    id(\"org.jetbrains.kotlin.android\") version \"2.4.0\" apply false\n" +
                "    id(\"org.jetbrains.kotlin.plugin.compose\") version \"2.4.0\" apply false\n" +
                "}\n");

        // gradle.properties
        write(new File(outRoot, "gradle.properties"),
                "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\n" +
                "android.useAndroidX=true\n" +
                "kotlin.code.style=official\n");

        ZxBackendSpec backend = project.backend != null ? project.backend : new ZxBackendSpec();
        StringBuilder extraDeps = new StringBuilder();
        if (ZxBackendSpec.TYPE_FIREBASE.equals(backend.type)) {
            extraDeps.append("    implementation(platform(\"com.google.firebase:firebase-bom:33.7.0\"))\n");
            if (backend.firebaseAuth) extraDeps.append("    implementation(\"com.google.firebase:firebase-auth\")\n");
            if (backend.firebaseRealtimeDb) extraDeps.append("    implementation(\"com.google.firebase:firebase-database\")\n");
            if (backend.firebaseFirestore) extraDeps.append("    implementation(\"com.google.firebase:firebase-firestore\")\n");
            if (backend.firebaseStorage) extraDeps.append("    implementation(\"com.google.firebase:firebase-storage\")\n");
            if (backend.firebasePush) extraDeps.append("    implementation(\"com.google.firebase:firebase-messaging\")\n");
        } else if (ZxBackendSpec.TYPE_SUPABASE.equals(backend.type)) {
            extraDeps.append("    implementation(\"com.squareup.okhttp3:okhttp:4.12.0\")\n");
            extraDeps.append("    implementation(\"com.google.code.gson:gson:2.11.0\")\n");
        }
        if (backend.adsEnabled && ZxBackendSpec.ADS_ADMOB.equals(backend.adsProvider)) {
            extraDeps.append("    implementation(\"com.google.android.gms:play-services-ads:25.6.0\")\n");
        }

        // app/build.gradle.kts
        write(new File(appDir, "build.gradle.kts"),
                "plugins {\n" +
                "    id(\"com.android.application\")\n" +
                "    id(\"org.jetbrains.kotlin.android\")\n" +
                "    id(\"org.jetbrains.kotlin.plugin.compose\")\n" +
                "}\n\n" +
                "android {\n" +
                "    namespace = \"" + pkg + "\"\n" +
                "    compileSdk = 35\n" +
                "    defaultConfig {\n" +
                "        applicationId = \"" + pkg + "\"\n" +
                "        minSdk = 24\n" +
                "        targetSdk = 35\n" +
                "        versionCode = " + Math.max(1, project.versionCode) + "\n" +
                "        versionName = \"" + esc(project.versionName) + "\"\n" +
                "    }\n" +
                "    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }\n" +
                "    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }\n" +
                "    buildFeatures { compose = true }\n" +
                "}\n\n" +
                "dependencies {\n" +
                "    implementation(platform(\"androidx.compose:compose-bom:2024.10.01\"))\n" +
                "    implementation(\"androidx.activity:activity-compose:1.9.3\")\n" +
                "    implementation(\"androidx.compose.material3:material3\")\n" +
                "    implementation(\"androidx.compose.ui:ui\")\n" +
                "    implementation(\"androidx.compose.ui:ui-tooling-preview\")\n" +
                "    implementation(\"androidx.navigation:navigation-compose:2.8.4\")\n" +
                extraDeps +
                "}\n");

        // AndroidManifest.xml
        StringBuilder permXml = new StringBuilder();
        for (String perm : project.permissions) {
            permXml.append("    <uses-permission android:name=\"").append(perm).append("\" />\n");
        }
        String adsMetaData = backend.adsEnabled && ZxBackendSpec.ADS_ADMOB.equals(backend.adsProvider)
                ? "        <meta-data android:name=\"com.google.android.gms.ads.APPLICATION_ID\" android:value=\""
                    + (backend.adsTestMode ? "ca-app-pub-3940256099942544~3347511713" : escapeXml(backend.admobAppId))
                    + "\" />\n"
                : "";
        write(new File(mainDir, "AndroidManifest.xml"),
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
                "    package=\"" + pkg + "\">\n" +
                permXml +
                "    <application android:label=\"@string/app_name\" android:theme=\"@android:style/Theme.Material.NoActionBar\">\n" +
                adsMetaData +
                "        <activity android:name=\".MainActivity\" android:exported=\"true\">\n" +
                "            <intent-filter>\n" +
                "                <action android:name=\"android.intent.action.MAIN\" />\n" +
                "                <category android:name=\"android.intent.category.LAUNCHER\" />\n" +
                "            </intent-filter>\n" +
                "        </activity>\n" +
                "    </application>\n" +
                "</manifest>\n");

        write(new File(resValues, "strings.xml"),
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n" +
                "    <string name=\"app_name\">" + project.appName.replace("&", "&amp;").replace("<", "&lt;") + "</string>\n" +
                "</resources>\n");

        // Theme.kt
        ZxThemeSpec t = project.globalTheme;
        write(new File(themeDir, "ZxTheme.kt"),
                "package " + pkg + ".ui.theme\n\n" +
                "import androidx.compose.material3.MaterialTheme\n" +
                "import androidx.compose.material3.darkColorScheme\n" +
                "import androidx.compose.runtime.Composable\n" +
                "import androidx.compose.ui.graphics.Color\n\n" +
                "private val ZxColors = darkColorScheme(\n" +
                "    primary = Color(" + colorLit(t.primaryColor, "0xFF00FF87") + "),\n" +
                "    secondary = Color(" + colorLit(t.accentColor, "0xFF00E5FF") + "),\n" +
                "    background = Color(" + colorLit(t.backgroundColor, "0xFF060608") + "),\n" +
                "    surface = Color(" + colorLit(t.cardColor, "0xFF13161B") + "),\n" +
                "    onBackground = Color(" + colorLit(t.textColor, "0xFFF5F7FA") + "),\n" +
                "    onSurface = Color(" + colorLit(t.textColor, "0xFFF5F7FA") + ")\n" +
                ")\n\n" +
                "@Composable\nfun ZxTheme(content: @Composable () -> Unit) {\n" +
                "    MaterialTheme(colorScheme = ZxColors, content = content)\n" +
                "}\n");

        // MainActivity.kt with NavHost
        String startRoute = start != null ? routeOf(start.name) : "home";
        StringBuilder imports = new StringBuilder();
        StringBuilder routes = new StringBuilder();
        int widgetTotal = 0;

        for (ZxActivitySpec act : active) {
            String cls = ProjectCodeGenerator.sanitizeClassName(act.name);
            String fn = cls + "Screen";
            String route = routeOf(act.name);
            imports.append("import ").append(pkg).append(".ui.screens.").append(fn).append("\n");
            routes.append("            composable(\"").append(route).append("\") { ")
                  .append(fn).append("(onNavigate = { target -> navController.navigate(target) }, onBack = { navController.popBackStack() }) }\n");

            write(new File(screenDir, fn + ".kt"), buildComposeScreen(pkg, fn, act, project));
            widgetTotal += act.widgets != null ? act.widgets.size() : 0;
        }

        boolean composeAds = backend.adsEnabled && ZxBackendSpec.ADS_ADMOB.equals(backend.adsProvider);
        if (composeAds) {
            imports.append("import androidx.compose.foundation.layout.Box\n")
                    .append("import androidx.compose.foundation.layout.fillMaxSize\n")
                    .append("import androidx.compose.foundation.layout.fillMaxWidth\n")
                    .append("import androidx.compose.foundation.layout.padding\n")
                    .append("import androidx.compose.foundation.layout.wrapContentHeight\n")
                    .append("import androidx.compose.ui.Alignment\n")
                    .append("import androidx.compose.ui.Modifier\n")
                    .append("import androidx.compose.ui.unit.dp\n")
                    .append("import androidx.compose.ui.viewinterop.AndroidView\n");
        }

        String navContent;
        if (composeAds) {
            navContent = "                Box(modifier = Modifier.fillMaxSize()) {\n" +
                    "                    NavHost(navController = navController, startDestination = \"" + startRoute + "\", modifier = Modifier.fillMaxSize().padding(bottom = 56.dp)) {\n" +
                    routes +
                    "                    }\n" +
                    "                    AndroidView(factory = { context -> ZxAdsHelper.createBannerView(context) }, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().wrapContentHeight())\n" +
                    "                }\n";
        } else {
            navContent = "                NavHost(navController = navController, startDestination = \"" + startRoute + "\") {\n" + routes + "                }\n";
        }

        write(new File(ktDir, "MainActivity.kt"),
                "package " + pkg + "\n\n" +
                "import android.os.Bundle\n" +
                "import androidx.activity.ComponentActivity\n" +
                "import androidx.activity.compose.setContent\n" +
                "import androidx.activity.enableEdgeToEdge\n" +
                "import androidx.navigation.compose.NavHost\n" +
                "import androidx.navigation.compose.composable\n" +
                "import androidx.navigation.compose.rememberNavController\n" +
                "import " + pkg + ".ui.theme.ZxTheme\n" +
                imports + "\n" +
                "class MainActivity : ComponentActivity() {\n" +
                "    override fun onCreate(savedInstanceState: Bundle?) {\n" +
                "        super.onCreate(savedInstanceState)\n" +
                (composeAds ? "        ZxAdsHelper.init(this)\n" : "") +
                "        enableEdgeToEdge()\n" +
                "        setContent {\n" +
                "            ZxTheme {\n" +
                "                val navController = rememberNavController()\n" +
                navContent +
                "            }\n" +
                "        }\n" +
                "    }\n" +
                "}\n");

        return widgetTotal;
    }

    private static String buildComposeScreen(String pkg, String fn, ZxActivitySpec act, ZxProject project) {
        StringBuilder sb = new StringBuilder();
        sb.append("package ").append(pkg).append(".ui.screens\n\n");
        sb.append("import androidx.compose.foundation.layout.*\n");
        sb.append("import androidx.compose.foundation.rememberScrollState\n");
        sb.append("import androidx.compose.foundation.verticalScroll\n");
        sb.append("import androidx.compose.foundation.clickable\n");
        sb.append("import androidx.compose.material3.*\n");
        sb.append("import androidx.compose.runtime.*\n");
        sb.append("import androidx.compose.ui.Modifier\n");
        sb.append("import androidx.compose.ui.Alignment\n");
        sb.append("import androidx.compose.ui.text.font.FontWeight\n");
        sb.append("import androidx.compose.ui.unit.dp\n\n");
        sb.append("@Composable\n");
        sb.append("fun ").append(fn).append("(onNavigate: (String) -> Unit, onBack: () -> Unit) {\n");
        sb.append("    Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {\n");
        sb.append("    var drawerOpen by remember { mutableStateOf(false) }\n");
        sb.append("        Column(\n");
        sb.append("            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),\n");
        sb.append("            verticalArrangement = Arrangement.spacedBy(12.dp)\n");
        sb.append("        ) {\n");

        for (int i = 0; i < act.widgets.size(); i++) {
            ZxWidgetSpec w = act.widgets.get(i);
            String clickCode = buildClickCode(w.action, project);
            if (w.type.contains("BUTTON")) {
                sb.append("            Button(onClick = { ").append(clickCode).append(" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {\n");
                sb.append("                Text(\"").append(esc(w.prop("text", w.label))).append("\", fontWeight = FontWeight.Bold)\n");
                sb.append("            }\n");
            } else if ("INPUT".equals(w.type)) {
                sb.append("            var input").append(i).append(" by remember { mutableStateOf(\"\") }\n");
                sb.append("            OutlinedTextField(value = input").append(i).append(", onValueChange = { input").append(i)
                  .append(" = it }, label = { Text(\"").append(esc(w.prop("hint", "Input"))).append("\") }, modifier = Modifier.fillMaxWidth())\n");
            } else if ("SWITCH".equals(w.type)) {
                sb.append("            var checked").append(i).append(" by remember { mutableStateOf(").append("true".equalsIgnoreCase(w.prop("checked", "true"))).append(") }\n");
                sb.append("            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {\n");
                sb.append("                Text(\"").append(esc(w.prop("text", w.label))).append("\")\n");
                sb.append("                Switch(checked = checked").append(i).append(", onCheckedChange = { checked").append(i).append(" = it })\n");
                sb.append("            }\n");
            } else if ("CHECKBOX".equals(w.type)) {
                sb.append("            var checkedCb").append(i).append(" by remember { mutableStateOf(").append("true".equalsIgnoreCase(w.prop("checked", "false"))).append(") }\n");
                sb.append("            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {\n");
                sb.append("                Text(\"").append(esc(w.prop("text", w.label))).append("\")\n");
                sb.append("                Checkbox(checked = checkedCb").append(i).append(", onCheckedChange = { checkedCb").append(i).append(" = it })\n");
                sb.append("            }\n");
            } else if ("RADIO".equals(w.type)) {
                sb.append("            var radio").append(i).append(" by remember { mutableStateOf(").append("true".equalsIgnoreCase(w.prop("checked", "false"))).append(") }\n");
                sb.append("            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {\n");
                sb.append("                Text(\"").append(esc(w.prop("text", w.label))).append("\")\n");
                sb.append("                RadioButton(selected = radio").append(i).append(", onClick = { radio").append(i).append(" = !radio").append(i).append(" })\n");
                sb.append("            }\n");
            } else if ("PROGRESS".equals(w.type)) {
                sb.append("            LinearProgressIndicator(progress = { ").append(safeFloatStr(w.prop("progress", "65"), 65)).append("f / 100f }, modifier = Modifier.fillMaxWidth())\n");
            } else if ("SEEKBAR".equals(w.type)) {
                sb.append("            var seek").append(i).append(" by remember { mutableStateOf(").append(safeFloatStr(w.prop("progress", "50"), 50)).append("f) }\n");
                sb.append("            Slider(value = seek").append(i).append(", onValueChange = { seek").append(i).append(" = it }, valueRange = 0f..100f)\n");
            } else if ("RATING".equals(w.type)) {
                sb.append("            Text(\"").append(esc(w.prop("rating", "4"))).append(" / 5 stars\", style = MaterialTheme.typography.bodyMedium)\n");
            } else if ("IMAGE".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth().height(160.dp)) { Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(\"Image\") } }\n");
            } else if ("ICON".equals(w.type)) {
                sb.append("            Text(\"").append(esc(w.prop("iconName", "★"))).append("\", style = MaterialTheme.typography.headlineMedium)\n");
            } else if ("CUSTOM_NAV".equals(w.type)) {
                sb.append("            NavigationBar {\n");
                String[] navItems = w.prop("items", "Home,Search,Saved,Profile").split(",");
                for (int ni = 0; ni < navItems.length; ni++) {
                    sb.append("                NavigationBarItem(selected = ").append(ni == 0).append(", onClick = { ").append(ni == 0 ? "" : "onNavigate(\"" + routeOf(navItems[ni].trim()) + "\")").append(" }, icon = { Text(\"").append(esc(navItems[ni].trim())).append("\") }, label = { Text(\"").append(esc(navItems[ni].trim())).append("\") })\n");
                }
                sb.append("            }\n");
            } else if ("HEADER".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {\n");
                sb.append("                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {\n");
                if ("true".equalsIgnoreCase(w.prop("showMenu", "true"))) {
                    sb.append("                    IconButton(onClick = { ").append(clickCode.isEmpty() ? "drawerOpen = !drawerOpen" : clickCode).append(" }) { Text(\"☰\", style = MaterialTheme.typography.headlineSmall) }\n");
                }
                sb.append("                    Column {\n");
                sb.append("                        Text(\"").append(esc(w.prop("title", w.label))).append("\", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)\n");
                String hsub = w.prop("subtitle", "");
                if (!hsub.isEmpty()) {
                    sb.append("                        Text(\"").append(esc(hsub)).append("\", style = MaterialTheme.typography.bodySmall)\n");
                }
                sb.append("                    }\n");
                sb.append("                }\n            }\n");
                sb.append("            if (drawerOpen) {\n");
                sb.append("                Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {\n");
                sb.append("                        Text(\"Menu\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                for (String mi : menuItemNames(project)) {
                    sb.append("                        TextButton(onClick = { onNavigate(\"").append(routeOf(mi)).append("\"); drawerOpen = false }) { Text(\"").append(esc(mi)).append("\") }\n");
                }
                sb.append("                    }\n                }\n            }\n");
            } else if ("MENU_DRAWER".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {\n");
                sb.append("                    Text(\"").append(esc(w.prop("title", "Menu"))).append("\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                String[] mItems = w.prop("items", "Home,Profile,Settings,About").split(",");
                for (String mi : mItems) {
                    String label = mi.trim();
                    if (label.isEmpty()) continue;
                    sb.append("                    TextButton(onClick = { onNavigate(\"").append(routeOf(label)).append("\") }) { Text(\"").append(esc(label)).append("\") }\n");
                }
                sb.append("                }\n            }\n");
            } else if ("BOTTOM_NAV".equals(w.type)) {
                sb.append("            NavigationBar {\n");
                String[] navItems = w.prop("items", "Home,Search,Saved,Profile").split(",");
                for (int ni = 0; ni < navItems.length; ni++) {
                    String label = navItems[ni].trim();
                    if (label.isEmpty()) continue;
                    sb.append("                NavigationBarItem(selected = ").append(ni == 0).append(", onClick = { onNavigate(\"").append(routeOf(label)).append("\") }, icon = { Text(\"").append(esc(label)).append("\") }, label = { Text(\"").append(esc(label)).append("\") })\n");
                }
                sb.append("            }\n");
            } else if ("TABS".equals(w.type)) {
                sb.append("            var tabIndex").append(i).append(" by remember { mutableStateOf(0) }\n");
                sb.append("            val tabNames").append(i).append(" = listOf(");
                String[] tItems = w.prop("items", "Overview,Details,Reviews").split(",");
                boolean firstTab = true;
                for (String ti : tItems) {
                    if (ti.trim().isEmpty()) continue;
                    if (!firstTab) sb.append(", ");
                    firstTab = false;
                    sb.append("\"").append(esc(ti.trim())).append("\"");
                }
                sb.append(")\n");
                sb.append("            Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                Column(modifier = Modifier.padding(12.dp)) {\n");
                sb.append("                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {\n");
                for (int ti = 0; ti < tItems.length; ti++) {
                    String label = tItems[ti].trim();
                    if (label.isEmpty()) continue;
                    sb.append("                        FilterChip(selected = tabIndex").append(i).append(" == ").append(ti).append(", onClick = { tabIndex").append(i).append(" = ").append(ti).append(" }, label = { Text(\"").append(esc(label)).append("\") })\n");
                }
                sb.append("                    }\n");
                sb.append("                    Spacer(modifier = Modifier.height(8.dp))\n");
                sb.append("                    Text(if (tabNames").append(i).append(".isNotEmpty()) tabNames").append(i).append("[tabIndex").append(i).append("] + \" — ").append(esc(w.prop("content", ""))).append("\" else \"\", style = MaterialTheme.typography.bodyMedium)\n");
                sb.append("                }\n            }\n");
            } else if ("SEARCH_BAR".equals(w.type)) {
                sb.append("            var search").append(i).append(" by remember { mutableStateOf(\"\") }\n");
                sb.append("            OutlinedTextField(value = search").append(i).append(", onValueChange = { search").append(i).append(" = it }, label = { Text(\"").append(esc(w.prop("hint", "Search..."))).append("\") }, modifier = Modifier.fillMaxWidth(), singleLine = true)\n");
                sb.append("            Text(if (search").append(i).append(".isEmpty()) \"").append(esc(w.prop("targetText", "Type to filter"))).append("\" else \"Searching for: \" + search").append(i).append(", style = MaterialTheme.typography.bodySmall)\n");
            } else if ("CAROUSEL".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth(), onClick = { ").append(clickCode).append(" }) {\n");
                sb.append("                Column(modifier = Modifier.padding(16.dp)) {\n");
                String cTitle = w.prop("title", "");
                if (!cTitle.isEmpty()) {
                    sb.append("                    Text(\"").append(esc(cTitle)).append("\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                }
                String[] cItems = w.prop("items", "Sale 50% OFF,New Arrivals,Best Sellers").split(",");
                for (String ci : cItems) {
                    String label = ci.trim();
                    if (label.isEmpty()) continue;
                    sb.append("                    Text(\"• ").append(esc(label)).append("\", style = MaterialTheme.typography.bodyMedium)\n");
                }
                sb.append("                }\n            }\n");
            } else if ("LIST_VIEW".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                Column(modifier = Modifier.padding(12.dp)) {\n");
                String lTitle = w.prop("title", "");
                if (!lTitle.isEmpty()) {
                    sb.append("                    Text(\"").append(esc(lTitle)).append("\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                    sb.append("                    Spacer(modifier = Modifier.height(6.dp))\n");
                }
                String[] lItems = w.prop("items", "Item One,Item Two,Item Three").split(",");
                for (String li : lItems) {
                    String label = li.trim();
                    if (label.isEmpty()) continue;
                    sb.append("                    ListItem(headlineContent = { Text(\"").append(esc(label)).append("\") }, modifier = Modifier.clickable { onNavigate(\"").append(routeOf(label)).append("\") })\n");
                    sb.append("                    HorizontalDivider()\n");
                }
                sb.append("                }\n            }\n");
            } else if ("GRID_VIEW".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                Column(modifier = Modifier.padding(12.dp)) {\n");
                String gTitle = w.prop("title", "");
                if (!gTitle.isEmpty()) {
                    sb.append("                    Text(\"").append(esc(gTitle)).append("\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                    sb.append("                    Spacer(modifier = Modifier.height(6.dp))\n");
                }
                String[] gItems = w.prop("items", "Food,Travel,Music,Sports,Tech,Health").split(",");
                int gCols = 3;
                try { gCols = Math.max(1, Math.min(4, Integer.parseInt(w.prop("columns", "3").trim()))); } catch (Exception ignored) {}
                for (int gr = 0; gr * gCols < gItems.length; gr++) {
                    sb.append("                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {\n");
                    for (int gc = 0; gc < gCols; gc++) {
                        int gi = gr * gCols + gc;
                        if (gi >= gItems.length) break;
                        String label = gItems[gi].trim();
                        sb.append("                        AssistChip(onClick = { onNavigate(\"").append(routeOf(label)).append("\") }, label = { Text(\"").append(esc(label)).append("\") }, modifier = Modifier.weight(1f))\n");
                    }
                    sb.append("                    }\n");
                    sb.append("                    Spacer(modifier = Modifier.height(8.dp))\n");
                }
                sb.append("                }\n            }\n");
            } else if ("FORM".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {\n");
                sb.append("                    Text(\"").append(esc(w.prop("title", "Form"))).append("\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                String[] fFields = w.prop("fields", "Name|TEXT,Email|EMAIL").split(",");
                for (int fi = 0; fi < fFields.length; fi++) {
                    String[] parts = fFields[fi].split("\\|");
                    String flabel = parts[0].trim();
                    if (flabel.isEmpty()) continue;
                    sb.append("                    var formField").append(i).append("_").append(fi).append(" by remember { mutableStateOf(\"\") }\n");
                    sb.append("                    var formError").append(i).append("_").append(fi).append(" by remember { mutableStateOf<String?>(null) }\n");
                    sb.append("                    OutlinedTextField(value = formField").append(i).append("_").append(fi).append(", onValueChange = { formField").append(i).append("_").append(fi).append(" = it; formError").append(i).append("_").append(fi).append(" = null }, label = { Text(\"").append(esc(flabel)).append("\") }, isError = formError").append(i).append("_").append(fi).append(" != null, supportingText = { formError").append(i).append("_").append(fi).append("?.let { Text(it) } }, modifier = Modifier.fillMaxWidth())\n");
                }
                sb.append("                    var formDone").append(i).append(" by remember { mutableStateOf(false) }\n");
                sb.append("                    Button(onClick = {\n");
                for (int fi = 0; fi < fFields.length; fi++) {
                    String[] parts = fFields[fi].split("\\|");
                    String flabel = parts[0].trim();
                    if (flabel.isEmpty()) continue;
                    String ftype = parts.length > 1 ? parts[1].trim().toUpperCase() : "TEXT";
                    sb.append("                        if (formField").append(i).append("_").append(fi).append(".isBlank()) { formError").append(i).append("_").append(fi).append(" = \"").append(esc(flabel)).append(" is required\" }");
                    if ("EMAIL".equals(ftype)) {
                        sb.append(" else if (!formField").append(i).append("_").append(fi).append(".contains(\"@\")) { formError").append(i).append("_").append(fi).append(" = \"Enter a valid email\" }");
                    }
                    sb.append("\n");
                }
                sb.append("                        formDone").append(i).append(" = true\n");
                sb.append("                    }, modifier = Modifier.fillMaxWidth()) { Text(\"").append(esc(w.prop("buttonText", "Submit"))).append("\") }\n");
                sb.append("                    if (formDone").append(i).append(") { Text(\"✓ Form submitted successfully\", color = MaterialTheme.colorScheme.primary) }\n");
                sb.append("                }\n            }\n");
            } else if ("LOGIN_FORM".equals(w.type)) {
                sb.append("            Card(modifier = Modifier.fillMaxWidth()) {\n");
                sb.append("                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {\n");
                sb.append("                    Text(\"").append(esc(w.prop("title", "Welcome Back"))).append("\", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)\n");
                sb.append("                    var loginEmail").append(i).append(" by remember { mutableStateOf(\"\") }\n");
                sb.append("                    var loginPass").append(i).append(" by remember { mutableStateOf(\"\") }\n");
                sb.append("                    var loginError").append(i).append(" by remember { mutableStateOf<String?>(null) }\n");
                sb.append("                    OutlinedTextField(value = loginEmail").append(i).append(", onValueChange = { loginEmail").append(i).append(" = it }, label = { Text(\"Email\") }, modifier = Modifier.fillMaxWidth(), singleLine = true)\n");
                sb.append("                    OutlinedTextField(value = loginPass").append(i).append(", onValueChange = { loginPass").append(i).append(" = it }, label = { Text(\"Password\") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())\n");
                sb.append("                    loginError").append(i).append("?.let { Text(it, color = MaterialTheme.colorScheme.error) }\n");
                sb.append("                    Button(onClick = {\n");
                sb.append("                        loginError").append(i).append(" = when {\n");
                sb.append("                            !loginEmail").append(i).append(".contains(\"@\") -> \"Enter a valid email\"\n");
                sb.append("                            loginPass").append(i).append(".length < 6 -> \"Password must be at least 6 characters\"\n");
                sb.append("                            else -> null\n");
                sb.append("                        }\n");
                if (!clickCode.isEmpty()) {
                    sb.append("                        if (loginError").append(i).append(" == null) { ").append(clickCode).append(" }\n");
                }
                sb.append("                    }, modifier = Modifier.fillMaxWidth()) { Text(\"").append(esc(w.prop("buttonText", "Login"))).append("\") }\n");
                sb.append("                }\n            }\n");
            } else if ("DIVIDER".equals(w.type)) {
                sb.append("            HorizontalDivider()\n");
            } else if ("TEXT".equals(w.type)) {
                sb.append("            Text(\"").append(esc(w.prop("text", w.label))).append("\", style = MaterialTheme.typography.titleMedium)\n");
            } else {
                sb.append("            Card(modifier = Modifier.fillMaxWidth(), onClick = { ").append(clickCode).append(" }) {\n");
                sb.append("                Column(modifier = Modifier.padding(16.dp)) {\n");
                sb.append("                    Text(\"").append(esc(w.prop("title", w.label))).append("\", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)\n");
                String sub = w.prop("subtitle", "");
                if (!sub.isEmpty()) {
                    sb.append("                    Spacer(modifier = Modifier.height(4.dp))\n");
                    sb.append("                    Text(\"").append(esc(sub)).append("\", style = MaterialTheme.typography.bodySmall)\n");
                }
                sb.append("                }\n            }\n");
            }
        }
        sb.append("        }\n    }\n}\n");
        return sb.toString();
    }

    private static java.util.List<String> menuItemNames(ZxProject project) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (project == null || project.activities == null) return out;
        for (ZxActivitySpec a : project.activities) {
            if (!a.enabled || !a.included) continue;
            String n = a.displayTitle != null && !a.displayTitle.trim().isEmpty() ? a.displayTitle.trim() : a.name;
            if (n != null && !n.trim().isEmpty()) out.add(n.trim());
            if (out.size() >= 8) break;
        }
        return out;
    }

    private static String buildClickCode(ZxActionSpec action, ZxProject project) {
        if (action == null || ZxActionSpec.NONE.equals(action.type)) return "";
        if (ZxActionSpec.GO_BACK.equals(action.type)) return "onBack()";
        if (ZxActionSpec.OPEN_ACTIVITY.equals(action.type)) {
            ZxActivitySpec target = project.findActivityById(action.target);
            if (target != null && target.enabled) {
                return "onNavigate(\"" + routeOf(target.name) + "\")";
            }
        }
        return "";
    }

    private static String safeFloatStr(String s, float fb) {
        try { return String.valueOf(Float.parseFloat(s.trim())); } catch (Exception e) { return String.valueOf(fb); }
    }

    private static String routeOf(String name) {
        return name.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
    }

    private static String colorLit(String hex, String fallback) {
        if (hex == null) return fallback;
        String c = hex.trim().replace("#", "");
        if (c.length() == 6) return "0xFF" + c.toUpperCase();
        if (c.length() == 8) return "0x" + c.toUpperCase();
        return fallback;
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static void write(File f, String content) throws Exception {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(content);
        }
    }
}
