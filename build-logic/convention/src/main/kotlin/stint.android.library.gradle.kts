import com.android.build.api.dsl.LibraryExtension

// AGP 9 has built-in Kotlin support: the `org.jetbrains.kotlin.android` plugin must NOT be applied.
// Kotlin's jvmTarget defaults to `compileOptions.targetCompatibility`, so it is not set separately.
plugins {
    id("com.android.library")
    id("stint.kover")
}

extensions.configure<LibraryExtension> {
    compileSdk = StintBuild.COMPILE_SDK
    defaultConfig.minSdk = StintBuild.MIN_SDK
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
