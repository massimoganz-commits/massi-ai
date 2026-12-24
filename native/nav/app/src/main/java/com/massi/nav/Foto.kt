package com.massi.nav

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.util.GeoPoint
import java.io.File
import java.util.Locale
import kotlin.math.abs

/* 24/12: foto del punto dove sei. Restano sul telefono (qui e nella Galleria): nessuno le vede finché non le mandi tu.
   Elenco in un file a parte (foto.json), così i dati di prima non si toccano. */
data class FotoPunto(val id: Long = 0L, val file: String = "", val lat: Double = 0.0, val lon: Double = 0.0, val via: String? = null, val tipo: String? = null) {
    val segn get() = TIPI_SEGN.firstOrNull { it.k == tipo }
}

object Foto {
    var tutte by mutableStateOf<List<FotoPunto>>(emptyList())
    var aperta by mutableStateOf<FotoPunto?>(null)
    private val gson = Gson()
    private fun cartella(c: Context) = File(c.filesDir, "foto").apply { mkdirs() }
    private fun elenco(c: Context) = File(c.filesDir, "foto.json")
    private fun attesa(c: Context) = c.getSharedPreferences("foto", Context.MODE_PRIVATE)
    fun file(c: Context, f: FotoPunto) = File(cartella(c), f.file)

    fun init(c: Context) {
        try { if (elenco(c).exists()) tutte = (gson.fromJson(elenco(c).readText(), Array<FotoPunto>::class.java) ?: emptyArray()).filter { file(c, it).exists() } } catch (e: Exception) { Log.w("Nav", "foto: $e") }
    }
    private fun salva(c: Context) = try { val t = File(c.filesDir, "foto.tmp"); t.writeText(gson.toJson(tutte)); t.renameTo(elenco(c)) } catch (e: Exception) { Log.w("Nav", "foto: $e") }

    /* prepara la fotocamera; l'attesa è scritta su disco perché Android può chiudere l'app mentre scatti */
    fun intento(c: Context, tipo: String?): Intent? {
        val p = Store.pos ?: run { Ui.toast("Aspetto il GPS per sapere dove sei…"); return null }
        val id = System.currentTimeMillis()
        attesa(c).edit().putString("f", gson.toJson(FotoPunto(id, "foto-$id.jpg", p.latitude, p.longitude, null, tipo))).commit()
        val u = FileProvider.getUriForFile(c, c.packageName + ".files", File(cartella(c), "foto-$id.jpg"))
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, u).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun scattata(c: Context, ok: Boolean) {
        val s = attesa(c).getString("f", null) ?: return
        attesa(c).edit().remove("f").apply()
        val f = try { gson.fromJson(s, FotoPunto::class.java) } catch (_: Exception) { null } ?: return
        val x = file(c, f)
        if (!ok || x.length() == 0L) { x.delete(); return }
        tutte = listOf(f) + tutte; salva(c); aperta = f
        Log.w("Nav", "foto salvata: ${x.length()} byte, ${f.lat} ${f.lon}, ${f.tipo}")
        Guida.scope.launch {
            withContext(Dispatchers.IO) { posizione(x, f); galleria(c, x, f) }
            val via = try { Rete.via(f.lat, f.lon) } catch (_: Exception) { null }
            if (via != null) { tutte = tutte.map { if (it.id == f.id) it.copy(via = via) else it }; salva(c); if (aperta?.id == f.id) aperta = tutte.firstOrNull { it.id == f.id } }
        }
    }

    /* scrive il punto dentro la foto, così anche la Galleria sa dov'è */
    private fun posizione(x: File, f: FotoPunto) = try {
        fun g(v: Double): String { val a = abs(v); val d = a.toInt(); val m = ((a - d) * 60).toInt(); val s = ((a - d) * 60 - m) * 60; return "$d/1,$m/1,${(s * 1000).toInt()}/1000" }
        ExifInterface(x.path).apply {
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, g(f.lat)); setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (f.lat >= 0) "N" else "S")
            setAttribute(ExifInterface.TAG_GPS_LONGITUDE, g(f.lon)); setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (f.lon >= 0) "E" else "W")
            saveAttributes()
        }
    } catch (e: Exception) { Log.w("Nav", "foto, posizione: $e") }

    private fun galleria(c: Context, x: File, f: FotoPunto) {
        if (Build.VERSION.SDK_INT < 29) return   // prima di Android 10 servirebbe un permesso in più: la foto resta nell'app
        try {
            val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "MassiNav-${f.id}.jpg"); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Massi Nav") }
            val u = c.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            c.contentResolver.openOutputStream(u)?.use { o -> x.inputStream().use { it.copyTo(o) } }
            Log.w("Nav", "foto in galleria")
        } catch (e: Exception) { Log.w("Nav", "foto, galleria: $e") }
    }

    fun togli(c: Context, f: FotoPunto) { file(c, f).delete(); tutte = tutte.filter { it.id != f.id }; salva(c); aperta = null }

    fun manda(c: Context, f: FotoPunto) {
        try {
            val la = String.format(Locale.US, "%.6f", f.lat); val lo = String.format(Locale.US, "%.6f", f.lon)
            val t = listOfNotNull(f.segn?.let { "${it.e} ${it.nome}" }, "📍 " + (f.via ?: "Punto sulla mappa"), Azioni.data(f.id), "https://maps.google.com/?q=$la,$lo").joinToString("\n")
            val u = FileProvider.getUriForFile(c, c.packageName + ".files", file(c, f))
            val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_TEXT, t).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            i.clipData = android.content.ClipData.newUri(c.contentResolver, "foto", u)
            c.startActivity(Intent.createChooser(i, "Manda la foto").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { Log.w("Nav", "manda foto: $e"); Ui.toast("Non riesco a mandare la foto") }
    }

    /* la mia foto di una segnalazione, se l'ho scattata */
    fun di(s: Segnalazione) = tutte.firstOrNull { it.tipo == s.tipo.k && abs(it.id - s.t) < 10 * 60000L && metri(it.lat, it.lon, s.lat, s.lon) < 100 }

    /* legge rimpicciolita e dritta: le foto intere riempirebbero la memoria */
    fun leggi(x: File, lato: Int): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(x.path, o)
        var k = 1; while (maxOf(o.outWidth, o.outHeight) / (k * 2) >= lato) k *= 2
        BitmapFactory.decodeFile(x.path, BitmapFactory.Options().apply { inSampleSize = k })?.let { b ->
            val g = when (ExifInterface(x.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
            if (g == 0f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(g) }, true)
        }
    } catch (e: Exception) { Log.w("Nav", "leggi foto: $e"); null }
}

@Composable
fun FotoVista(f: FotoPunto, lato: Int, mod: Modifier, scala: ContentScale) {
    val c = LocalContext.current
    val b by produceState<Bitmap?>(null, f.id) { value = withContext(Dispatchers.IO) { Foto.leggi(Foto.file(c, f), lato) } }
    Box(mod.background(Carta2), contentAlignment = Alignment.Center) {
        b?.let { Image(it.asImageBitmap(), "Foto del ${Azioni.data(f.id)}", Modifier.fillMaxSize(), contentScale = scala) }
    }
}

@Composable
fun FotoDialog() {
    val f = Foto.aperta ?: return
    val c = LocalContext.current
    var sicuro by remember(f.id) { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { Foto.aperta = null },
        title = { Text(f.segn?.let { "${it.e} ${it.nome}" } ?: "📷 Foto", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FotoVista(f, 1200, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(18.dp)), ContentScale.Fit)
                Text(f.via ?: "Punto salvato sulla mappa", color = Testo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(Azioni.data(f.id), color = Grigio, fontSize = 13.sp)
                Tasto("📤 Manda la foto", "Manda la foto", Modifier.fillMaxWidth(), Primo) { Foto.manda(c, f) }
                Tasto("🧭 Portami qui", "Portami dove ho fatto la foto", Modifier.fillMaxWidth()) {
                    Foto.aperta = null; Vista.pannello = null; Vista.scelto = null; Vista.tocco = null; Guida.calcola(Luogo(f.via ?: "Foto", "", f.lat, f.lon, "📷"))
                }
                Tasto(if (sicuro) "Tocca ancora per eliminarla" else "🗑️ Elimina", "Elimina la foto", Modifier.fillMaxWidth(), if (sicuro) Rosso else Carta2) { if (sicuro) Foto.togli(c, f) else sicuro = true }
            }
        },
        confirmButton = { TextButton({ Foto.aperta = null }) { Text("Chiudi") } })
}

@Composable
fun FotoPannello(act: MainActivity) {
    Pannello("📷 Le mie foto") {
        Tasto("📷 Scatta una foto qui", "Scatta una foto qui", Modifier.fillMaxWidth(), Primo) { act.fotografa(null) }
        Spacer(Modifier.height(8.dp))
        val l = Foto.tutte
        if (l.isEmpty()) Text("Ancora nessuna foto. Quelle che scatti restano sul tuo telefono, segnate sulla mappa nel punto dove le hai fatte.", color = Grigio, modifier = Modifier.padding(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(l, key = { it.id }) { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Carta).clickable { Foto.aperta = f }
                    .semantics { contentDescription = "Apri la foto" }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    FotoVista(f, 200, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)), ContentScale.Crop)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text((f.segn?.let { "${it.e} ${it.nome} · " } ?: "") + (f.via ?: "Punto sulla mappa"), color = Testo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text(Azioni.data(f.id), color = Grigio, fontSize = 12.sp)
                    }
                    Tasto("🗺️", "Vedi la foto sulla mappa", col = Carta2) { Vista.pannello = null; Vista.segui = false; Vista.vaiA = GeoPoint(f.lat, f.lon) }
                }
            }
        }
    }
}
