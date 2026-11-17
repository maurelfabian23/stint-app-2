plugins {
    id("stint.android.library.compose")
}

android {
    namespace = "com.stint.core.designsystem"
}

dependencies {
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
}
