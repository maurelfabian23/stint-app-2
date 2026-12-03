plugins {
    id("stint.android.feature")
}

android {
    namespace = "com.stint.feature.results"
}

dependencies {
    // BackHandler: back from a Grand Prix returns to the list.
    implementation(libs.androidx.activity.compose)
}
