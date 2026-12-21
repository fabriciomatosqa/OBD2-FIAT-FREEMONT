plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val auroraKeystorePath = System.getenv("AURORA_SIGNING_KEYSTORE")
val auroraStorePassword = System.getenv("AURORA_SIGNING_STORE_PASSWORD")
val auroraKeyAlias = System.getenv("AURORA_SIGNING_KEY_ALIAS")
val auroraKeyPassword = System.getenv("AURORA_SIGNING_KEY_PASSWORD")
val auroraSigningValues = listOf(auroraKeystorePath, auroraStorePassword, auroraKeyAlias, auroraKeyPassword)
val hasAuroraSigning = auroraSigningValues.all { !it.isNullOrBlank() }
if (auroraSigningValues.any { !it.isNullOrBlank() } && !hasAuroraSigning) {
    throw GradleException("Configuração de assinatura Aurora incompleta.")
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
        versionCode = 11
        versionName = "0.0.11"
    }

    signingConfigs {
        if (hasAuroraSigning) {
            create("aurora") {
                storeFile = file(auroraKeystorePath!!)
                storePassword = auroraStorePassword
                keyAlias = auroraKeyAlias
                keyPassword = auroraKeyPassword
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
            if (hasAuroraSigning) {
                signingConfig = signingConfigs.getByName("aurora")
            }
        }
        release {
            isMinifyEnabled = false
            if (hasAuroraSigning) {
                signingConfig = signingConfigs.getByName("aurora")
            }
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
