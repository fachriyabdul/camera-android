plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.compose)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "id.fichy.camera.receipt"
}

dependencies {

    api(project(":camera:core"))
}

mavenPublishing {
    publishToMavenCentral()

    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
}

