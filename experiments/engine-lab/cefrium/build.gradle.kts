plugins {
    id("com.android.application") version "9.4.0"
    id("com.cefrium") version "0.23.0"
}
android {
    namespace = "com.webtoapp.enginelab.cefrium"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.webtoapp.enginelab.cefrium"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main") {
        java.srcDir("../shared/src/main/java")
        assets.srcDir("../shared/src/main/assets")
        res.srcDir("../shared/src/main/res")
    }
    packaging { jniLibs { useLegacyPackaging = true } }
}
dependencies {
    implementation("com.cefrium:cefrium-sdk-libre:0.23.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("androidx.core:core:1.16.0")
    implementation("androidx.browser:browser:1.8.0")
}
