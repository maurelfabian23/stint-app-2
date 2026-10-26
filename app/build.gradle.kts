plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.stint.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.stint.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            val keystorePassword = System.getenv("KEY_STORE_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
            val keyAlias = System.getenv("ALIAS") ?: System.getenv("KEY_ALIAS")
            val keyPassword = System.getenv("KEY_PASSWORD")

            val explicitKeystore = if (!keystorePath.isNullOrBlank()) file(keystorePath) else file("release.keystore")

            if (explicitKeystore.exists()) {
                storeFile = explicitKeystore
                storePassword = keystorePassword ?: "stint_ci_secret"
                this.keyAlias = keyAlias ?: "stint_ci_key"
                this.keyPassword = keyPassword ?: keystorePassword ?: "stint_ci_secret"
            } else {
                val debugConfig = getByName("debug")
                if (debugConfig.storeFile?.exists() == true) {
                    storeFile = debugConfig.storeFile
                    storePassword = debugConfig.storePassword
                    this.keyAlias = debugConfig.keyAlias
                    this.keyPassword = debugConfig.keyPassword
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val releaseConfig = signingConfigs.getByName("release")
            signingConfig = if (releaseConfig.storeFile != null && releaseConfig.storeFile!!.exists()) {
                releaseConfig
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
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
    implementation(project(":core:designsystem"))
    implementation(project(":feature:home"))
    implementation(project(":feature:livetiming"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:standings"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.material3.adaptive.navigation.suite)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.analytics)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
