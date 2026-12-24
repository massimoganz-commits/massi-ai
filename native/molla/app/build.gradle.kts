plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val vcode = (System.getenv("VCODE") ?: "1000").toInt()
val ksPass = providers.gradleProperty("massiKsPass").orElse(providers.environmentVariable("MASSI_KS_PASS")).orNull
android {
    namespace = "com.massi.molla"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.massi.molla"
        minSdk = 26
        targetSdk = 35
        versionCode = vcode
        versionName = "1.0.$vcode"
    }
    signingConfigs {
        create("massi") {
            storeFile = file("../../../android/massi.keystore")
            storePassword = ksPass; keyAlias = "massi"; keyPassword = ksPass
        }
    }
    buildTypes {
        release { isMinifyEnabled = false; if (ksPass != null) signingConfig = signingConfigs.getByName("massi") }
        debug { if (ksPass != null) signingConfig = signingConfigs.getByName("massi") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    // la pagina è quella di massi-ai/molla: una sola copia per il sito e per l'APK
    sourceSets { getByName("main") { assets.srcDir("../../../molla") } }
    androidResources { noCompress += listOf("mp3", "ogg", "webp", "woff2") }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
