package com.massi.scanner

import android.annotation.SuppressLint
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/* fotocamera a schermo intero che legge EAN/UPC con ML Kit (funziona senza internet) */
@SuppressLint("UnsafeOptInUsageError")
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
fun Fotocamera(onCodice: (String) -> Unit, onChiudi: () -> Unit, onManuale: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torcia by remember { mutableStateOf(false) }
    var letto by remember { mutableStateOf(false) }
    val exec = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(
            Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128).build())
    }
    DisposableEffect(Unit) { onDispose { try { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } catch (_: Exception) {}; scanner.close(); exec.shutdown() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { c ->
            val pv = PreviewView(c).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val fut = ProcessCameraProvider.getInstance(c)
            fut.addListener({
                try {
                    val prov = fut.get()
                    val prev = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
                    val an = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    an.setAnalyzer(exec) { img ->
                        val m = img.image
                        if (m == null || letto) { img.close(); return@setAnalyzer }
                        scanner.process(InputImage.fromMediaImage(m, img.imageInfo.rotationDegrees))
                            .addOnSuccessListener { l ->
                                val v = l.firstNotNullOfOrNull { b -> b.rawValue?.filter { it.isDigit() }?.takeIf { it.length >= 8 } }
                                if (v != null && !letto) {
                                    letto = true
                                    if (Store.d.pref.vibra) try {
                                        ContextCompat.getSystemService(c, Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
                                    } catch (_: Exception) {}
                                    onCodice(v)
                                }
                            }
                            .addOnCompleteListener { img.close() }
                    }
                    prov.unbindAll()
                    camera = prov.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, prev, an)
                } catch (_: Exception) { Ui.toast("Fotocamera non disponibile: scrivi il codice a mano") }
            }, ContextCompat.getMainExecutor(c))
            pv
        }, modifier = Modifier.fillMaxSize())

        // mirino
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width * 0.78f; val h = w * 0.55f
            val o = Offset((size.width - w) / 2, (size.height - h) / 2.3f)
            drawRect(Color(0x88000000), Offset.Zero, Size(size.width, o.y))
            drawRect(Color(0x88000000), Offset(0f, o.y + h), Size(size.width, size.height - o.y - h))
            drawRect(Color(0x88000000), Offset(0f, o.y), Size(o.x, h))
            drawRect(Color(0x88000000), Offset(o.x + w, o.y), Size(o.x, h))
            drawRoundRect(C.verde, o, Size(w, h), CornerRadius(28f), style = Stroke(6f))
            drawLine(Color(0xCCFF5252), Offset(o.x + 20, o.y + h / 2), Offset(o.x + w - 20, o.y + h / 2), 3f)
        }
        Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Inquadra il codice a barre", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text("Si legge da solo, anche senza internet", color = Color(0xCCFFFFFF), fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TondoBtn(if (torcia) "🔦" else "💡", "Torcia") { torcia = !torcia; camera?.cameraControl?.enableTorch(torcia) }
            TondoBtn("✕", "Chiudi", grande = true) { onChiudi() }
            TondoBtn("⌨️", "Scrivi") { onManuale() }
        }
    }
}

@Composable
fun TondoBtn(e: String, t: String, grande: Boolean = false, fn: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable { fn() }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(onClick = fn, modifier = Modifier.size(if (grande) 72.dp else 58.dp), shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xCC1A2B26))) { Text(e, fontSize = if (grande) 26.sp else 22.sp) }
        Text(t, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}
