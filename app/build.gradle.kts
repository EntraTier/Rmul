plugins {
    id("com.android.application")
}

android {
    namespace = "com.entratier.rmul"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.entratier.rmul"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.3.0-alpha.7" // PiP preview, update detection, and surface reattach
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
