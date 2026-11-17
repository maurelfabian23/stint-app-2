plugins {
    id("stint.jvm.library")
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.coroutines.test)
    api(libs.turbine)
    api(libs.junit)
}
