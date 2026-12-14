plugins {
    alias(libs.plugins.fichy.presentation)
    alias(libs.plugins.fichy.test.toolkit)
}

android {
    namespace = "id.fichy.core.camera"
}

dependencies {
    implementation(project(":core:storage"))
    implementation(project(":core:image"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
}
