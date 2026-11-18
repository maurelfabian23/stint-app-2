import com.android.build.api.dsl.LibraryExtension
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

plugins {
    id("stint.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

extensions.configure<LibraryExtension> {
    buildFeatures.compose = true
}

extensions.configure<ComposeCompilerGradlePluginExtension> {
    // Domain models live in a non-Compose module: declare them stable (see the file for why).
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_stability.conf"))
}

dependencies {
    add("implementation", platform(libs.findLibrary("androidx-compose-bom").get()))
    add("implementation", libs.findBundle("compose").get())
    add("debugImplementation", libs.findLibrary("androidx-ui-tooling").get())
}
