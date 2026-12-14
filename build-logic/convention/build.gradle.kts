plugins {
    `kotlin-dsl`
}

group = "id.fichy.buildlogic.convention"

kotlin {
    jvmToolchain(21)
}

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
}

tasks {
    validatePlugins {
        enableStricterValidation = true
        failOnWarning = true
    }
}

gradlePlugin {
    plugins {
        register("library") {
            id = "id.fichy.buildlogic.api.library"
            implementationClass = "id.fichy.buildlogic.convention.api.LibraryConvention"
        }
        register("compose") {
            id = "id.fichy.buildlogic.compose"
            implementationClass = "id.fichy.buildlogic.convention.tooling.ComposeConvention"
        }
    }
}
