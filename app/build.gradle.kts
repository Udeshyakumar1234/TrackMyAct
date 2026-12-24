plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("androidx.room")
}

android {
    namespace = "com.example.habit"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.example.habit"
        manifestPlaceholders["appLabel"] = "TrackMyAct"
        minSdk = 28
        targetSdk = 37
        versionCode = 13
        versionName = "1.1.0"
        testInstrumentationRunner = "com.example.habit.DatabaseRunner"
    }
    val localKey = rootProject.file(".local-debug.keystore")
    if (localKey.exists()) signingConfigs.getByName("debug").storeFile = localKey
    if (providers.gradleProperty("parallelInstall").isPresent) {
        buildTypes.getByName("debug").applicationIdSuffix = ".preview"
        buildTypes.getByName("debug").manifestPlaceholders["appLabel"] = "TrackMyAct Preview"
    }
    buildFeatures { compose = true }
    sourceSets["androidTest"].assets.directories.add("schemas")
}

room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation("com.google.android.gms:play-services-wearable:19.0.0")
    implementation(platform("androidx.compose:compose-bom:2026.02.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.9.7")
    implementation("androidx.room:room-runtime:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    implementation("com.google.dagger:hilt-android:2.59.2")
    ksp("com.google.dagger:hilt-compiler:2.59.2")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.11.0")
    implementation("androidx.room:room-ktx:2.8.4")
    implementation("androidx.health.connect:connect-client:1.1.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("junit:junit:4.13.2")
}
