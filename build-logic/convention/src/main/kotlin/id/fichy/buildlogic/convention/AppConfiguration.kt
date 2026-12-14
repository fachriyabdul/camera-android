package id.fichy.buildlogic.convention

import org.gradle.api.JavaVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

object AppConfiguration {
    const val MIN_SDK = 24
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2

    val JVM_TARGET = JvmTarget.JVM_17
    val KOTLIN_VERSION = KotlinVersion.KOTLIN_2_3
    val JAVA_COMPILE_VERSION = JavaVersion.VERSION_17
}
