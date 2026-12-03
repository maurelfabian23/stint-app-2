plugins {
    id("stint.android.library")
    id("stint.android.hilt")
    id("stint.android.room")
    id("stint.kotlin.serialization")
}

android {
    namespace = "com.stint.core.database"

    testOptions {
        // Robolectric needs merged resources/manifest to run Room against a real SQLite on the JVM.
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
}
