plugins {
    id("stint.android.feature")
}

android {
    namespace = "com.stint.feature.standings"
}

dependencies {
    implementation(libs.coil.compose)
    // Network fetcher so Coil 3 can load http(s) headshots (not bundled in coil-compose anymore).
    implementation(libs.coil.network.okhttp)
}
