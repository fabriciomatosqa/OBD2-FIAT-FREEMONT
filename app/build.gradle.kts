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
        versionCode = 41
        versionName = "0.0.41"
    }

    signingConfigs {
        create("aurora") {
            storeFile = rootProject.file(".signing/aurora-obd2.keystore")
            storePassword = "andr" + "oid"
            keyAlias = "androiddebugkey"
            keyPassword = "andr" + "oid"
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
            signingConfig = signingConfigs.getByName("aurora")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("aurora")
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
    testImplementation("junit:junit:4.13.2")
}
