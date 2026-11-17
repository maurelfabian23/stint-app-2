plugins {
    id("stint.android.library")
    id("stint.android.hilt")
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
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.bundles.ktor)

    testImplementation(project(":core:testing"))
    testImplementation(libs.ktor.client.mock)
}
