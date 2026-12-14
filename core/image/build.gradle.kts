plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.test.toolkit)
}

android {
    namespace = "id.fichy.core.image"
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.robolectric)
}
