package id.fichy.buildlogic.convention.api

import com.android.build.api.dsl.LibraryExtension
import id.fichy.buildlogic.convention.configureCompileOptions
import id.fichy.buildlogic.convention.configureCompilerOptions
import id.fichy.buildlogic.convention.configureDefaultBuildConfiguration
import id.fichy.buildlogic.convention.util.getLibrary
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class LibraryConvention : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")

            extensions.configure<LibraryExtension> {
                configureCompilerOptions()
                configureCompileOptions()
                configureDefaultBuildConfiguration()
            }

            dependencies {
                add("testImplementation", getLibrary("junit"))
            }
        }
    }
}
