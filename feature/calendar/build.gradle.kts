plugins {
    id("stint.android.feature")
}

android {
    namespace = "com.stint.feature.calendar"
}

dependencies {
    implementation(libs.coil.compose)
}
