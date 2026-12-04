plugins {
    id("stint.android.library")
    id("stint.android.hilt")
    id("stint.kotlin.serialization")
}

android {
    namespace = "com.stint.core.data"
}

// Repositories: the only layer that combines remote sources (:core:network) with the local cache
// (:core:database). Features depend on this module, never on :core:network.
dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))

    implementation(libs.kotlinx.coroutines.core)
    // The DTOs (:core:network) are @Serializable: keep the runtime on the compile classpath.
    implementation(libs.kotlinx.serialization.json)

    testImplementation(project(":core:testing"))
    // Tests drive the real API classes through a Ktor MockEngine.
    testImplementation(libs.bundles.ktor)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.serialization.json)
    // The offline behaviour is tested against a real (in-memory) Room database.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
