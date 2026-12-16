plugins {
    id("com.android.application")
}

android {
    namespace = "com.entratier.rmul"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.entratier.rmul"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.2.0-alpha.2"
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
