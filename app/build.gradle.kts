plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
    id("io.github.takahirom.roborazzi")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jlleitschuh.gradle.ktlint")
    id("io.gitlab.arturbosch.detekt")
}

// Zana Cloud base URL: production by default, overridable with -PzanaCloudUrl=... or
// zanaCloudUrl in ~/.gradle/gradle.properties (debug builds may also override it at run time later, D5).
val zanaCloudUrl = (project.findProperty("zanaCloudUrl") as String?)?.takeIf { it.isNotBlank() }
    ?: "https://cloud.kora.mradiafrica.com"

android {
    namespace = "com.kora.mobile"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kora.mobile"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "DEFAULT_SERVER_URL", "\"${project.findProperty("koraDefaultServerUrl") ?: "https://api.kora.mradiafrica.com"}\"")
        buildConfigField("String", "CLOUD_BASE_URL", "\"$zanaCloudUrl\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

ktlint {
    version.set("1.3.1")
    android.set(true)
    baseline.set(file("$rootDir/config/ktlint/baseline.xml"))
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom("$rootDir/config/detekt/detekt.yml")
    baseline = file("$rootDir/config/detekt/baseline.xml")
}

// Zana source rules that detekt 1.23 cannot express (no regex rule). Files listed in
// config/detekt/zana-rules-baseline.txt predate the rules; the list only shrinks, new files must be clean.
//   1. outside design/theme: no Color(0x...), no `.sp`, no literal `.dp` outside {0,1,2,4,8,12,16,24,32,44,48,64}
//   2. under feature/ and domain/: no vertical words in identifiers or string literals
abstract class ZanaSourceRules : DefaultTask() {
    @get:InputDirectory
    abstract val sourceRoot: DirectoryProperty

    @get:InputFile
    abstract val baselineFile: RegularFileProperty

    @TaskAction
    fun check() {
        val root = sourceRoot.get().asFile
        val baseline = baselineFile.get().asFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val allowedDp = setOf("0", "1", "2", "4", "8", "12", "16", "24", "32", "44", "48", "64")
        val colorLiteral = Regex("""\bColor\(\s*0[xX]""")
        val spUse = Regex("""[\w)]\.sp\b""")
        val dpLiteral = Regex("""(?<![\w.])(\d+(?:\.\d+)?)\.dp\b""")
        val word = Regex("""[A-Za-z][A-Za-z0-9]*""")
        val forbiddenWords = setOf("product", "products", "selling", "kes", "mpesa", "pos")
        val problems = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val rel = file.relativeTo(root).invariantSeparatorsPath
            if (rel in baseline) return@forEach
            val themed = rel.startsWith("design/theme/")
            val verticalScope = rel.startsWith("feature/") || rel.startsWith("domain/")
            file.readLines().forEachIndexed { i, raw ->
                val line = raw.substringBefore("//")
                val where = "$rel:${i + 1}"
                if (!themed && !line.trimStart().startsWith("import ")) {
                    if (colorLiteral.containsMatchIn(line)) problems += "$where literal Color(0x...) outside design/theme"
                    if (spUse.containsMatchIn(line)) problems += "$where '.sp' outside design/theme"
                    dpLiteral.findAll(line).filter { it.groupValues[1] !in allowedDp }
                        .forEach { problems += "$where literal ${it.value} not in the dp scale" }
                }
                if (verticalScope) {
                    val parts = word.findAll(line).flatMap { m ->
                        m.value.split(Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")).map { it.lowercase() }
                    }.toList()
                    parts.filter { it in forbiddenWords }.distinct()
                        .forEach { problems += "$where vertical word '$it'" }
                    if (parts.zipWithNext().any { it == "price" to "list" }) problems += "$where vertical word 'price_list'"
                }
            }
        }
        if (problems.isNotEmpty()) throw GradleException("Zana source rules failed:\n" + problems.joinToString("\n"))
    }
}

val zanaSourceRules by tasks.registering(ZanaSourceRules::class) {
    sourceRoot.set(layout.projectDirectory.dir("src/main/java/com/kora/mobile"))
    baselineFile.set(rootProject.layout.projectDirectory.file("config/detekt/zana-rules-baseline.txt"))
}
tasks.named("detekt") { dependsOn(zanaSourceRules) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    kapt("androidx.room:room-compiler:2.7.2")

    // Navigation, serialization, lifecycle, preferences (packages 3 and 4).
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.2")

    // Idle lock (G1): BiometricPrompt with the phone lock as fallback.
    implementation("androidx.biometric:biometric:1.1.0")

    // Camera scan (E14): CameraX preview + analysis, ML Kit barcode scanning (bundled model).
    implementation("androidx.camera:camera-core:1.4.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")

    // JVM screenshot tests (docs/redesign/ARCHITECTURE.md, "Screenshot tests").
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.1")
}

android.testOptions.unitTests.isIncludeAndroidResources = true
android.testOptions.unitTests.all {
    it.maxHeapSize = "1536m"
    it.systemProperty("robolectric.graphicsMode", "NATIVE")
    it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
}
