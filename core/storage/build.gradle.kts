plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.koin)
    alias(libs.plugins.fichy.test.toolkit)
}

android {
    namespace = "id.fichy.core.storage"
}

dependencies {
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
