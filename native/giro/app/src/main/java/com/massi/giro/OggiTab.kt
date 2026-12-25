package com.massi.giro

import android.Manifest
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/* Scheda "Oggi": timer del turno, voce, settimana, promemoria. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OggiTab(act: MainActivity, vaiAlGiro: () -> Unit) {
    Turni.ver.intValue
    Store.ver.intValue
    val oggi = oggiK()
    val g = Turni.g(oggi)
    val tm = Turni.d.timer
    var ora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tm?.start) { while (tm != null) { ora = System.currentTimeMillis(); delay(1000) } }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val impost = remember { mutableStateOf(false) }
    var portami by remember { mutableStateOf(false) }
    if (Store.d.cur == null) PosizionePronta(act)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Oggi", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Piccolo(giornoLungo(oggi))
            }
            TextButton({ impost.value = true }) { Text("⚙️", fontSize = 24.sp) }
        }

        // ===== timer del turno =====
        val sec = if (tm != null) ((ora - tm.start) / 1000).coerceAtLeast(0) else 0
        val straord = tm != null && sec / 60 > Turni.ore
        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
        ) {
            Box(
                Modifier.background(
                    Brush.linearGradient(
                        if (tm == null) listOf(Color(0xFF0F766E), Color(0xFF115E59))
                        else if (straord) listOf(Color(0xFFB45309), Color(0xFF92400E))
                        else listOf(Color(0xFF15803D), Color(0xFF166534)),
                    ),
                ).padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (tm == null) "Timer del turno" else "In turno dalle ${hhmm(tm.start)}" + if (straord) " · straordinario" else "",
                        color = Color.White.copy(alpha = .85f), fontSize = 14.sp,
                    )
                    Text(
                        String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60),
                        color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold,
                    )
                    if (tm != null) {
                        val pct = (sec / 60f / Turni.ore).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            { pct }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = Color.White, trackColor = Color.White.copy(alpha = .25f),
                        )
                        Text(
                            if (!straord) "Mancano ${hmm(Turni.ore - (sec / 60).toInt())} a fine turno (${hmm(Turni.ore)})"
                            else "Straordinario: ${hmm((sec / 60).toInt() - Turni.ore)}",
                            color = Color.White.copy(alpha = .9f), fontSize = 13.sp,
                        )
                    }
                    Button(
                        {
                            if (tm == null) {
                                if (Build.VERSION.SDK_INT >= 33 && !Avvisi.permesso()) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
                                Turni.timerAvvia(); Ui.toast("▶ Timer acceso: ti avviso a fine turno")
                            } else Ui.chiedi("Fermare il timer e segnare il turno?") { Ui.toast(Turni.timerFerma()) }
                        },
                        Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F3D38)),
                    ) { Text(if (tm == null) "▶  Inizia il turno" else "■  Fine turno", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                }
            }
        }

        // ===== voce e scorciatoie =====
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                { Turni.voce = true }, Modifier.weight(1f).heightIn(min = 64.dp), shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) { Text("🎤  Dimmi il turno", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
            OutlinedButton(
                vaiAlGiro, Modifier.weight(1f).heightIn(min = 64.dp), shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            ) {
                Text(if (Store.d.cur != null) "🚛  Giro in corso ›" else "🚛  Inizia un giro", fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TastoFoto(Modifier.weight(1f), "📷 Foto")
            Bottone("🧭 Portami", Modifier.weight(1f), col = MaterialTheme.colorScheme.primary) { portami = true }
        }
        if (portami) PortamiDialog { portami = false }

        // ===== come è segnato oggi =====
        Riquadro(Modifier.clickable { Turni.aperto = oggi }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(COL_TIPO[g?.t] ?: MaterialTheme.colorScheme.outline))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (g?.t.isNullOrEmpty()) "Oggi non è ancora segnato" else (NOMI[g!!.t] ?: "") + if (g.t == "L") " · ${hmm(Turni.lavorate(g))}" else "",
                    fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f),
                )
                Text("✏️", fontSize = 18.sp)
            }
            if (g != null && Turni.descr(g).isNotBlank()) Piccolo(Turni.descr(g))
            if (g?.t.isNullOrEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("L" to "✅ Lavoro ${hmm(Turni.ore)}", "F" to "🏖️ Ferie", "R" to "😴 Riposo", "P" to "📄 Permesso").forEach { (t, l) ->
                    AssistChip({ Turni.segnaTipo(oggi, t); Ui.toast("Oggi: ${NOMI[t]}") }, label = { Text(l, fontSize = 13.sp) })
                }
            }
        }

        // ===== giorno dimenticato =====
        Avvisi.daSegnare()?.let { k ->
            Surface(
                Modifier.fillMaxWidth().clickable { Turni.aperto = k }, shape = RoundedCornerShape(16.dp),
                color = Giallo.copy(alpha = .15f), border = BorderStroke(1.5.dp, Giallo),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📝 Ieri (${fmt(k, "EEEE d")}) non è segnato.", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton({ Turni.segnaTipo(k, "L"); Ui.toast("Ieri: lavoro ${hmm(Turni.ore)}") }) { Text("Lavoro") }
                    TextButton({ Turni.aperto = k }) { Text("Apri") }
                }
            }
        }

        // ===== la settimana =====
        Titolo2("Questa settimana")
        val lun = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -((get(Calendar.DAY_OF_WEEK) + 5) % 7)) }
        val sett = (0..6).map { i -> keyDi((lun.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }) }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            sett.forEach { k ->
                val gg = Turni.g(k)
                val c = COL_TIPO[gg?.t]
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(c ?: MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (k == oggi) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                        .clickable { Turni.aperto = k }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val fg = if (c != null) Color.White else MaterialTheme.colorScheme.onSurface
                    Text(fmt(k, "EEE").take(3), color = fg.copy(alpha = .8f), fontSize = 12.sp, maxLines = 1, softWrap = false)
                    Text(fmt(k, "d"), color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(if (gg?.t == "L") hmm(Turni.lavorate(gg)) else gg?.t?.let { NOMI[it]?.take(3) } ?: "·", color = fg, fontSize = 11.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false)
                }
            }
        }
        val oreSett = sett.sumOf { k -> Turni.g(k)?.let { Turni.lavorate(it) } ?: 0 }
        val strSett = sett.sumOf { k -> Turni.g(k)?.s ?: 0 }
        Piccolo("Settimana: ${hmm(oreSett)} di lavoro" + if (strSett > 0) " · straordinari ${hmm(strSett)}" else "")

        // ===== il mese in breve =====
        val cal = Calendar.getInstance()
        val gm = Turni.giorniMese(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        val ga = Turni.giorniAnno(cal.get(Calendar.YEAR))
        val fer = ga.count { it.second.t == "F" }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Riquadro(Modifier.weight(1f)) { Stretto("Ore del mese"); Text(hmm(gm.sumOf { Turni.lavorate(it.second) }), fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Riquadro(Modifier.weight(1f)) { Stretto("Straordinari"); Text(hmm(gm.sumOf { it.second.s ?: 0 }), fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Riquadro(Modifier.weight(1f)) { Stretto("Ferie restanti"); Text("${maxOf(0, Turni.d.conf.ferie - fer)}", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(10.dp))
    }
    if (impost.value) ImpostazioniDialog { impost.value = false }
}

/* ===== "Dimmi il turno" ===== */
@Composable
fun VoceDialog() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var testo by remember { mutableStateOf("") }
    var stato by remember { mutableStateOf("Parla: «ieri ho lavorato dalle 6 alle 12:20 a Casteggio col camion 12»") }
    var ris by remember { mutableStateOf<Capito?>(null) }
    var lavoro by remember { mutableStateOf(false) }
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t = TextToSpeech(ctx) { if (it == TextToSpeech.SUCCESS) { t?.language = Locale.ITALIAN; tts.value = t } }
        onDispose { try { t?.stop(); t?.shutdown() } catch (_: Exception) {} }
    }
    fun capisci() {
        val f = testo.trim()
        if (f.isEmpty()) return
        lavoro = true; stato = "Sto capendo…"
        scope.launch {
            val (r, fonte) = Voce.capisci(ctx, f)
            lavoro = false; ris = r
            stato = "Ho capito così ($fonte). È giusto?"
            val parla = "Ho capito: ${fmt(r.giorno, "EEEE d")}, " + (if (r.tipo != "L") NOMI[r.tipo] ?: "lavoro" else "lavoro") +
                (if (r.entrata != null && r.uscita != null) " dalle ${r.entrata.removeSuffix(":00")} alle ${r.uscita.removeSuffix(":00")}" else "") +
                (r.comune?.let { " a $it" } ?: "") + (r.camion?.let { ", camion $it" } ?: "") + ". Confermi?"
            try { tts.value?.speak(parla, TextToSpeech.QUEUE_FLUSH, null, "v") } catch (_: Exception) {}
        }
    }
    val rec = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val t = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (t.isNullOrBlank()) stato = "Non ho sentito. Premi 🎤 Parla e riprova, oppure scrivi."
        else { testo = t; ris = null; capisci() }
    }
    fun ascolta() {
        try {
            rec.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Dimmi il turno"),
            )
        } catch (_: Exception) { stato = "Il riconoscimento vocale non c'è: scrivi la frase e premi Capisci." }
    }
    LaunchedEffect(Unit) { ascolta() }
    fun chiudi() { try { tts.value?.stop() } catch (_: Exception) {}; Turni.voce = false }

    Dialog({ chiudi() }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.95f).imePadding(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.heightIn(max = altezzaFinestra()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // la parte lunga scorre, i tasti in fondo restano sempre in vista (25/12: sul Vivo finivano sotto il bordo)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("🎤 Dimmi il turno", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Piccolo(stato)
                Campo("Quello che hai detto", testo, "puoi anche scriverlo", righe = 3) { testo = it; ris = null }
                if (lavoro) LinearProgressIndicator(Modifier.fillMaxWidth())
                ris?.let { r ->
                    val righe = listOfNotNull(
                        "📅 Giorno" to giornoLungo(r.giorno), "Tipo" to (NOMI[r.tipo] ?: "Lavoro"),
                        if (r.entrata != null && r.uscita != null) "⏰ Orario" to "${r.entrata} – ${r.uscita}" else null,
                        r.ore?.let { "Ore" to it }, r.straordinario?.let { "Straord." to it }, r.comune?.let { "📍 Comune" to it },
                        r.camion?.let { "🚛 Camion" to it }, r.dove?.let { "Dove" to it }, r.con?.let { "👥 Con" to it },
                        Voce.matDa(r.materiale).takeIf { it.isNotEmpty() }?.let { "Materiale" to it.joinToString(" ") },
                        if (r.extra) "⭐" to "Turno extra / mercato" else null, r.note?.let { "📝 Note" to it },
                    )
                    Riquadro {
                        righe.forEach { (a, b) ->
                            Row { Text(a, Modifier.width(96.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); Text(b, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({
                            val g = Voce.applica(Turni.g(r.giorno)?.copia() ?: Giorno(), r)
                            Turni.metti(r.giorno, g); Turni.vaiA(r.giorno); chiudi()
                            Ui.toast("✅ Segnato il ${fmt(r.giorno, "dd/MM")}" + if (g.t == "L") ": ${hmm(Turni.lavorate(g))}" else "")
                        }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(14.dp)) { Text("✅ Conferma", fontWeight = FontWeight.ExtraBold) }
                        Bottone("✏️ Modifica", Modifier.weight(1f)) {
                            Turni.bozza = Voce.applica(Turni.g(r.giorno)?.copia() ?: Giorno(), r)
                            Turni.vaiA(r.giorno); chiudi(); Turni.aperto = r.giorno
                        }
                    }
                }
            }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("🎤 Parla", Modifier.weight(1f)) { ascolta() }
                    if (ris == null) Bottone("Capisci ›", Modifier.weight(1f), col = MaterialTheme.colorScheme.primary, enabled = !lavoro && testo.isNotBlank()) { capisci() }
                    Bottone("Chiudi", Modifier.weight(1f)) { chiudi() }
                }
            }
        }
    }
}

/* ===== impostazioni ===== */
@Composable
fun ImpostazioniDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = Turni.d.conf
    var ore by remember { mutableStateOf(hmm(c.ore)) }
    var ferie by remember { mutableStateOf(c.ferie.toString()) }
    var riposo by remember { mutableStateOf(c.riposo.toString()) }
    var avvisi by remember { mutableStateOf(c.avvisi != false) }
    var oraAv by remember { mutableStateOf((c.oraAvviso ?: 13).toString()) }
    var chiave by remember { mutableStateOf(Voce.chiave(ctx)) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val bak = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) scope.launch {
            try { Azioni.scrivi(ctx, u, Turni.gson.toJson(Turni.d)); Ui.toast("Copia dei turni salvata") } catch (_: Exception) { Ui.toast("Non riesco a salvare") }
        }
    }
    val rip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch {
            val n = Turni.ripristina(ctx, u)
            Ui.toast(if (n == null) "File non valido" else "✅ Turni ripristinati: $n giorni")
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⚙️ Impostazioni") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Ore di un turno normale (h:mm)", ore) { ore = it.take(5) }
                Campo("Giorni di ferie all'anno", ferie) { ferie = it.filter(Char::isDigit).take(3) }
                Scelta("Giorno di riposo fisso (settimana tipo)", riposo, GIORNI.mapIndexed { i, g -> i.toString() to g.replaceFirstChar { it.uppercase() } }) { riposo = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(avvisi, { avvisi = it; if (it && Build.VERSION.SDK_INT >= 33) perm.launch(Manifest.permission.POST_NOTIFICATIONS) })
                    Spacer(Modifier.width(8.dp)); Text("Promemoria se un giorno non è segnato")
                }
                if (avvisi) Scelta("Ora del promemoria", oraAv, (6..22).map { it.toString() to "alle $it:00" }) { oraAv = it }
                Campo("Chiave Gemini personale (facoltativa)", chiave, "senza chiave usa il servizio di Massi", coperto = true) { chiave = it.trim() }
                Piccolo("Gratis su aistudio.google.com/apikey. Resta solo su questo telefono.")
                PrendiChiave("Gemini")
                ChiaviRiserva()
                Titolo2("Copia dei turni")
                Bottone("⬇️ Salva copia", Modifier.fillMaxWidth()) { bak.launch("turni-copia-${oggiK()}.json") }
                Bottone("⬆️ Ripristina copia (anche dalla vecchia app Turni)", Modifier.fillMaxWidth()) {
                    Ui.chiedi("Ripristinare una copia? I turni di adesso verranno sostituiti.") { rip.launch(arrayOf("application/json", "text/plain", "*/*")) }
                }
            }
        },
        confirmButton = {
            TextButton({
                toMin(ore)?.takeIf { it > 0 }?.let { c.ore = it }
                c.ferie = ferie.toIntOrNull() ?: c.ferie
                c.riposo = riposo.toIntOrNull() ?: 0
                c.avvisi = avvisi
                c.oraAvviso = oraAv.toIntOrNull() ?: 13
                Voce.salvaChiave(ctx, chiave)
                Turni.save(); Avvisi.aggiornaPromemoria()
                onClose(); Ui.toast("Impostazioni salvate")
            }) { Text("Salva", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClose) { Text("Chiudi") } },
    )
}
