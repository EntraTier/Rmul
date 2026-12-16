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
        versionCode = 15
        versionName = "0.4.0-alpha.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        debug {
            // Keep this experimental dashboard installable beside the existing RMUL.
            applicationIdSuffix = ".localtest"
            versionNameSuffix = "-localtest"
        }
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
