plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.skeilson.captionkit.mobile"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.skeilson.captionkit.mobile"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    // Two builds of the same app, each with a different speech model bundled.
    // Both can be installed side by side so they can be compared on the phone.
    // scripts/fetch-native-deps.sh downloads each model into src/<flavor>/assets/model/.
    flavorDimensions += "model"
    productFlavors {
        create("nemotron") {
            dimension = "model"
            // NVIDIA Nemotron Speech Streaming 0.6B (int8, 560 ms chunks):
            // larger and slower, expected to be noticeably more accurate.
            buildConfigField("String", "MODEL_LABEL", "\"Nemotron 0.6B (560 ms)\"")
            buildConfigField("String", "MODEL_TYPE", "\"\"")
        }
        create("zipformer") {
            dimension = "model"
            // k2-fsa streaming Zipformer (English, 2023-06-26): small and fast.
            applicationIdSuffix = ".lite"
            versionNameSuffix = "-lite"
            buildConfigField("String", "MODEL_LABEL", "\"Zipformer (lite)\"")
            buildConfigField("String", "MODEL_TYPE", "\"zipformer2\"")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Model files are large; storing them uncompressed lets the speech
    // engine read them straight out of the APK.
    androidResources {
        noCompress.add("onnx")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = true
    }

    packaging {
        jniLibs {
            // Required for sherpa-onnx's prebuilt .so files to load reliably.
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
