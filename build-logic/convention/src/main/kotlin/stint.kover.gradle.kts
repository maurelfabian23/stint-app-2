import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension

// Code coverage of the unit tests. Every module exposes the SAME custom variant name so the root
// project can merge them into one report: `./gradlew koverHtmlReportCoverage`.
plugins {
    id("org.jetbrains.kotlinx.kover")
}

val isAndroid = plugins.hasPlugin("com.android.library") || plugins.hasPlugin("com.android.application")

extensions.configure<KoverProjectExtension> {
    currentProject {
        createVariant(StintBuild.COVERAGE_VARIANT) {
            // Android: only the debug unit tests (not release, which would run every test twice).
            add(if (isAndroid) "debug" else "jvm")
        }
    }
}
