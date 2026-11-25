import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

// AGP 9 has built-in Kotlin support: the `org.jetbrains.kotlin.android` plugin must NOT be applied.
plugins {
    id("com.android.application")
    id("stint.kover")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

extensions.configure<ComposeCompilerGradlePluginExtension> {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_stability.conf"))
}

extensions.configure<ApplicationExtension> {
    compileSdk = StintBuild.COMPILE_SDK
    defaultConfig {
        minSdk = StintBuild.MIN_SDK
        targetSdk = StintBuild.TARGET_SDK
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures.compose = true
}
