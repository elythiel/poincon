buildscript {
    dependencies {
        // Same Kotlin compiler as Clapet, newer than the one bundled with AGP.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}
