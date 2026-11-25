// Plugins (AGP, Kotlin, Compose, serialization, google-services) are provided by the convention
// plugins in `build-logic/`. The root only aggregates code coverage (Kover).
plugins {
    id("stint.kover.aggregate")
}
