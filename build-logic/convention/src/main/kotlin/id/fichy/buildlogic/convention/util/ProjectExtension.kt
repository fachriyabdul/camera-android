package id.fichy.buildlogic.convention.util

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

fun Project.getLibrary(alias: String): Provider<MinimalExternalModuleDependency> =
    extensions.getByType<VersionCatalogsExtension>().named("libs").findLibrary(alias).orElseThrow {
        IllegalArgumentException("Library alias '$alias' was not found in libs.versions.toml")
    }

internal fun Project.kotlin(configure: KotlinAndroidProjectExtension.() -> Unit) {
    extensions.configure<KotlinAndroidProjectExtension>("kotlin") { configure() }
}

internal fun Project.android(configure: CommonExtension.() -> Unit) {
    extensions.configure<CommonExtension>("android") { configure() }
}
