plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.micinematic.launcher"
    compileSdk = 34

    defaultConfig {
        // Clean package ID avoids any signature collision with older ephemeral-key CI builds on the TV
        applicationId = "com.micinematic.tv.launcher"
        minSdk = 28 // Xiaomi / Mi Android TV 9 baseline
        targetSdk = 34
        versionCode = 16
        versionName = "4.7.0-phase5"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        create("permanentRelease") {
            val jksFile = file("mi-cinematic-release.jks")
            val p12File = file("mi-cinematic-release.p12")
            if (jksFile.exists()) {
                storeFile = jksFile
                storeType = "JKS"
            } else {
                storeFile = p12File
                storeType = "PKCS12"
            }
            storePassword = "micinematic123"
            keyAlias = "micinematic"
            keyPassword = "micinematic123"
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("permanentRelease")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("permanentRelease")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
        disable += setOf(
            "MissingTranslation",
            "QueryAllPackagesPermission",
            "ProtectedPermissions"
        )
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
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.02"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Android TV Compose & Leanback compatibility
    implementation("androidx.tv:tv-foundation:1.0.0-alpha11")
    implementation("androidx.tv:tv-material:1.0.0-alpha10")
    implementation("androidx.leanback:leanback:1.0.0")

    // Persistence, Media, Background Daily Wallpaper Rotation, Image Loading
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("androidx.media:media:1.7.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.2")
}
