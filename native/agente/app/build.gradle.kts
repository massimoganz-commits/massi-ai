plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val vcode = System.getenv("VCODE")?.toIntOrNull() ?: 1000
android {
    namespace = "com.massi.agente"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.massi.agente"
        minSdk = 26
        targetSdk = 35
        versionCode = vcode
        versionName = "1.0.$vcode"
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
    buildFeatures { compose = true; buildConfig = true; aidl = true }
    flavorDimensions += "chi"
    productFlavors {
        create("massi") { dimension = "chi"; resValue("string", "app_name", "Agente Massi"); buildConfigField("String", "PROFILO", "\"massi\"") }
        create("francy") { dimension = "chi"; applicationIdSuffix = ".francy"; resValue("string", "app_name", "The Francy Assistente"); buildConfigField("String", "PROFILO", "\"francy\"") }
        create("massiai") { dimension = "chi"; applicationIdSuffix = ".massiai"; resValue("string", "app_name", "Massi AI Assistente"); buildConfigField("String", "PROFILO", "\"massiai\"") }
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
}
// le regole di sicurezza devono passare i test prima di consegnare
tasks.matching { it.name.matches(Regex("assemble.*Release")) }.configureEach { dependsOn("testMassiReleaseUnitTest") }
