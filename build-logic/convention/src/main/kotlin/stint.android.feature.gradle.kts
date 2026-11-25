// Convention for `:feature:*` modules: Compose library + the shared core dependencies.
// Features never depend on each other (AGENTS.md §2): navigation is coordinated in `:app`.
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("stint.android.library.compose")
    id("stint.android.hilt")
}

extensions.configure<LibraryExtension> {
    // Compose UI tests run on the JVM with Robolectric; they need merged resources (string lookups).
    testOptions.unitTests.isIncludeAndroidResources = true
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    add("implementation", project(":core:common"))
    add("implementation", project(":core:model"))
    add("implementation", project(":core:data"))
    add("implementation", project(":core:designsystem"))

    add("implementation", libs.findLibrary("androidx-material-icons-extended").get())
    add("implementation", libs.findLibrary("androidx-lifecycle-viewmodel-compose").get())
    add("implementation", libs.findLibrary("androidx-lifecycle-runtime-compose").get())
    // SavedStateHandle: UI state that must survive process death (selected month, tab, session).
    add("implementation", libs.findLibrary("androidx-lifecycle-viewmodel-savedstate").get())
    add("implementation", libs.findLibrary("androidx-hilt-lifecycle-viewmodel-compose").get())

    add("testImplementation", project(":core:testing"))

    // Compose UI tests on the JVM (Robolectric). The BOM pins ui-test-junit4; ui-test-manifest
    // provides the host activity createComposeRule() launches.
    add("testImplementation", platform(libs.findLibrary("androidx-compose-bom").get()))
    add("testImplementation", libs.findLibrary("androidx-ui-test-junit4").get())
    add("testImplementation", libs.findLibrary("robolectric").get())
    add("testImplementation", libs.findLibrary("androidx-test-core").get())
    add("debugImplementation", libs.findLibrary("androidx-ui-test-manifest").get())
}
