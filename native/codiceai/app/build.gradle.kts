plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val vcode = (System.getenv("VCODE") ?: "1000").toInt()
android {
    namespace = "com.massi.codiceai"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.massi.codiceai"
        minSdk = 26
        targetSdk = 34
        versionCode = vcode
        versionName = "1.0.$vcode"
    }

    // stessa firma delle altre app di Massi (password nel segreto MASSI_KS_PASS)
    val ksPass = providers.gradleProperty("massiKsPass").orElse(providers.environmentVariable("MASSI_KS_PASS")).orNull
    signingConfigs {
        create("massi") {
            storeFile = file("../../../android/massi.keystore")
            storePassword = ksPass; keyAlias = "massi"; keyPassword = ksPass
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (ksPass != null) signingConfig = signingConfigs.getByName("massi")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
