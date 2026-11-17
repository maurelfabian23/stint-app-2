/** Single source of truth for SDK levels shared by every module. */
object StintBuild {
    const val COMPILE_SDK = 37
    // targetSdk stays one behind compileSdk: raising it opts into new platform behavior changes.
    const val TARGET_SDK = 36
    const val MIN_SDK = 26
}
