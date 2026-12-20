plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val vcode = (System.getenv("VCODE") ?: "1000").toInt()
android {
    namespace = "com.massi.nav"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.massi.nav"
        minSdk = 26
        targetSdk = 35
        // +100: il 20/12 sul telefono di prova è finita una build locale 1193; senza questo l'APK della CI (11xx) sarebbe un "downgrade"
        versionCode = vcode + 100
        versionName = "2.0.$vcode"
    }
    signingConfigs {
        create("massi") {
            storeFile = file("../../../android/massi.keystore")
            storePassword = "massi123"; keyAlias = "massi"; keyPassword = "massi123"
        }
    }
    buildTypes {
        release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("massi") }
        debug { signingConfig = signingConfigs.getByName("massi") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
