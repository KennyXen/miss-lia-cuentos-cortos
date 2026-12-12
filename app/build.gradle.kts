import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    // Kotlin itself comes from the Android Gradle plugin's built-in Kotlin support.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}
val colabApiUrl: String = localProps.getProperty("colab.api.url", "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "continental.valdez.miss_lia_v0"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "continental.valdez.miss_lia_v0"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "engine"
    productFlavors {
        create("offline") {
            dimension = "engine"
            buildConfigField("boolean", "IS_COLAB_FLAVOR", "false")
            buildConfigField("String", "COLAB_DEFAULT_URL", "\"\"")
        }
        create("colab") {
            dimension = "engine"
            applicationIdSuffix = ".colab"
            versionNameSuffix = "-colab"
            buildConfigField("boolean", "IS_COLAB_FLAVOR", "true")
            buildConfigField("String", "COLAB_DEFAULT_URL", "\"$colabApiUrl\"")
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // On-device story generation. The .litertlm model is provisioned on the
    // device, never bundled in the APK.
    implementation(libs.litertlm.android)

    // Local SQLite in 3FN. Room generates the implementation from the DAO.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
