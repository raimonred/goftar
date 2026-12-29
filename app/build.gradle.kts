plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "ir.ammar.goftar"
    compileSdk = 34
    defaultConfig {
        applicationId = "ir.ammar.goftar"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += "arm64-v8a" }
    }
    packaging { jniLibs { useLegacyPackaging = true } }
}
kotlin { jvmToolchain(17) }
