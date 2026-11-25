/** Single source of truth for SDK levels shared by every module. */
object StintBuild {
    const val COMPILE_SDK = 37
    // targetSdk stays one behind compileSdk: raising it opts into new platform behavior changes.
    const val TARGET_SDK = 36
    const val MIN_SDK = 26

    /** Kover report variant shared by every module: debug unit tests (Android) or JVM tests. */
    const val COVERAGE_VARIANT = "coverage"
}
