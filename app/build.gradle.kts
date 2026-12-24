import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val releaseSigningFile = rootProject.file("keystore.properties")
val releaseSigning = Properties().apply {
    if (releaseSigningFile.exists()) releaseSigningFile.inputStream().use { load(it) }
}
val releaseSigningComplete = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { !releaseSigning.getProperty(it).isNullOrBlank() } &&
    releaseSigning.getProperty("storeFile")?.let { rootProject.file(it).exists() } == true

val buildChannel: String = providers.exec {
    commandLine("git", "rev-parse", "--abbrev-ref", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "main" } }.orElse("main").get()

val buildCommit: String = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "unknown" } }.orElse("unknown").get()

val buildTime: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

/**
 * Generates Android system strings (app name, etc.) from assets/i18n JSON packs so all
 * copy stays centralized in one place.
 */
abstract class GenerateI18nSystemResources : DefaultTask() {
    @get:InputDirectory
    abstract val i18nDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val output = outputDir.get().asFile
        output.deleteRecursively()

        fun pack(code: String): Map<*, *> =
            JsonSlurper().parse(i18nDir.get().file("$code.json").asFile) as Map<*, *>

        fun androidString(value: Any?): String {
            val text = value?.toString() ?: error("Missing language-pack value")
            return buildString {
                append('"')
                for (c in text) {
                    when (c) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '&' -> append("&amp;")
                        '<' -> append("&lt;")
                        '>' -> append("&gt;")
                        '\n' -> append("\\n")
                        else -> append(c)
                    }
                }
                append('"')
            }
        }

        fun write(folder: String, values: Map<*, *>) {
            val dir = output.resolve(folder)
            dir.mkdirs()
            dir.resolve("strings.xml").writeText(
                buildString {
                    appendLine("<resources>")
                    appendLine("    <string name=\"app_name\">${androidString(values["app.name"])}</string>")
                    appendLine("</resources>")
                },
                Charsets.UTF_8,
            )
        }

        val packs = i18nDir.get().asFile
            .listFiles { file -> file.isFile && file.extension == "json" }
            ?.sortedBy { it.name }
            .orEmpty()
        check(packs.isNotEmpty()) { "No language packs found in ${i18nDir.get().asFile}" }

        for (file in packs) {
            val code = file.nameWithoutExtension
            val values = pack(code)
            val folders = when (code) {
                "zh-CN" -> listOf("values", "values-zh", "values-zh-rCN")
                "en" -> listOf("values-en")
                else -> listOf("values-${code.substringBefore('-').lowercase()}")
            }
            for (folder in folders) write(folder, values)
        }
    }
}

val generateI18nSystemResources = tasks.register<GenerateI18nSystemResources>("generateI18nSystemResources") {
    i18nDir.set(layout.projectDirectory.dir("src/main/assets/i18n"))
    outputDir.set(layout.buildDirectory.dir("generated/i18nRes"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(generateI18nSystemResources) { it.outputDir }
    }
}

android {
    namespace = "com.kelsuita.starroad"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.kelsuita.starroad"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BUILD_CHANNEL", "\"$buildChannel\"")
        buildConfigField("String", "BUILD_COMMIT", "\"$buildCommit\"")
        buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    androidResources {
        noCompress += listOf("onnx", "bin")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    signingConfigs {
        if (releaseSigningComplete) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Never fall back to debug signing when keystore.properties is missing/incomplete.
            if (releaseSigningComplete) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

tasks.matching { it.name.startsWith("assemble") && it.name.endsWith("Release") }.configureEach {
    doFirst {
        if (!releaseSigningComplete) {
            logger.warn("WARNING: keystore.properties is missing or incomplete. Release APK will be UNSIGNED and MUST NOT be distributed.")
        }
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("net.lingala.zip4j:zip4j:2.12.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.2")

    implementation("androidx.compose.foundation:foundation:1.13.1")
    implementation("androidx.compose.ui:ui:1.13.1")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.1")

    // AndroidX View & Material 3 (used by ported Xiaoxing XML screens & overlay widget)
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.viewpager2:viewpager2:1.0.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")

    // Miuix 0.9.5-rc06
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-nav:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass:0.9.5-rc06")

    // COUI 2.3.0 (used for CalendarPicker & TimePicker in DateTimePickerSheet)
    implementation("io.github.suqi8.coui.kmp:coui-ui:2.3.0")

    // MPAndroidChart (PieChart & LineChart in ChartPage)
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")

    // ONNX Runtime Android (local BGE-small-zh-v1.5 vector classification)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.19.2")

    // Liquid glass & smooth squircle shapes
    implementation("io.github.kyant0:backdrop:2.0.2")
    implementation("io.github.kyant0:shapes:1.2.1")

    // Room 2.8.5
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
