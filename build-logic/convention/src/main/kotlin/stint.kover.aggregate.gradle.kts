import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension

// Root project only: merges the per-module "coverage" variants into one report.
//   ./gradlew koverHtmlReportCoverage koverXmlReportCoverage
plugins {
    id("org.jetbrains.kotlinx.kover")
}

dependencies {
    // Only real modules: the ":core" and ":feature" folders are containers without a build file.
    subprojects.filter { it.buildFile.exists() }.forEach { add("kover", project(it.path)) }
}

extensions.configure<KoverProjectExtension> {
    currentProject {
        createVariant(StintBuild.COVERAGE_VARIANT) {}
    }
}
