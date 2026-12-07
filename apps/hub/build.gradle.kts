plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val moduleVersionName = extra["moduleVersionName"] as String
val appVersionCode = extra["appVersionCode"] as Int

android {
    namespace = "com.scoredeck.hub"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.scoredeck.hub"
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
    implementation(project(":sync"))

    // Bundled reusable game modules — add new `:games:<name>` modules here and in GameRegistry.kt
    implementation(project(":games:flipseven"))
    implementation(project(":games:wizard"))
    implementation(project(":games:scrabble"))
    implementation(project(":games:sushigo"))
    // Disabled: SpyNet
    // implementation(project(":games:spynet"))
    implementation(project(":games:commander"))
    implementation(project(":games:kniffel"))
    // Disabled: Poker
    // implementation(project(":games:poker"))
    implementation(project(":games:skullking"))
    implementation(project(":games:skyjo"))
    implementation(project(":games:sixnimmt"))

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
