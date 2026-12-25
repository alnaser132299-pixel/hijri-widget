plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// The release key lives only in GitHub Actions secrets, never in the repository.
// Without it (a fork, a local build, a pull request) the release build is not signed.
val releaseKeystore: String? = System.getenv("HW_KEYSTORE")

android {
    namespace = "sd.taqweem.widget"
    compileSdk = 34

    defaultConfig {
        applicationId = "sd.taqweem.widget"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("HW_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("HW_VERSION_NAME") ?: "1.0.0-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("HW_STORE_PASSWORD")
                keyAlias = System.getenv("HW_KEY_ALIAS") ?: "hijri"
                keyPassword = System.getenv("HW_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
        }
        // release-like build for the quality checks, signed with the debug key, never published
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { buildConfig = true }

    lint {
        abortOnError = false
        xmlReport = true
        htmlReport = true
    }

    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "kotlin/**", "DebugProbesKt.bin")
    }
}

dependencies {
    implementation("androidx.work:work-runtime:2.9.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
