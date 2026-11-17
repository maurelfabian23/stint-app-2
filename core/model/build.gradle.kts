plugins {
    id("stint.android.library")
    id("stint.kotlin.serialization")
}

android {
    namespace = "com.stint.core.model"
}

dependencies {
    implementation(libs.kotlinx.collections.immutable)
    testImplementation(libs.junit)
}
