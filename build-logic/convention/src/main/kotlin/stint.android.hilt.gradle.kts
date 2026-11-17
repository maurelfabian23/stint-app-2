// Hilt dependency injection (annotation processing through KSP). Apply AFTER an Android plugin
// (`stint.android.library` / `stint.android.application` / `stint.android.feature`).
plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    add("implementation", libs.findLibrary("hilt-android").get())
    add("ksp", libs.findLibrary("hilt-compiler").get())
}
