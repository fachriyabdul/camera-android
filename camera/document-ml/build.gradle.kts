plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "id.fichy.camera.document.ml"
}

dependencies {
    api(project(":camera:core"))
    implementation(libs.onnxruntime.android)
}

mavenPublishing {
    publishToMavenCentral()

    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
}
