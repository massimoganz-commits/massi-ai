// "Guscio": app WebView vuota. Codice Massi ci mette dentro i file del progetto e la firma sul telefono.
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.massi.codice.guscio"
    compileSdk = 35
    defaultConfig { applicationId = "com.massi.codice.miaapp"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0" }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets["main"].java.srcDir("../comune")   // Ponte.kt: fotocamera, microfono, posizione, file (lo stesso dell'anteprima)
}
