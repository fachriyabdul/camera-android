plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.fichy.compose)
}

android {
    namespace = "id.fichy.camera.samples"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "id.fichy.camera.samples"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":camera:core"))
    implementation(project(":camera:compose"))
    implementation(project(":camera:document"))
    implementation(project(":camera:document-ml"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.material3)
}
