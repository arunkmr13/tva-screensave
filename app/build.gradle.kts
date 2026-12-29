plugins {
    alias(libs.plugins.android.application)
}

android {
    // Plain Java and no libraries, which keeps the app tiny.
    enableKotlin = false
    namespace = "io.github.arunkmr13.chargescreen"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.arunkmr13.chargescreen"
        minSdk = 33
        targetSdk = 36
        versionCode = 20
        versionName = "0.14.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
