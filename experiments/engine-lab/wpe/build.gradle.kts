plugins {
    id("com.android.application") version "9.2.0"
}
android {
    namespace = "com.webtoapp.enginelab.wpe"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.webtoapp.enginelab.wpe"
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
    implementation("org.wpewebkit.wpeview:wpeview:0.3.3")
}
