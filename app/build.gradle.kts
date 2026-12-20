plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.syssvc"
    compileSdk = 34
    ndkVersion = "26.1.10909125"

    defaultConfig {
        applicationId = "dev.syssvc"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-stage1"
        externalNativeBuild {
            cmake { abiFilters += listOf("arm64-v8a") }
        }
    }

    externalNativeBuild {
        cmake { path = file("../so/CMakeLists.txt") }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

repositories {
    maven { url = uri("https://api.xposed.info/") }
}

dependencies {
    compileOnly("de.robv.android.xposed:api:82")
}
