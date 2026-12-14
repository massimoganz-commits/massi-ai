package com.massi.miao

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/* risultati che restano mentre cambi scheda */
object Ris {
    var audio by mutableStateOf<Esito?>(null)
    var frase by mutableStateOf("")
    var consiglio by mutableStateOf<String?>(null)
    var pensa by mutableStateOf(false)
    var nienteSentito by mutableStateOf(false)
    var foto by mutableStateOf<ImageBitmap?>(null)
    var fotoTesto by mutableStateOf<FotoRis?>(null)
    var leggoFoto by mutableStateOf(false)
}

data class FotoRis(val gatto: Boolean, val emoji: String, val stato: String, val frase: String, val segnali: List<String>, val consiglio: String, val errore: String? = null)

@Composable
fun AscoltaTab(act: MainActivity) {
    val sel = Store.d.sel
    val col = hex(Store.colore(sel))
    fun avvia() = act.conMicrofono {
        Voce.zitto(); Ris.audio = null; Ris.consiglio = null; Ris.nienteSentito = false
        act.lancia {
            val fr = Ascolto.registra()
            if (fr == null) { Ui.toast("Non riesco a usare il microfono"); return@lancia }
            val e = Ascolto.capisci(fr)
            if (e == null) { Ris.nienteSentito = true; return@lancia }
            val s = SIG[e.k]!!
            Ris.audio = e; Ris.frase = s.f.random()
            Store.annota("a", s.e, s.t, Ris.frase); Voce.parla(Ris.frase)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(250.dp).clip(RoundedCornerShape(125.dp)).clickable { if (Ascolto.attivo) Ascolto.ferma = true else avvia() }, contentAlignment = Alignment.Center) {
            Muso(col, Ascolto.attivo, Ascolto.livello, Modifier.size(230.dp))
        }
        Text(if (Ascolto.attivo) "Ti ascolto…" else "Tocca il muso", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = C.testo)
        Piccolo(if (Ascolto.attivo) "Tocca di nuovo per fermare (massimo 6 secondi)" else "e avvicina il telefono mentre $sel miagola")
        if (Ascolto.attivo) Onda(Ascolto.onda, Modifier.fillMaxWidth().height(70.dp))

        if (Ris.nienteSentito) Riquadro {
            Text("Non ho sentito bene.", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Piccolo("Avvicina il telefono a $sel e tocca il muso quando sta per miagolare.")
        }
        Ris.audio?.let { e ->
            val s = SIG[e.k]!!
            Riquadro(bordo = C.giallo.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.e, fontSize = 38.sp)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(s.t, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        val n = maxOf(1, Math.round(e.c * 5).toInt())
                        Text("🐾".repeat(n) + "  " + "sicuro al ${Math.round(e.c * 100)}%", fontSize = 13.sp, color = C.mut)
                    }
                }
                Text("“${Ris.frase}”", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.giallo, fontStyle = FontStyle.Italic, lineHeight = 28.sp)
                Piccolo(s.s)
                val m = e.m
                Piccolo("Durata ${m.dur} s" + (if (m.pitch > 0) ", tono ${m.pitch} Hz " + (if (m.pend > 0.08) "che sale" else if (m.pend < -0.08) "che scende" else "piatto") else ""), C.mut.copy(alpha = 0.7f))
                Ris.consiglio?.let { Text("💡 $it", fontSize = 15.sp, color = C.verde, lineHeight = 21.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("🔊 Leggi", Modifier.weight(1f)) { Voce.parla(Ris.frase) }
                    if (Ris.consiglio == null) Bottone(if (Ris.pensa) "Penso…" else "✨ Traduzione simpatica", Modifier.weight(1.6f), prim = true) {
                        if (Ris.pensa) return@Bottone
                        Ris.pensa = true
                        act.lancia {
                            val j = Gemini.chiedi(
                                "Gatto di nome $sel. Ho analizzato il suo verso: durata ${m.dur} s, tono medio ${m.pitch} Hz, variazione del tono ${m.pend}, quota intonata ${m.voce}, bassi ${m.bassi}, acuti ${m.acuti}, rumore ${m.rumore}, pezzi ${m.pezzi}. Interpretazione di base: ${s.t}.",
                                "Sei un esperto di comportamento felino simpatico. Rispondi SOLO in JSON {\"frase\":\"cosa direbbe il gatto in prima persona, in italiano, max 20 parole, divertente ma coerente\",\"consiglio\":\"cosa fare adesso, max 25 parole\"}.")
                            Ris.pensa = false
                            if (j == null) Ui.toast("Serve internet, riprova tra poco")
                            else { Ris.frase = j.optString("frase", Ris.frase); Ris.consiglio = j.optString("consiglio"); Voce.parla(Ris.frase); Store.annota("a", s.e, s.t, Ris.frase) }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("📷 Leggi il corpo da una foto", Modifier.weight(1.5f)) { fotoGatto(act, true) }
            Bottone("🖼️ Galleria", Modifier.weight(1f)) { fotoGatto(act, false) }
        }
        Ris.foto?.let { Image(it, null, Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop) }
        if (Ris.leggoFoto) Riquadro { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), color = C.giallo, strokeWidth = 3.dp); Text("   Guardo orecchie, coda e occhi…", fontWeight = FontWeight.Bold) } }
        Ris.fotoTesto?.let { f ->
            Riquadro(bordo = C.giallo.copy(alpha = 0.5f)) {
                if (f.errore != null) { Text(f.errore, fontSize = 18.sp, fontWeight = FontWeight.Bold); return@Riquadro }
                if (!f.gatto) { Text("Qui non vedo un gatto.", fontSize = 18.sp, fontWeight = FontWeight.Bold); Piccolo("Rifai la foto con il gatto ben inquadrato, muso e coda se puoi."); return@Riquadro }
                Row(verticalAlignment = Alignment.CenterVertically) { Text(f.emoji, fontSize = 38.sp); Text("  " + f.stato, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                Text("“${f.frase}”", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.giallo, fontStyle = FontStyle.Italic, lineHeight = 28.sp)
                if (f.segnali.isNotEmpty()) Piccolo("Ho notato: " + f.segnali.joinToString(", ") + ".")
                Text("💡 ${f.consiglio}", fontSize = 15.sp, color = C.verde, lineHeight = 21.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("🔊 Leggi", Modifier.weight(1f)) { Voce.parla(f.frase) }
                    Bottone("↗ Condividi", Modifier.weight(1f)) { act.condividi("🐱 $sel dice: “${f.frase}”\n(${f.stato}) — tradotto con Miao") }
                }
            }
        }
        Piccolo("Miao usa quello che dicono gli studi sui gatti: tono che sale o scende, durata, fusa, soffio. È un aiuto per capirli, non una traduzione parola per parola. Il miagolio resta sul telefono; la foto viene letta da Gemini.", C.mut.copy(alpha = 0.7f))
    }
}

private fun fotoGatto(act: MainActivity, camera: Boolean) {
    act.foto(camera) { u: Uri? ->
        if (u == null) return@foto
        val sel = Store.d.sel
        Ris.fotoTesto = null; Ris.leggoFoto = true
        act.lancia {
            val b64 = Gemini.base64(act, u)
            Ris.foto = try { b64?.let { val by = android.util.Base64.decode(it, 0); BitmapFactory.decodeByteArray(by, 0, by.size)?.asImageBitmap() } } catch (_: Exception) { null }
            val j = if (b64 == null) null else Gemini.chiedi("Questo è il mio gatto $sel. Cosa prova e cosa vuole?",
                "Sei un esperto di linguaggio del corpo dei gatti. Guarda la foto: orecchie, occhi/pupille, baffi, coda, postura, contesto. Rispondi SOLO in JSON: {\"gatto\":true/false (c'è un gatto?),\"emoji\":\"una emoji\",\"stato\":\"stato d'animo in 3-6 parole\",\"frase\":\"cosa direbbe il gatto in prima persona, italiano, max 18 parole, simpatica\",\"segnali\":[\"3 segnali visti, brevi\"],\"consiglio\":\"cosa fare, max 25 parole\"}", b64)
            Ris.leggoFoto = false
            Ris.fotoTesto = if (j == null) FotoRis(false, "", "", "", emptyList(), "", "Foto non letta: serve internet. Riprova.")
            else {
                val seg = j.optJSONArray("segnali")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
                FotoRis(j.optBoolean("gatto", true), j.optString("emoji", "🐱"), j.optString("stato"), j.optString("frase"), seg, j.optString("consiglio"))
            }
            Ris.fotoTesto?.takeIf { it.gatto && it.errore == null }?.let { Store.annota("f", it.emoji, it.stato, it.frase); Voce.parla(it.frase) }
        }
    }
}

@Composable
fun DiarioTab(act: MainActivity) {
    Store.ver.intValue
    val sel = Store.d.sel
    val l = Store.d.diario.filter { it.g == sel }.reversed()
    val f = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", ITL)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 30.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Titolo("Cosa ha detto $sel")
        if (l.isEmpty()) Riquadro { Piccolo("Ancora niente: vai su Ascolta e tocca il muso quando $sel miagola.") }
        else {
            // riassunto: cosa dice più spesso
            val top = l.groupingBy { it.t }.eachCount().entries.sortedByDescending { it.value }.take(3)
            Riquadro {
                Text("In breve", fontWeight = FontWeight.Bold)
                top.forEach { (t, n) -> Text("${l.first { it.t == t }.e}  $t  ·  $n ${if (n == 1) "volta" else "volte"}", fontSize = 15.sp) }
            }
            l.take(60).forEach { d ->
                Riquadro {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(d.e, fontSize = 28.sp)
                        Column(Modifier.padding(start = 10.dp).weight(1f)) {
                            Text("“${d.f}”", fontSize = 16.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
                            Piccolo("${d.t}, ${if (d.k == "f") "dalla foto" else "dal miagolio"} · ${Instant.ofEpochMilli(d.ts).atZone(ZoneId.systemDefault()).format(f)}")
                        }
                    }
                }
            }
            Bottone("↗ Condividi il diario", Modifier.fillMaxWidth()) {
                act.condividi("📖 Diario di $sel (Miao)\n\n" + l.take(20).joinToString("\n") { "${it.e} ${Instant.ofEpochMilli(it.ts).atZone(ZoneId.systemDefault()).format(f)}: “${it.f}”" })
            }
            TextButton({ Ui.chiedi("Cancellare il diario di $sel?") { Store.d.diario.removeAll { it.g == sel }; Store.salva() } }) { Text("Cancella il diario", color = C.rosso) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedaTab() {
    Store.ver.intValue
    val sel = Store.d.sel
    val s = Store.scheda(sel)
    val ctx = LocalContext.current
    fun cambia(fn: Scheda.() -> Unit) { s.fn(); Store.salva(); Avvisi.programma() }
    key(sel) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 30.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Titolo("La scheda di $sel")
            val (gl, lim) = Store.giorniLettiera(sel)
            val tardi = gl != null && gl >= lim
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Rapido("🧺", "Ho pulito la lettiera", if (s.ultLet == null) "Mai segnata" else "Pulita ${Store.fa(s.ultLet)}" + (if (tardi) ": è ora!" else ""), tardi, Modifier.weight(1f)) {
                    cambia { ultLet = System.currentTimeMillis() }; Ui.toast("🧺 Lettiera segnata")
                }
                Rapido("🍽️", "Ha mangiato", if (s.ultPap == null) "Mai segnato" else "Ultima pappa ${Store.fa(s.ultPap)}", false, Modifier.weight(1f)) {
                    cambia { ultPap = System.currentTimeMillis() }; Ui.toast("🍽️ Pappa segnata")
                }
            }
            s.vacc?.takeIf { it.isNotBlank() }?.let {
                val gg = try { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it)) } catch (_: Exception) { null }
                if (gg != null && gg in 0L..14L) Riquadro(bordo = C.giallo) { Text("💉 Vaccino o controllo ${if (gg == 0L) "oggi" else if (gg == 1L) "domani" else "tra $gg giorni"}", fontWeight = FontWeight.Bold, color = C.giallo) }
            }
            Riquadro {
                Text("🍽️ Cibo", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Campo("Cibo preferito", s.cibo, "es. umido al tonno") { v -> cambia { cibo = v } }
                Campo("Cibi che non mangia", s.noCibo, "es. pollo secco") { v -> cambia { noCibo = v } }
                Campo("Orari dei pasti", s.pasti, "es. 7:00 e 19:00") { v -> cambia { pasti = v } }
                Campo("Quanto mangia", s.dose, "es. 1 bustina + 40 g crocchette") { v -> cambia { dose = v } }
            }
            Riquadro {
                Text("🧺 Lettiera", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LETTIERE.forEach { t -> Scelta(t, s.lettiera == t) { cambia { lettiera = t } } }
                }
                Piccolo("Pulizia")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OGNI_LET.keys.forEach { t -> Scelta(t, s.ogniLet == t) { cambia { ogniLet = t } } }
                }
            }
            Riquadro {
                Text("🩺 Salute", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Campo("Peso (kg)", s.peso, "es. 4,8") { v -> cambia { peso = v } }
                DataCampo("Nato il", s.nascita, ctx) { v -> cambia { nascita = v } }
                Campo("Veterinario", s.vet, "nome e telefono") { v -> cambia { vet = v } }
                DataCampo("Prossimo vaccino o controllo", s.vacc, ctx) { v -> cambia { vacc = v } }
                Piccolo("Ti avviso sul telefono una settimana prima, e quando la lettiera va pulita.")
            }
            Riquadro {
                Text("🧶 Carattere", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Campo("Giochi preferiti", s.gioco, "es. bastoncino con piume") { v -> cambia { gioco = v } }
                Campo("Note e manie", s.note, "es. ha paura dell'aspirapolvere", righe = 3) { v -> cambia { note = v } }
            }
        }
    }
}

@Composable
private fun Rapido(ic: String, t: String, sotto: String, alt: Boolean, mod: Modifier, fn: () -> Unit) {
    Surface(mod.clip(RoundedCornerShape(20.dp)).clickable(onClick = fn), shape = RoundedCornerShape(20.dp), color = C.card,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (alt) C.rosso else C.linea)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(ic, fontSize = 28.sp); Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(sotto, fontSize = 12.5.sp, color = if (alt) C.rosso else C.mut, fontWeight = if (alt) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
private fun Scelta(t: String, on: Boolean, fn: () -> Unit) {
    Surface(Modifier.clip(RoundedCornerShape(50)).clickable(onClick = fn), shape = RoundedCornerShape(50), color = if (on) C.giallo else C.card2, contentColor = if (on) C.fondo else C.testo) {
        Text(t, Modifier.padding(horizontal = 13.dp, vertical = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Campo(l: String, v: String?, ph: String, righe: Int = 1, fn: (String) -> Unit) {
    var t by remember { mutableStateOf(v ?: "") }
    OutlinedTextField(t, { t = it.take(200); fn(t) }, Modifier.fillMaxWidth(), label = { Text(l) }, placeholder = { Text(ph) },
        singleLine = righe == 1, minLines = righe, shape = RoundedCornerShape(14.dp))
}

@Composable
private fun DataCampo(l: String, v: String?, ctx: android.content.Context, fn: (String?) -> Unit) {
    val d = try { v?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) } } catch (_: Exception) { null }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable {
            val x = d ?: LocalDate.now()
            DatePickerDialog(ctx, { _, y, m, g -> fn(LocalDate.of(y, m + 1, g).toString()) }, x.year, x.monthValue - 1, x.dayOfMonth).show()
        }.padding(vertical = 6.dp)) {
            Text(l, fontSize = 12.5.sp, color = C.mut)
            Text(d?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", ITL)) ?: "Tocca per scegliere", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (d == null) C.mut else C.testo)
        }
        if (d != null) TextButton({ fn(null) }) { Text("✕", color = C.mut) }
    }
}

private val DIZ = listOf(
    "Miagolio che sale ↗" to "Richiesta: cibo, attenzione, apri la porta", "Miagolio che scende ↘" to "Fastidio, disagio, \"non mi va\"",
    "Trillo corto \"brrrp\"" to "Saluto amichevole, \"seguimi\"", "Fusa" to "Contentezza (o si sta calmando)",
    "Soffio / ringhio" to "Paura, difesa: dagli spazio", "Versi veloci alla finestra" to "Eccitazione per una preda",
    "Coda dritta in su" to "Felice di vederti", "Coda gonfia" to "Spavento", "Orecchie indietro e piatte" to "Paura o rabbia",
    "Occhi socchiusi, battito lento" to "Fiducia: è il \"bacio\" dei gatti", "Pancia all'aria" to "Si fida, ma non sempre vuole carezze lì",
    "Impastare con le zampe" to "Si sente al sicuro, come da cucciolo",
)

@Composable
fun GuidaTab() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 30.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Titolo("Come parlano i gatti")
        DIZ.forEach { (a, b) -> Riquadro { Text(a, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.giallo); Text(b, fontSize = 15.sp) } }
        Titolo("Trucchi per una buona lettura")
        Riquadro {
            Piccolo("• Tieni il telefono a 30-50 cm dal gatto, in una stanza silenziosa.\n• Tocca il muso un attimo prima che miagoli: ascolto fino a 6 secondi.\n• Per le fusa appoggia il telefono vicino al gatto.\n• Nella foto inquadra muso, orecchie e coda.", C.testo)
        }
        Text("Miao nativa · Pandoro e Ultimo approvano", fontSize = 12.sp, color = C.mut, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
