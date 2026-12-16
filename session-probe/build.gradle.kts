plugins {
    id("com.android.application")
}

android {
    namespace = "com.entratier.rmul.sessionprobe"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.entratier.rmul.sessionprobe"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.0-alpha.2"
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
