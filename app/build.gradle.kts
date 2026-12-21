import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from keystore.properties in the project folder (git-ignored), or from
// environment variables. Without either, release builds are unsigned. Keys are never committed.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.isFile) file.inputStream().use(::load)
}

fun signingValue(property: String, environment: String): String? =
    keystoreProperties.getProperty(property)?.takeIf(String::isNotBlank)
        ?: providers.environmentVariable(environment).orNull?.takeIf(String::isNotBlank)

val releaseStoreFile = signingValue("storeFile", "TVCONTROL_KEYSTORE_FILE")
// A password can also be read from a file (storePasswordFile / keyPasswordFile), so that
// keystore.properties only points at the passphrase instead of holding a copy of it.
fun passwordValue(property: String, environment: String): String? =
    signingValue(property, environment)
        ?: keystoreProperties.getProperty("${property}File")?.takeIf(String::isNotBlank)
            ?.let { rootProject.file(it) }?.takeIf { it.isFile }?.readText()?.trim()?.takeIf(String::isNotEmpty)

val releaseStorePassword = passwordValue("storePassword", "TVCONTROL_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "TVCONTROL_KEY_ALIAS")
val releaseKeyPassword = passwordValue("keyPassword", "TVCONTROL_KEY_PASSWORD")
val hasReleaseSigning = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { it != null }

android {
    namespace = "app.juropolis.tvcontrol"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.juropolis.tvcontrol"
        minSdk = 26
        targetSdk = 36
        versionCode = 4005000
        versionName = "4.5.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Installs next to the Google Play version, so testing never replaces it.
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            // Debug builds can't buy through Google Play, so they use a fake store for the support purchase.
            buildConfigField("boolean", "FAKE_BILLING", "true")
        }
        release {
            buildConfigField("boolean", "FAKE_BILLING", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    implementation("com.android.billingclient:billing:9.1.0")
    // Billing brings in androidx.fragment 1.1.0 through play-services-basement, which Google Play
    // reports as outdated. The app doesn't use fragments itself; this only lifts that version.
    implementation("androidx.fragment:fragment:1.9.1")
    implementation("com.caverock:androidsvg-aar:1.4")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    // Android's org.json is a stub in JVM tests.
    testImplementation("org.json:json:20250517")

    debugImplementation("androidx.compose.ui:ui-tooling")
}

