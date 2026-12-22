plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val vcode = (System.getenv("VCODE") ?: "1000").toInt()
android {
    namespace = "com.massi.codice"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.massi.codice"
        minSdk = 26
        targetSdk = 35
        versionCode = vcode + 1000   // sopra le versioni fatte a mano sul PC (1153): così si installa sopra senza disinstallare
        versionName = "1.0.$vcode"
    }
    // password del keystore fuori dal repo: in ~/.gradle/gradle.properties (massiKsPass=...) o nel segreto MASSI_KS_PASS della CI
    val ksPass = providers.gradleProperty("massiKsPass").orElse(providers.environmentVariable("MASSI_KS_PASS")).orNull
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
    buildFeatures { compose = true }
    packaging { resources { excludes += setOf("META-INF/*.kotlin_module", "META-INF/versions/**") } }
    sourceSets["main"].java.srcDir("../comune")   // Ponte.kt, lo stesso delle app create
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("guscio"))
}
// l'APK del guscio finisce negli assets: da lì "Crea APK" costruisce le app sul telefono
val copiaGuscio = tasks.register<Copy>("copiaGuscio") {
    dependsOn(":guscio:assembleRelease")
    from(project(":guscio").layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(layout.buildDirectory.dir("guscio"))
    rename { "guscio.apk" }
}
tasks.named("preBuild") { dependsOn(copiaGuscio) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.android.tools.build:apksig:8.7.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")   // org.json vero: quello di android.jar nei test non funziona
}
// prima di consegnare l'APK i test devono passare
tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn("testReleaseUnitTest") }
