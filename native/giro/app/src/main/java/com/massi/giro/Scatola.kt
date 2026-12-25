package com.massi.giro

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/* ===== la scatola nera del giro: soste da sole, parcheggio, foto, video, audio e note con ora e posto ===== */

/** t: foto | video | audio | nota | parcheggio. file = id della foto (cartella foto) oppure nome del file (cartella memorie) */
class Mem(var t: String = "nota", var ts: Long = 0L, var lat: Double? = null, var lon: Double? = null, var file: String? = null, var testo: String? = null, var sec: Int? = null)

/** fermo nello stesso posto dalle "da" alle "a" */
class Sosta(var lat: Double = 0.0, var lon: Double = 0.0, var da: Long = 0L, var a: Long = 0L)

val MEM = mapOf("foto" to ("📷" to "Foto"), "video" to ("🎬" to "Video"), "audio" to ("🎤" to "Nota a voce"), "nota" to ("📝" to "Nota"), "parcheggio" to ("🅿️" to "Parcheggio"))

object Scatola {
    const val METRI = 35.0
    const val MINIMO = 3 * 60_000L
    val dir: File get() = File(Store.app.filesDir, "memorie").apply { mkdirs() }
    fun file(n: String) = File(dir, n)

    /** Chiamata a ogni posizione. La sosta si scrive quando si riparte: da fermi il GPS non manda niente. */
    fun passo(g: Giro, lat: Double, lon: Double, ora: Long): Boolean {
        val f = g.fermo
        if (f == null) { g.fermo = Sosta(lat, lon, ora, ora); return false }
        if (dist(f.lat, f.lon, lat, lon) <= METRI) { f.a = ora; return false }
        g.fermo = Sosta(lat, lon, ora, ora)
        return chiudi(g, f, ora)
    }
    private fun chiudi(g: Giro, f: Sosta, ora: Long): Boolean {
        if (ora - f.da < MINIMO) return false
        f.a = ora; (g.soste ?: mutableListOf<Sosta>().also { g.soste = it }).add(f); return true
    }
    fun fine(g: Giro) { g.fermo?.let { chiudi(g, it, System.currentTimeMillis()) }; g.fermo = null }

    fun aggiungi(t: String, file: String? = null, testo: String? = null, sec: Int? = null): Boolean {
        val g = Store.raccogli()
        val p = Store.qui()
        (g.mem ?: mutableListOf<Mem>().also { g.mem = it }).add(Mem(t, System.currentTimeMillis(), p?.lat, p?.lon, file, testo, sec))
        Store.save(); Store.vib(longArrayOf(0, 40))
        Ui.toast("${MEM[t]?.first} ${MEM[t]?.second}: salvato" + if (p == null) " (senza GPS)" else "")
        return true
    }
    fun via(m: Mem) { m.file?.let { if (m.t == "foto") Store.fotoFile(it).delete() else file(it).delete() } }
    fun togli(m: Mem) { via(m); Store.tutti().forEach { g -> g.mem?.removeAll { it === m } }; Store.save() }
    fun svuota(g: Giro) { g.mem?.forEach { via(it) } }

    /** Tutto il giro in un file solo: percorso, resoconto, diario, foto, video e audio. */
    suspend fun pacco(ctx: Context, g: Giro): File? = withContext(Dispatchers.IO) {
        try {
            val nome = "Giro ${g.mat} ${g.com} ${dataBreve(g.inizio).replace("/", "-")}".replace(Regex("[^\\w\\- ]+"), "").trim().replace(Regex(" +"), "_")
            val out = File(ctx.cacheDir, "$nome.zip")
            ZipOutputStream(out.outputStream().buffered()).use { z ->
                val messi = HashSet<String>()
                fun metti(n: String, f: File) { if (f.exists() && messi.add(n)) { z.putNextEntry(ZipEntry(n)); f.inputStream().use { it.copyTo(z) }; z.closeEntry() } }
                fun scrivi(n: String, t: String) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
                scrivi("resoconto.txt", Azioni.testo(g)); scrivi("diario.txt", righe(g).joinToString("\n") { "${ora(it.ts)}  ${it.testo}" + (if (it.lat != null) "\n       https://maps.google.com/?q=${it.lat},${it.lon}" else "") })
                Azioni.fileGpx(ctx, g)?.let { metti("percorso.gpx", it) }
                g.ev.forEach { e -> e.f().forEachIndexed { i, id -> metti("foto/${ora(e.ts).replace(":", "-")}_segnalazione_${id.takeLast(5)}_${i + 1}.jpg", Store.fotoFile(id)) } }
                g.mem?.forEach { m -> m.file?.let { n -> val q = ora(m.ts).replace(":", "-"); if (m.t == "foto") metti("foto/${q}_${n.takeLast(6)}.jpg", Store.fotoFile(n)) else metti("${m.t}/${q}_$n", file(n)) } }
            }
            out
        } catch (_: Exception) { null }
    }
    fun manda(ctx: Context, f: File, g: Giro) {
        val i = Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, Azioni.uri(ctx, f)).putExtra(Intent.EXTRA_SUBJECT, "Giro ${g.mat} ${g.com}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(Intent.createChooser(i, "Salva o manda tutto il giro")) } catch (_: Exception) { Ui.toast("Non riesco a condividere") }
    }

    class Riga(val ts: Long, val testo: String, val lat: Double? = null, val lon: Double? = null, val mem: Mem? = null, val foto: List<String> = emptyList())
    /** il giro minuto per minuto */
    fun righe(g: Giro): List<Riga> {
        val l = if (g.com == Store.FUORI) mutableListOf() else mutableListOf(Riga(g.inizio, "▶️ Inizio giro ${g.mat}, ${g.com}"))
        g.ev.forEach { e -> l += Riga(e.ts, "${tipo(e.k).e} ${tipo(e.k).t}" + (if (e.q() > 1) " ×${e.q()}" else "") + (e.ind?.let { ", $it" } ?: "") + (e.nota?.let { " · $it" } ?: "") + (if (e.risolto != null) " · ✔ risolto" else ""), e.lat, e.lon, foto = e.f()) }
        g.soste?.forEach { s -> l += Riga(s.da, "⏱️ Fermo ${hm(((s.a - s.da) / 60000).toInt())}, fino alle ${ora(s.a)}", s.lat, s.lon) }
        g.pause?.forEach { p -> l += Riga(p[0], "⏸ Pausa di ${hm(((p[1] - p[0]) / 60000).toInt())}") }
        g.mem?.forEach { m -> l += Riga(m.ts, "${MEM[m.t]?.first ?: "📝"} ${MEM[m.t]?.second ?: "Nota"}" + (m.sec?.let { " di $it secondi" } ?: "") + (m.testo?.let { ": $it" } ?: ""), m.lat, m.lon, m, if (m.t == "foto") listOfNotNull(m.file) else emptyList()) }
        if (g.com != Store.FUORI) g.fine?.let { l += Riga(it, "🏁 Fine giro, ${f1(g.km())} km") }
        return l.sortedBy { it.ts }
    }

    // ---------- registratore e ascolto ----------
    var registra by mutableStateOf<Long?>(null)
    private var rec: MediaRecorder? = null; private var nome = ""
    fun avviaAudio(ctx: Context) {
        zitto(); nome = "a${System.currentTimeMillis()}.m4a"
        try {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
            rec = r
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64000); r.setAudioSamplingRate(44100); r.setOutputFile(file(nome).path); r.prepare(); r.start()
            registra = System.currentTimeMillis()
        } catch (_: Exception) { rec?.release(); rec = null; registra = null; file(nome).delete(); Ui.toast("Il microfono è occupato: riprova") }
    }
    fun fermaAudio() {
        val da = registra ?: return; registra = null
        val ok = try { rec?.stop(); true } catch (_: Exception) { false }
        rec?.release(); rec = null
        if (!ok || !aggiungi("audio", nome, sec = ((System.currentTimeMillis() - da) / 1000).toInt())) file(nome).delete()
    }
    var suona by mutableStateOf<String?>(null)
    private var mp: MediaPlayer? = null
    fun zitto() { mp?.release(); mp = null; suona = null }
    fun ascolta(n: String) {
        if (suona == n) { zitto(); return }
        zitto()
        try { mp = MediaPlayer().apply { setDataSource(file(n).path); setOnCompletionListener { zitto() }; prepare(); start() }; suona = n } catch (_: Exception) { zitto(); Ui.toast("Audio non leggibile") }
    }
    fun apriVideo(ctx: Context, n: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Azioni.uri(ctx, file(n)), "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } catch (_: Exception) { Ui.toast("Nessuna app apre il video") }
    }
}

/* i tasti durante il giro */
@Composable
fun TastiMemoria() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var video by rememberSaveable { mutableStateOf("") }
    var nota by remember { mutableStateOf(false) }
    val camFile = remember { File(ctx.cacheDir, "memoria.jpg") }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) scope.launch { val id = Azioni.importaFoto(ctx, Azioni.uri(ctx, camFile)); if (id == null) Ui.toast("Foto non letta, riprova") else if (!Scatola.aggiungi("foto", id)) Store.fotoFile(id).delete() }
    }
    val vid = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { _ ->
        // alcune fotocamere rispondono "no" anche se il video c'è: conta il file
        val f = Scatola.file(video); if (video.isNotBlank() && f.length() > 0) { if (!Scatola.aggiungi("video", video)) f.delete() } else f.delete(); video = ""
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) Scatola.avviaAudio(ctx) else Ui.toast("Senza microfono non registro") }
    DisposableEffect(Unit) { onDispose { Scatola.fermaAudio() } }
    Titolo2(if (Store.d.cur != null) "Ricordi del giro" else "Foto, video e note, anche senza giro")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bottone("📷 Foto", Modifier.weight(1f)) { try { cam.launch(Azioni.uri(ctx, camFile)) } catch (_: Exception) { Ui.toast("Fotocamera non disponibile") } }
        Bottone("🎬 Video", Modifier.weight(1f)) { video = "v${System.currentTimeMillis()}.mp4"; try { vid.launch(Azioni.uri(ctx, Scatola.file(video))) } catch (_: Exception) { Ui.toast("Fotocamera non disponibile") } }
    }
    val da = Scatola.registra
    if (da != null) {
        var ora by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(da) { while (true) { delay(500); ora = System.currentTimeMillis(); if (ora - da > 5 * 60_000) Scatola.fermaAudio() } }
        Grande("■  Registro… ${maxOf(0L, (ora - da) / 1000)} s, tocca per salvare", col = Rosso) { Scatola.fermaAudio() }
    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bottone("🎤 Voce", Modifier.weight(1f)) { if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) Scatola.avviaAudio(ctx) else mic.launch(Manifest.permission.RECORD_AUDIO) }
        Bottone("📝 Nota", Modifier.weight(1f)) { nota = true }
        Bottone("🅿️ Qui", Modifier.weight(1f).semantics { contentDescription = "Parcheggio qui" }) { Scatola.aggiungi("parcheggio") }
    }
    if (nota) {
        var t by rememberSaveable { mutableStateOf("") }
        AlertDialog({ nota = false }, title = { Text("📝 Nota") }, text = { Campo("Cosa vuoi ricordare", t, righe = 3) { t = it } },
            confirmButton = { TextButton({ if (t.isNotBlank()) Scatola.aggiungi("nota", testo = t.trim()); nota = false }) { Text("Salva", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ nota = false }) { Text("Annulla") } })
    }
}

/* un tasto solo: apre la fotocamera e mette la foto nell'album con ora e posto */
@Composable
fun TastoFoto(mod: Modifier = Modifier, testo: String = "📷 Scatta una foto") {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val f = remember { File(ctx.cacheDir, "memoria.jpg") }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) scope.launch { val id = Azioni.importaFoto(ctx, Azioni.uri(ctx, f)); if (id == null) Ui.toast("Foto non letta, riprova") else if (!Scatola.aggiungi("foto", id)) Store.fotoFile(id).delete() }
    }
    fun scatta() { try { cam.launch(Azioni.uri(ctx, f)) } catch (_: Exception) { Ui.toast("Fotocamera non disponibile") } }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { scatta() }
    Bottone(testo, mod, col = MaterialTheme.colorScheme.primary) {
        if (MainActivity.puoPosizione(ctx)) scatta() else perm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}

/* tiene pronta la posizione mentre la scheda è aperta, senza chiedere niente se il permesso non c'è */
@Composable
fun PosizionePronta(act: MainActivity) {
    DisposableEffect(Unit) { if (MainActivity.puoPosizione(act)) act.seguiPosizione { }; onDispose { act.fermaPosizione() } }
}

@Composable
fun DiarioAlbum() {
    var d by rememberSaveable { mutableStateOf(false) }; var a by rememberSaveable { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bottone("📔 Diario", Modifier.weight(1f), col = MaterialTheme.colorScheme.primary) { d = true }
        Bottone("🖼️ Album", Modifier.weight(1f), col = MaterialTheme.colorScheme.primary) { a = true }
    }
    if (d) Pieno("📔 Diario", { d = false; Scatola.zitto() }) { Diario() }
    if (a) Pieno("🖼️ Album", { a = false }) { Album() }
}

@Composable
private fun Pieno(titolo: String, chiudi: () -> Unit, dentro: @Composable () -> Unit) {
    Dialog(chiudi, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 14.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(titolo, Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    TextButton(chiudi) { Text("Chiudi", fontWeight = FontWeight.Bold) }
                }
                dentro()
            }
        }
    }
}

@Composable
private fun Diario() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v = Store.ver.intValue
    val giri = remember(v) { Store.tutti().asReversed().take(60) }
    var aperto by remember { mutableStateOf(giri.firstOrNull()?.id) }
    var prepara by remember { mutableStateOf(false) }
    if (giri.isEmpty()) { Piccolo("Ancora vuoto: inizia un giro e il diario si scrive da solo."); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        giri.forEach { g ->
            item(key = "g${g.id}") {
                Riquadro(Modifier.clickable { aperto = if (aperto == g.id) null else g.id }) {
                    Text("${giorno(g.inizio)} · ${g.mat}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Piccolo("${g.com} · ${hm(g.durMin())} · ${f1(g.km())} km · ${g.ev.size} segnalazioni · ${g.soste?.size ?: 0} soste · ${g.mem?.size ?: 0} ricordi")
                    if (aperto == g.id) {
                        Scatola.righe(g).forEach { r ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ora(r.ts), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(44.dp))
                                Text(r.testo, Modifier.weight(1f), fontSize = 14.5.sp)
                                r.foto.firstOrNull()?.let { Foto(it, 44.dp) }
                                val m = r.mem
                                if (m?.t == "audio" && m.file != null) TextButton({ Scatola.ascolta(m.file!!) }) { Text(if (Scatola.suona == m.file) "■" else "▶", Modifier.semantics { contentDescription = "Ascolta" }, fontSize = 18.sp) }
                                if (m?.t == "video" && m.file != null) TextButton({ Scatola.apriVideo(ctx, m.file!!) }) { Text("▶", Modifier.semantics { contentDescription = "Guarda il video" }, fontSize = 18.sp) }
                                if (r.lat != null) TextButton({ Azioni.apri(ctx, "geo:${r.lat},${r.lon}?q=${r.lat},${r.lon}") }, contentPadding = PaddingValues(4.dp)) { Text("📍", Modifier.semantics { contentDescription = "Apri sulla mappa" }) }
                                if (m != null) TextButton({ Ui.chiedi("Eliminare questo ricordo?") { Scatola.togli(m) } }, contentPadding = PaddingValues(4.dp)) { Text("✕", Modifier.semantics { contentDescription = "Elimina" }) }
                            }
                        }
                        Bottone(if (prepara) "Preparo il file…" else "📦 Tutto il giro in un file", Modifier.fillMaxWidth(), enabled = !prepara) {
                            prepara = true
                            scope.launch { val f = Scatola.pacco(ctx, g); prepara = false; if (f == null) Ui.toast("File non creato: controlla lo spazio libero") else Scatola.manda(ctx, f, g) }
                        }
                        Piccolo("Dentro ci sono percorso GPX per OsmAnd, resoconto, diario, foto, video e audio.")
                    }
                }
            }
        }
    }
}

private class Scatto(val ts: Long, val file: String, val video: Boolean, val testo: String)

@Composable
private fun Immagine(s: Scatto, grande: Boolean, mod: Modifier) {
    val b by produceState<ImageBitmap?>(null, s.file, grande) {
        value = withContext(Dispatchers.IO) {
            try {
                if (s.video) { val r = MediaMetadataRetriever(); try { r.setDataSource(Scatola.file(s.file).path); r.getFrameAtTime(0)?.let { x -> val k = (if (grande) 1200f else 360f) / maxOf(x.width, x.height); if (k < 1) Bitmap.createScaledBitmap(x, (x.width * k).toInt(), (x.height * k).toInt(), true) else x }?.asImageBitmap() } finally { r.release() } }
                else BitmapFactory.decodeFile(Store.fotoFile(s.file).path, BitmapFactory.Options().apply { inSampleSize = if (grande) 1 else 4 })?.asImageBitmap()
            } catch (_: Exception) { null }
        }
    }
    Box(mod, contentAlignment = Alignment.Center) {
        b?.let { Image(it, s.testo, Modifier.fillMaxSize(), contentScale = if (grande) ContentScale.Fit else ContentScale.Crop) }
        if (s.video) Text("▶", fontSize = if (grande) 64.sp else 28.sp, color = Color.White)
    }
}

@Composable
private fun Album() {
    val ctx = LocalContext.current
    val v = Store.ver.intValue
    val l = remember(v) {
        Store.tutti().flatMap { g ->
            g.ev.flatMap { e -> e.f().map { Scatto(e.ts, it, false, "${tipo(e.k).t}, ${e.ind ?: g.com}") } } +
                (g.mem ?: emptyList<Mem>()).filter { it.file != null && (it.t == "foto" || it.t == "video") }.map { Scatto(it.ts, it.file!!, it.t == "video", "${g.mat}, ${g.com}") }
        }.sortedByDescending { it.ts }
    }
    var da by remember { mutableStateOf<Int?>(null) }
    if (l.isEmpty()) { Piccolo("Qui trovi le foto e i video. Tocca 📷 Foto o 🎬 Video, anche senza un giro in corso."); return }
    LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
        items(l.size) { i -> Immagine(l[i], false, Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { da = i }) }
    }
    da?.let { inizio ->
        Dialog({ da = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
                // si scorre col dito: la foto accanto spunta dal bordo
                val st = rememberPagerState(initialPage = inizio.coerceIn(0, l.size - 1)) { l.size }
                HorizontalPager(st, Modifier.fillMaxSize().padding(top = 56.dp, bottom = 70.dp), contentPadding = PaddingValues(horizontal = 26.dp), pageSpacing = 12.dp) { i ->
                    val s = l[i]; Immagine(s, true, Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).clickable(enabled = s.video) { Scatola.apriVideo(ctx, s.file) })
                }
                val s = l[st.currentPage.coerceIn(0, l.size - 1)]
                TextButton({ da = null }, Modifier.align(Alignment.TopEnd).padding(8.dp)) { Text("Chiudi", color = Color.White, fontWeight = FontWeight.Bold) }
                Text("${st.currentPage + 1} di ${l.size}", Modifier.align(Alignment.TopStart).padding(18.dp), color = Color.White)
                Text("${giorno(s.ts)} ore ${ora(s.ts)} · ${s.testo}", Modifier.align(Alignment.BottomCenter).padding(18.dp), color = Color.White, fontSize = 14.sp)
            }
        }
    }
}
