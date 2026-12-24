plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val vcode = (System.getenv("VCODE") ?: "1000").toInt()
val ksPass = providers.gradleProperty("massiKsPass").orElse(providers.environmentVariable("MASSI_KS_PASS")).orNull
android {
    namespace = "com.massi.testamolla"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.massi.testamolla"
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
    // la pagina è quella di massi-ai/molla più pagina/testa.js: qui si cambiano solo nome, voce e testa di partenza
    sourceSets { getByName("main") { assets.srcDir(layout.buildDirectory.dir("pagina")) } }
    androidResources { noCompress += listOf("mp3", "ogg", "webp", "woff2") }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}

fun cambia(t: String, vararg c: Pair<String, String>): String { var r = t; for ((a, b) in c) { require(a in r) { "Testa a Molla: in molla è cambiato: $a" }; r = r.replace(a, b) }; return r }
val pagina by tasks.registering {
    val da = file("../../../molla"); val mie = file("../pagina"); val dove = layout.buildDirectory.dir("pagina")
    inputs.dir(da); inputs.dir(mie); outputs.dir(dove)
    doLast {
        val q = dove.get().asFile; q.deleteRecursively(); da.copyRecursively(q); mie.copyRecursively(q, true)
        File(q, "sw.js").delete(); File(q, "manifest.webmanifest").delete()
        fun f(n: String, vararg c: Pair<String, String>) = File(q, n).let { it.writeText(cambia(it.readText(), *c)) }
        f("index.html", "Massi a molla" to "Testa a molla", "<script src=\"viso.js\"></script>" to "<script src=\"viso.js\"></script><script src=\"testa.js\"></script>", "<script src=\"dialetti.js\"></script>" to "<script src=\"dialetti.js\"></script><script src=\"voci.js\"></script><script src=\"registra.js\"></script>")
        f("app.js", "nome:'Massi'" to "nome:'Gino'", "Nativo.parla(t," to "(window.parlaReg||((...q)=>Nativo.parla(...q)))(t,")
        f("viso.js", "'Massi'" to "'Gino'", "Rimetti Massi" to "Togli la foto")
        f("extra.js", "'Massi'" to "'Gino'", "Sei \"Massi a molla\", una statuina" to "Sei una testa a molla, una statuina", "Ti chiami \${P.nome}." to "Ti chiami \${P.nome}.\${window.genereLive||''}", "'voce/'+f+'.mp3'" to "doveVoce(f)", "if(j)indice=new Set(j)" to "if(j){vociUomo=j;scegliIndice()}")
    }
}
tasks.named("preBuild") { dependsOn(pagina) }
