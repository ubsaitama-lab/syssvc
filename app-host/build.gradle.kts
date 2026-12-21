plugins {
    id("com.android.application") // or com.android.library if it is a library
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.your.package.host"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.your.package.host"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
}
