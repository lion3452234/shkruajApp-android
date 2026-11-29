plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.shkruaj.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.shkruaj.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "10.0"
    }
    buildTypes {
        // Testversion: wird neben der bisherigen App installiert.
        debug { applicationIdSuffix = ".test" }
        // Release bleibt unsigniert, F-Droid signiert selbst.
        release { isMinifyEnabled = false }
    }
    // Keine Google-spezifischen Metadaten in die APK schreiben.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
