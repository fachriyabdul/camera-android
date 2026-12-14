plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.compose)
}

android {
    namespace = "id.fichy.camera.receipt"
}

dependencies {
    // Public signatures expose LumaFrame / NormalizedQuad from :camera:core.
    api(project(":camera:core"))
}
