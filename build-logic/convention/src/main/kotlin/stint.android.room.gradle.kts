import com.google.devtools.ksp.gradle.KspExtension

// Room (annotation processing through KSP). Schemas are exported to `<module>/schemas` and must be
// committed: they are what future migrations are written and tested against.
plugins {
    id("com.google.devtools.ksp")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

extensions.configure<KspExtension> {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    add("implementation", libs.findLibrary("androidx-room-runtime").get())
    add("ksp", libs.findLibrary("androidx-room-compiler").get())
}
