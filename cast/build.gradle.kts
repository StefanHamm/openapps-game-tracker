import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val moduleVersionName = extra["moduleVersionName"] as String

fun resolveCastReceiverAppId(): String {
    val fromGradle = providers.gradleProperty("scoredeck.castReceiverAppId").orNull?.trim().orEmpty()
    if (fromGradle.isNotEmpty()) return fromGradle
    val localText = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText
        .orNull
        ?: return ""
    val props = Properties()
    localText.reader().use { props.load(it) }
    return props.getProperty("scoredeck.castReceiverAppId")?.trim().orEmpty()
}

val castReceiverAppId = resolveCastReceiverAppId()

android {
    namespace = "com.scoredeck.cast"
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
        buildConfigField("String", "CAST_RECEIVER_APP_ID", "\"$castReceiverAppId\"")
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
    implementation(libs.androidx.mediarouter)
    implementation(libs.play.services.cast.framework)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
