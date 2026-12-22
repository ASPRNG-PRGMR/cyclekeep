import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
// SPDX-License-Identifier: MIT OR Apache-2.0
val licenseAssets = layout.buildDirectory.dir("generated/licenseAssets")
val copyProjectLicenses by tasks.registering(Sync::class) {
    from(rootProject.file("../LICENSE-MIT"), rootProject.file("../LICENSE-APACHE"))
    into(licenseAssets.map { it.dir("licenses") })
}

android {
    sourceSets.getByName("main").assets.srcDir(licenseAssets)
    namespace = "dev.noobiegg.cyclekeep"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "dev.noobiegg.cyclekeep"
        minSdk = 29
        targetSdk = 36
        versionCode = 14
        versionName = "0.3.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Opt-in, isolated instrumentation target for offline forecast and storage tests.
    if (providers.gradleProperty("forecastLab").isPresent) {
        buildTypes.getByName("debug") { applicationIdSuffix = ".forecastlab" }
        sourceSets.getByName("debug").manifest.srcFile("src/forecastLab/AndroidManifest.xml")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}
tasks.named("preBuild") { dependsOn(copyProjectLicenses) }
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core:1.15.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.08.00"))
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    // API 37 removed the InputManager reflection used by older Espresso versions.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
