// Convention for `:feature:*` modules: Compose library + the shared core dependencies.
// Features never depend on each other (AGENTS.md §2): navigation is coordinated in `:app`.
plugins {
    id("stint.android.library.compose")
    id("stint.android.hilt")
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
}
