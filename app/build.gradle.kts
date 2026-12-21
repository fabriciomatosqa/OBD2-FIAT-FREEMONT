plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    buildFeatures {
        buildConfig = true
    }

    namespace = "br.com.aurora.obd2freemont"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.aurora.obd2freemont"
        minSdk = 23
        targetSdk = 35
        versionCode = 6
        versionName = "0.0.6"
    }

    signingConfigs {
        create("persistentDebug") {
            storeFile = rootProject.file(".signing/aurora-obd2.keystore")
            storePassword = "auroraObd2Key123"
            keyAlias = "aurora"
            keyPassword = "auroraObd2Key123"
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        create("real") {
            dimension = "edition"
            buildConfigField("boolean", "DEMO_MODE", "false")
            versionNameSuffix = "-real"
        }
        create("demo") {
            dimension = "edition"
            applicationIdSuffix = ".demo"
            buildConfigField("boolean", "DEMO_MODE", "true")
            versionNameSuffix = "-demo"
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
            // Reuse the persistent release keystore so every CI build can update the installed app.
            signingConfig = signingConfigs.getByName("persistentDebug")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
}
