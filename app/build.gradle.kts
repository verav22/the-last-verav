import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.lastverav"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lastverav"
        minSdk = 31          // Android 12+: responsive widget sizing, system widget corners
        targetSdk = 36
        versionCode = 13
        versionName = "2.2"
    }

    // A fixed debug key, committed on purpose: GitHub's build servers would otherwise make a new
    // random key for every build, and Android refuses to install an update signed differently.
    // It only signs your personal sideloaded builds. Use a private key for anything you publish.
    signingConfigs {
        getByName("debug") {
            storeFile = file("verav-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed with the debug key so the APK can be sideloaded directly.
            // Swap for your own keystore before distributing anywhere.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
