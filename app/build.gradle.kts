plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "org.chsousa10.focolauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "org.chsousa10.focolauncher"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("ch") {
            storeFile = file("../ch-signing.jks")
            storePassword = "focolauncher"
            keyAlias = "focolauncher"
            keyPassword = "focolauncher"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("ch")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
