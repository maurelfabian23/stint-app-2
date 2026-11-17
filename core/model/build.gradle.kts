plugins {
    id("stint.jvm.library")
}

// Pure Kotlin domain models: no Android and no UI dependencies (AGENTS.md §2.3).
dependencies {
    testImplementation(libs.junit)
}
