import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun resolveProp(key: String, default: String): String =
    (project.findProperty(key) as? String)
        ?: localProps.getProperty(key)
        ?: System.getenv(key)
        ?: default

val appVersionCode = resolveProp("versionCode", "1").toIntOrNull() ?: 1
val appVersionName = resolveProp("versionName", "0.1.0")
val githubRepo = resolveProp("MULTICA_GITHUB_REPO", "susuyan/multica")

val releaseKeystorePath = resolveProp("ANDROID_KEYSTORE_PATH", "")
val releaseKeystoreFile = releaseKeystorePath.takeIf { it.isNotBlank() }?.let { file(it) }
val hasReleaseSigning = releaseKeystoreFile?.exists() == true &&
    resolveProp("ANDROID_KEYSTORE_PASSWORD", "").isNotBlank() &&
    resolveProp("ANDROID_KEY_ALIAS", "").isNotBlank() &&
    resolveProp("ANDROID_KEY_PASSWORD", "").isNotBlank()

android {
    namespace = "ai.multica.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.multica.android"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = resolveProp("ANDROID_KEYSTORE_PASSWORD", "")
                keyAlias = resolveProp("ANDROID_KEY_ALIAS", "")
                keyPassword = resolveProp("ANDROID_KEY_PASSWORD", "")
            }
        }
    }

    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            resValue("string", "app_name", "Multica Dev")
            buildConfigField("String", "API_URL", "\"${resolveProp("MULTICA_API_URL_DEV", "http://10.0.2.2:8080")}\"")
            buildConfigField("String", "WEB_URL", "\"${resolveProp("MULTICA_WEB_URL_DEV", "http://10.0.2.2:3000")}\"")
        }
        create("staging") {
            dimension = "env"
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
            resValue("string", "app_name", "Multica Staging")
            buildConfigField("String", "API_URL", "\"${resolveProp("MULTICA_API_URL_STAGING", "https://multica-api.copilothub.ai")}\"")
            buildConfigField("String", "WEB_URL", "\"${resolveProp("MULTICA_WEB_URL_STAGING", "https://multica-app.copilothub.ai")}\"")
        }
        create("prod") {
            dimension = "env"
            resValue("string", "app_name", "Multica")
            buildConfigField("String", "API_URL", "\"${resolveProp("MULTICA_API_URL_PROD", "https://api.multica.ai")}\"")
            buildConfigField("String", "WEB_URL", "\"${resolveProp("MULTICA_WEB_URL_PROD", "https://multica.ai")}\"")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    implementation(libs.coil.compose)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
