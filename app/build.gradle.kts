plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.vdhsn.saff.launcher"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.vdhsn.saff.launcher"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("SAFF_VERSION_CODE")?.toInt() ?: providers.gradleProperty("saff.versionCode").get().toInt()
        versionName = System.getenv("SAFF_VERSION_NAME") ?: providers.gradleProperty("saff.versionName").get()
        manifestPlaceholders["appLabel"] = "Saffron"
    }

    // F-Droid forbids the signed dependency-info blob Google adds to APKs. AGP only offers this per module, not per flavor;
    // the AAB block stays on because it is Play's and the foss flavor is only built as an APK.
    dependenciesInfo { includeInApk = false }

    flavorDimensions += "distribution"
    productFlavors {
        // Play build, with the on-device ML Kit assistant.
        create("full") { dimension = "distribution" }
        // F-Droid build: no proprietary dependencies, the assistant reports itself unavailable.
        create("foss") {
            dimension = "distribution"
        }
    }

    signingConfigs {
        System.getenv("SAFF_DEBUG_KEYSTORE_FILE")?.let { keystore ->
            getByName("debug") {
                storeFile = file(keystore)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        System.getenv("SAFF_KEYSTORE_FILE")?.let { keystore ->
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("SAFF_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SAFF_KEY_ALIAS")
                keyPassword = System.getenv("SAFF_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = "Saffron debug"
        }
        // Same package as release so Play internal app sharing accepts it; Play re-signs on upload.
        create("share") {
            initWith(getByName("debug"))
            applicationIdSuffix = null
            matchingFallbacks += "debug"
            manifestPlaceholders["appLabel"] = "Saffron share"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    testOptions { unitTests { isIncludeAndroidResources = true } }
    buildFeatures { compose = true; buildConfig = true }
}

room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(project(":designsystem"))
    lintChecks(project(":lint-rules"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    implementation(libs.room.runtime)
    // src/main/baseline-prof.txt lists all of the launcher's own code to be compiled ahead of time at install,
    // so cold start and the first search don't run interpreted; Compose ships its own profile, merged with it.
    // This installs the profile on sideloaded installs, where Play doesn't.
    implementation(libs.profileinstaller)
    ksp(libs.room.compiler)
    "fullImplementation"(libs.mlkit.genai.agent)
    "fullImplementation"(libs.mlkit.genai.prompt)
    implementation(libs.appfunctions)
    ksp(libs.appfunctions.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
