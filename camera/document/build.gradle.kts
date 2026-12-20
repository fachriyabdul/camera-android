plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.compose)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "id.fichy.camera.document"
}

dependencies {

    api(project(":camera:core"))
    implementation(libs.onnxruntime.android)

    testImplementation(libs.robolectric)
}

mavenPublishing {
    publishToMavenCentral()

    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
}

