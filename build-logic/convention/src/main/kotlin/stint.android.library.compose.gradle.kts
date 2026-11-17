import com.android.build.api.dsl.LibraryExtension

plugins {
    id("stint.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

extensions.configure<LibraryExtension> {
    buildFeatures.compose = true
}

dependencies {
    add("implementation", platform(libs.findLibrary("androidx-compose-bom").get()))
    add("implementation", libs.findBundle("compose").get())
    add("debugImplementation", libs.findLibrary("androidx-ui-tooling").get())
}
