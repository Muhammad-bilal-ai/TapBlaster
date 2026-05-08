import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
}

val secretsFile = rootProject.file("secrets.properties")
val secrets = Properties()
if (secretsFile.exists()) {
    secrets.load(secretsFile.inputStream())
}

android {
    namespace = "com.tapblaster"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tapblaster"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // Inject variables into BuildConfig
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${secrets["ADMOB_INTERSTITIAL_ID"] ?: ""}\"")
        buildConfigField("String", "ADMOB_BANNER_ID", "\"${secrets["ADMOB_BANNER_ID"] ?: ""}\"")
        
        // Inject variables into AndroidManifest
        manifestPlaceholders["ADMOB_APP_ID"] = secrets["ADMOB_APP_ID"] ?: ""
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation("com.google.android.gms:play-services-ads:23.1.0")
}
