// kotlinx.serialization compiler plugin + runtime for modules that declare @Serializable models.
plugins {
    id("org.jetbrains.kotlin.plugin.serialization")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    add("implementation", libs.findLibrary("kotlinx-serialization-json").get())
}
