package id.fichy.buildlogic.convention.tooling

import id.fichy.buildlogic.convention.util.android
import id.fichy.buildlogic.convention.util.getLibrary
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class ComposeConvention : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            android {
                buildFeatures.compose = true
            }

            dependencies {
                add("implementation", platform(getLibrary("compose-bom")))
                add("implementation", getLibrary("compose-ui"))
                add("implementation", getLibrary("compose-foundation"))
                add("implementation", getLibrary("androidx-runtime"))
            }
        }
    }
}
