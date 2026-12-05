plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val moduleVersionName = extra["moduleVersionName"] as String
val appVersionCode = extra["appVersionCode"] as Int

android {
    namespace = "com.scoredeck.template"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.scoredeck.template"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = moduleVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":cast"))
    implementation(project(":stats"))
    testImplementation(libs.junit)
}
