plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.example.habit.watch"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.example.habit"
        minSdk = 30
        targetSdk = 37
        versionCode = 12
        versionName = "1.0.0"
    }
    val localKey = rootProject.file(".local-debug.keystore")
    if (localKey.exists()) signingConfigs.getByName("debug").storeFile = localKey
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.02.01"))
    implementation("androidx.activity:activity-compose:1.12.3")
    implementation("androidx.wear.compose:compose-material:1.5.6")
    implementation("androidx.wear.tiles:tiles:1.4.1")
    implementation("androidx.wear.protolayout:protolayout:1.2.1")
    implementation("androidx.wear.watchface:watchface-complications-data-source:1.2.1")
    implementation("com.google.android.gms:play-services-wearable:19.0.0")
}
