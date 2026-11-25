import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "com.stint.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Gradle embeds an older Kotlin compiler than the project's Kotlin Gradle plugin; the plugin
        // API we compile against has newer metadata. The real plugin is loaded at runtime.
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    // `implementation` (not compileOnly): precompiled script plugins apply these by id, so they must be
    // on the plugin classpath. The root build therefore does not declare them with `apply false`.
    implementation(libs.android.gradlePlugin)
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.compose.gradlePlugin)
    implementation(libs.kotlin.serialization.gradlePlugin)
    implementation(libs.google.services.gradlePlugin)
    implementation(libs.hilt.gradlePlugin)
    implementation(libs.ksp.gradlePlugin)
    implementation(libs.kover.gradlePlugin)
}
