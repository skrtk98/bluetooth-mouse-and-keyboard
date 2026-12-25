plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.skrtk98.btkeyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.skrtk98.btkeyboard"
        minSdk = 28 // BluetoothHidDevice は API 28 以降
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
