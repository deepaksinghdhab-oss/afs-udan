plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Firebase later: id("com.google.gms.google-services")
}
android {
    namespace = "org.safaltakiudaan.udaan"
    compileSdk = 34
    defaultConfig {
        applicationId = "org.safaltakiudaan.udaan"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/DEPENDENCIES") }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0") // PDF text extraction
    // Firebase later:
    // implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    // implementation("com.google.firebase:firebase-auth-ktx")
}
