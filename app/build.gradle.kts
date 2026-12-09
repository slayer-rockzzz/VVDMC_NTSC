import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val releaseStoreFilePath = keystoreProperties.getProperty("storeFile")?.trim().orEmpty()
if (keystorePropertiesFile.exists()) {
    require(releaseStoreFilePath.isNotEmpty() && file(releaseStoreFilePath).exists()) {
        "keystore.properties storeFile not found: '$releaseStoreFilePath'"
    }
    require(!keystoreProperties.getProperty("storePassword").isNullOrBlank()) {
        "keystore.properties storePassword is missing"
    }
    require(!keystoreProperties.getProperty("keyAlias").isNullOrBlank()) {
        "keystore.properties keyAlias is missing"
    }
    require(!keystoreProperties.getProperty("keyPassword").isNullOrBlank()) {
        "keystore.properties keyPassword is missing"
    }
}
val hasReleaseKeystore = keystorePropertiesFile.exists() &&
    releaseStoreFilePath.isNotEmpty() &&
    file(releaseStoreFilePath).exists()

android {
    namespace = "com.uom.vvdmc.ntsc"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.uom.vvdmc.ntsc"
        minSdk = 24
        targetSdk = 37
        // SemVer formula: MAJOR * 10000 + MINOR * 100 + PATCH (e.g. 1.0.0 -> 10000, 1.0.1 -> 10001, 1.1.0 -> 10100)
        versionCode = 10401
        versionName = "1.4.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "role"
    productFlavors {
        create("employee") {
            dimension = "role"
            resValue("string", "app_name", "NTSC Staff")
            buildConfigField("Boolean", "IS_ADMIN_APP", "false")
        }
        create("admin") {
            dimension = "role"
            applicationIdSuffix = ".admin"
            resValue("string", "app_name", "NTSC Admin")
            buildConfigField("Boolean", "IS_ADMIN_APP", "true")
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseStoreFilePath)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            isMinifyEnabled = false
            isShrinkResources = false
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Firebase (BOM & Cloud Firestore)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.configureEach {
    if (name.contains("ArtProfile")) {
        enabled = false
    }
}
