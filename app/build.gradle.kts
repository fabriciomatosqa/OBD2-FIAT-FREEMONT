import java.util.Base64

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
        versionCode = 5
        versionName = "0.0.5"
    }

    signingConfigs {
        create("release") {
            val encodedStore = System.getenv("AURORA_KEYSTORE_BASE64")
            if (!encodedStore.isNullOrBlank()) {
                val storeFilePath = layout.buildDirectory.file("aurora-release.jks").get().asFile
                storeFilePath.parentFile.mkdirs()
                storeFilePath.writeBytes(Base64.getDecoder().decode(encodedStore))
                storeFile = storeFilePath
                storePassword = System.getenv("AURORA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("AURORA_KEY_ALIAS")
                keyPassword = System.getenv("AURORA_KEY_PASSWORD")
            }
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
            signingConfig = signingConfigs.getByName("release")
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
