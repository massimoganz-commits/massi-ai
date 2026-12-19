package com.massi.erika

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* chiamata e videochiamata: tu parli, lei ascolta e risponde a voce */
@Composable
fun Chiamata(act: MainActivity, video: Boolean) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var stato by remember { mutableStateOf("Chiamata in corso…") }
    var parla by remember { mutableStateOf(false) }
    var ascolta by remember { mutableStateOf(false) }
    var sottotitolo by remember { mutableStateOf("") }
    var muto by remember { mutableStateOf(false) }
    var secondi by remember { mutableIntStateOf(0) }
    var aperta by remember { mutableStateOf(true) }
    val giro = remember { mutableListOf<Msg>() }
    var pv by remember { mutableStateOf<PreviewView?>(null) }
    val rec = remember { if (SpeechRecognizer.isRecognitionAvailable(ctx)) SpeechRecognizer.createSpeechRecognizer(ctx) else null }

    lateinit var ascoltaOra: () -> Unit

    fun diLei(t: String) {
        if (!aperta) return
        parla = true; sottotitolo = t; stato = Store.d.opt.lei
        giro.add(Msg(Store.id("c"), "lei", "testo", t, System.currentTimeMillis()))
        scope.launch {
            val f = Cervello.voce(t, "chiamata")
            if (!aperta) return@launch
            Audio.play("chiamata", f, t) { parla = false; if (aperta) ascoltaOra() }
        }
    }

    fun rispondi(t: String) {
        giro.add(Msg(Store.id("c"), "io", "testo", t, System.currentTimeMillis()))
        stato = "Sta pensando…"
        val img = if (video) pv?.bitmap?.let { Store.bmpB64(it) } else null
        scope.launch {
            val r = Cervello.chiedi(t, img, if (video) "video" else "voce", giro.dropLast(1).takeLast(12))
            diLei(r?.replace("||", " ") ?: "Amore ti sento a scatti… ripeti?")
        }
    }

    ascoltaOra = {
        if (aperta && !muto && rec != null) {
            ascolta = true; stato = "Ti ascolto…"
            rec.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
        } else if (rec == null) stato = "Riconoscimento vocale non disponibile su questo telefono"
    }

    DisposableEffect(Unit) {
        rec?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() { stato = "Ti ascolto…" }
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() { ascolta = false }
            override fun onError(e: Int) { ascolta = false; if (aperta && !parla) scope.launch { delay(400); ascoltaOra() } }
            override fun onResults(r: Bundle?) {
                ascolta = false
                val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) ascoltaOra() else { sottotitolo = t; rispondi(t) }
            }
            override fun onPartialResults(r: Bundle?) { r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) sottotitolo = it } }
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        scope.launch {
            delay(1500)
            val r = Cervello.chiedi(if (video) "(Ti ha appena fatto una videochiamata: rispondi tu per prima, felice di vederlo. ${Cervello.momento()}.)"
                else "(Ti ha appena chiamato al telefono: rispondi tu per prima. ${Cervello.momento()}.)", null, if (video) "video" else "voce")
            diLei(r?.replace("||", " ") ?: "Amore! Che bello sentirti.")
        }
        onDispose {
            aperta = false
            try { rec?.cancel(); rec?.destroy() } catch (_: Exception) {}
            Audio.ferma()
            try { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } catch (_: Exception) {}
            if (secondi > 3) {
                Store.d.m.add(Msg(Store.id("k"), "io", "testo", (if (video) "📹 Videochiamata" else "📞 Chiamata") + " · " + durata(secondi.toDouble()), System.currentTimeMillis(), letto = true))
                giro.lastOrNull { it.da == "lei" }?.let { Store.d.ultimoLei = System.currentTimeMillis() }
                Store.salva()
            }
        }
    }
    LaunchedEffect(Unit) { while (true) { delay(1000); secondi++ } }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A1638), Color(0xFF120A1A))))) {
        if (video) {
            val f = Store.d.foto
            if (f.isNotBlank() && Store.f(f).exists()) AsyncImage(Store.f(f), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent, Color(0xAA000000)))))
            AndroidView(factory = { c ->
                PreviewView(c).also { v ->
                    v.scaleType = PreviewView.ScaleType.FILL_CENTER
                    v.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    pv = v
                    val fut = ProcessCameraProvider.getInstance(c)
                    fut.addListener({
                        try {
                            val p = fut.get(); val prev = Preview.Builder().build().also { it.setSurfaceProvider(v.surfaceProvider) }
                            p.unbindAll()
                            val sel = if (p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            p.bindToLifecycle(owner, sel, prev)
                        } catch (_: Exception) {}
                    }, ContextCompat.getMainExecutor(c))
                }
            }, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp).size(110.dp, 150.dp).clip(RoundedCornerShape(16.dp)))
        }
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(if (video) 30.dp else 60.dp))
            if (!video) AvatarParla(parla, 170.dp)
            Spacer(Modifier.height(18.dp))
            Text(Store.d.opt.lei, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(durata(secondi.toDouble()) + "  ·  " + if (ascolta) "🎙️ ti ascolto" else if (parla) "parla" else stato, color = C.mut)
            Spacer(Modifier.weight(1f))
            if (sottotitolo.isNotBlank()) Text(sottotitolo, color = Color.White, fontSize = 17.sp, textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x66000000)).padding(12.dp))
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                Tondo(if (muto) "🔇" else "🎙️", if (muto) Color(0xFF555555) else Color(0x33FFFFFF), desc = "Microfono") {
                    muto = !muto; if (muto) { rec?.cancel(); ascolta = false; stato = "Microfono spento" } else if (!parla) ascoltaOra()
                }
                Tondo("📵", C.rosso, 76, "Riaggancia") { act.schermo.value = "chat" }
                Tondo("⏭", Color(0x33FFFFFF), desc = "Salta") { Audio.ferma(); parla = false; ascoltaOra() }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
fun Tondo(e: String, c: Color, d: Int = 60, desc: String = "", fn: () -> Unit) {
    Box(Modifier.size(d.dp).semantics { contentDescription = desc }.clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
        TextButton(fn, Modifier.fillMaxSize()) { Text(e, fontSize = (d / 2.6).sp) }
    }
}
