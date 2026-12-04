plugins {
    id("stint.android.application")
    id("stint.android.hilt")
}

android {
    namespace = "com.stint.app"

    defaultConfig {
        applicationId = "com.stint.app"
        // CI numbers every build (GITHUB_RUN_NUMBER); local builds fall back to 1 / 1.0.0.
        val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        versionCode = ciRunNumber ?: 1
        versionName = "1.0.${ciRunNumber ?: 0}"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            // Release signing comes exclusively from the environment (GitHub Actions secrets).
            // There are deliberately no default passwords and no fallback to the debug key.
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEY_STORE_PASSWORD")
                keyAlias = System.getenv("ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinking/obfuscation + unused resource removal. The rules live in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            // Only attach the signing config when a keystore was provided. Without it, packaging a
            // release fails fast (see the guard below) instead of silently using another key.
            if (signingConfigs.getByName("release").storeFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:home"))
    implementation(project(":feature:livetiming"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:standings"))
    implementation(project(":feature:results"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.core.ktx)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// Fail loudly if someone tries to build a release artifact without release signing material.
tasks.matching { it.name == "validateSigningRelease" || it.name == "packageRelease" || it.name == "bundleRelease" }
    .configureEach {
        doFirst {
            check(!System.getenv("KEYSTORE_PATH").isNullOrBlank()) {
                "Release signing is not configured: set KEYSTORE_PATH, KEY_STORE_PASSWORD, ALIAS and KEY_PASSWORD " +
                    "(release artifacts are built by GitHub Actions; never locally)."
            }
        }
    }
