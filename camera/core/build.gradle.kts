plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.compose)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "id.fichy.camera.core"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.robolectric)
}

mavenPublishing {
    publishToMavenCentral()

    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
}

