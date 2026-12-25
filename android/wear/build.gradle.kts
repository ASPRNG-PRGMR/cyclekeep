plugins { id("com.android.application") }

android {
    namespace = "dev.noobiegg.cyclekeep.wear"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    buildToolsVersion = "36.0.0"
    defaultConfig {
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-demo"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
