plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val moduleVersionName = extra["moduleVersionName"] as String

android {
    namespace = "com.scoredeck.sync"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("String", "MODULE_VERSION", "\"$moduleVersionName\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    api(project(":core"))
    api(project(":cast"))
    api(project(":stats"))
    implementation(libs.play.services.nearby)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
