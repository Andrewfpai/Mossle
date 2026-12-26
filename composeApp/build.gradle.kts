import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            // Room's generated AppDatabaseConstructor is an expect/actual object (a Beta Kotlin feature).
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }
    // iOS targets (iosArm64, iosSimulatorArm64) get added here once there is a Mac to build them on.
    // Everything in commonMain is already shared with them.

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.play.services.auth)
            implementation(compose.preview)
        }
    }
}

compose.resources {
    packageOfResClass = "com.personal.finance.resources"
    publicResClass = false
}

room {
    // Schema history, so future database changes can migrate the user's data safely.
    schemaDirectory("$projectDir/schemas")
}

// Each commit on main is a new version: versionCode is the number of commits, so every build
// installs as an update over the previous one, and Ottostore can tell which release is newer.
val commitCount: Int = runCatching {
    providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
        .standardOutput.asText.get().trim().toInt()
}.getOrDefault(1)

// Mossle's permanent signing key. Every build must be signed with it, or the phone refuses to
// update and the only way in is uninstalling (which wipes the money data). It is a copy of the
// debug key the first builds were signed with, so copies already installed keep updating, and
// Google sign-in for Drive backup keeps the same fingerprint. The file is the secret: it lives in
// keys/ (not in git) and in the MOSSLE_KEYSTORE_BASE64 secret on GitHub. Keep a backup of it.
val permanentKey = rootProject.file("keys/mossle.jks")

android {
    namespace = "com.personal.finance"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.personal.finance"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = commitCount
        versionName = "0.1.$commitCount"
    }
    signingConfigs {
        create("permanent") {
            storeFile = permanentKey
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        getByName("debug") {
            // Without the key file (a fresh clone) debug builds fall back to this PC's own debug key.
            if (permanentKey.exists()) signingConfig = signingConfigs.getByName("permanent")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("permanent")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    debugImplementation(compose.uiTooling)
    add("kspAndroid", libs.room.compiler)
}
