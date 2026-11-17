plugins {
    id("stint.android.library")
    id("stint.kotlin.serialization")
    id("stint.android.hilt")
}

android {
    namespace = "com.stint.core.network"
}

dependencies {
    implementation(project(":core:model"))

    implementation(libs.kotlinx.coroutines.core)

    implementation(libs.bundles.ktor)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)

    testImplementation(project(":core:testing"))
    testImplementation(libs.ktor.client.mock)
}
