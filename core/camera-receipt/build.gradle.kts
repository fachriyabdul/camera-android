plugins {
    alias(libs.plugins.fichy.library)
    alias(libs.plugins.fichy.compose)
}

android {
    namespace = "id.fichy.core.camera.receipt"
}

dependencies {
    // Public signatures expose LumaFrame / NormalizedQuad from :core:camera.
    api(project(":core:camera"))
}
