plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.compose)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "id.fichy.camera.receipt"
}

dependencies {
    // Public signatures expose LumaFrame / NormalizedQuad from :camera:core.
    api(project(":camera:core"))
}

mavenPublishing {
    publishToMavenCentral()
    // Central rejects unsigned artifacts; local publishing works without a key.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
}
