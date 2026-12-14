package id.fichy.buildlogic.convention

import id.fichy.buildlogic.convention.util.android
import id.fichy.buildlogic.convention.util.kotlin
import org.gradle.api.Project

internal fun Project.configureCompilerOptions() {
    kotlin {
        compilerOptions {
            jvmTarget.set(AppConfiguration.JVM_TARGET)
            languageVersion.set(AppConfiguration.KOTLIN_VERSION)
            freeCompilerArgs.add("-Xannotation-default-target=param-property")
        }
    }
}

internal fun Project.configureDefaultBuildConfiguration() {
    android {
        compileSdk {
            version = release(AppConfiguration.COMPILE_SDK) {
                minorApiLevel = AppConfiguration.COMPILE_SDK_MINOR
            }
        }
        defaultConfig.minSdk = AppConfiguration.MIN_SDK
    }
}

// No core library desugaring: a published library must not force it on its consumers.
internal fun Project.configureCompileOptions() {
    android {
        compileOptions.apply {
            sourceCompatibility = AppConfiguration.JAVA_COMPILE_VERSION
            targetCompatibility = AppConfiguration.JAVA_COMPILE_VERSION
        }
    }
}
