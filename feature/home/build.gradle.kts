plugins {
    id("stint.android.feature")
}

android {
    namespace = "com.stint.feature.home"
}

dependencies {
    implementation(libs.coil.compose)
}
