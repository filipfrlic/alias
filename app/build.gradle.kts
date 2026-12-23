import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing is read from ~/.gradle/gradle.properties (never committed):
// ALIAS_STORE_FILE, ALIAS_STORE_PASSWORD, ALIAS_KEY_ALIAS, ALIAS_KEY_PASSWORD
val releaseStoreFile: String? = providers.gradleProperty("ALIAS_STORE_FILE").orNull
val hasReleaseKeystore = releaseStoreFile != null && file(releaseStoreFile).exists()

// The fallback to the debug key below keeps a release build working locally, but it is silent, and
// an AAB signed with the debug key is rejected by Play only after it has been uploaded. Say so at
// configuration time instead of leaving it to be discovered in the Play Console.
if (!hasReleaseKeystore) {
    logger.warn(
        "ALIAS_STORE_FILE not set or missing: release builds will be signed with the DEBUG key " +
            "and cannot be uploaded to Play.",
    )
}

android {
    namespace = "com.filipfrlic.alias"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.filipfrlic.alias"
        minSdk = 24
        targetSdk = 36
        versionCode = providers.gradleProperty("ALIAS_VERSION_CODE").get().toInt()
        versionName = "2.2.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    androidResources {
        // Keep in step with res/xml/locales_config.xml (per-app language on Android 13+).
        localeFilters += listOf("en", "hr", "sr", "sl")
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = providers.gradleProperty("ALIAS_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("ALIAS_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("ALIAS_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.animation)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.review.ktx)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.datastore.preferences.core)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
