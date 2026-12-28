plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dayflow.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dayflow.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "0.1.1"
    }

    // 빌드할 때마다 같은 키로 서명해야 삭제 없이 덮어쓰기 설치가 돼요
    signingConfigs {
        getByName("debug") {
            storeFile = file("dayflow-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
}
