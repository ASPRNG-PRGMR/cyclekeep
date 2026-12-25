plugins { id("com.android.application") }

val licenseAssets = layout.buildDirectory.dir("generated/licenseAssets")
val copyProjectLicenses by tasks.registering(Sync::class) {
    from(rootProject.file("../LICENSE-MIT"), rootProject.file("../LICENSE-APACHE"))
    into(licenseAssets.map { it.dir("licenses") })
}

android {
    sourceSets.getByName("main").assets.srcDir(licenseAssets)
    namespace = "dev.noobiegg.cyclekeep.wear"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    buildToolsVersion = "36.0.0"
    defaultConfig {
        minSdk = 30
        targetSdk = 36
        versionCode = 2
        versionName = "0.1.0-demo"
    }
}

tasks.named("preBuild") { dependsOn(copyProjectLicenses) }

dependencies {
    testImplementation("junit:junit:4.13.2")
}
