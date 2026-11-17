plugins {
    id("stint.android.library")
    id("stint.kotlin.serialization")
    id("stint.android.hilt")
}

android {
    namespace = "com.stint.core.database"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))

    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
}
