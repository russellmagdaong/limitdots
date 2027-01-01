import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.agenttracker"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.agenttracker"
        minSdk = 33
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
    }

    // `-Plimitdots.signing=<file>` signs the release build. The file (storeFile, storePassword, keyAlias,
    // keyPassword) and the key stay outside the repo; without it the release build is unsigned.
    val signing = providers.gradleProperty("limitdots.signing").orNull?.let { path ->
        val p = Properties().apply { File(path).inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = File(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig = signing
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
        unitTests.all { test ->
            // `-Pwidget.dump=<dir>` writes widget preview PNGs (WidgetPreviewDump).
            providers.gradleProperty("widget.dump").orNull?.let { test.systemProperty("widget.dump", it) }
            // Robolectric's native graphics loader breaks on a user folder with spaces
            // ("C:\Users\First Last"); give it the 8.3 short form of the Maven cache instead.
            val m2 = File(System.getProperty("user.home"), ".m2/repository")
            if (System.getProperty("os.name").startsWith("Windows") && m2.path.contains(' ')) {
                val short = providers.exec {
                    commandLine("cmd", "/c", "for %I in (\"${m2.path}\") do @echo %~sI")
                }.standardOutput.asText.get().trim()
                if (short.isNotEmpty()) test.systemProperty("maven.repo.local", short)
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.glance.appwidget)
    implementation(libs.work.runtime.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
