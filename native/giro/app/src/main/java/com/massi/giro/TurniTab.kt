package com.massi.giro

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/* Scheda "Turni": calendario del mese, totali, ferie, riepilogo e PDF. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TurniTab() {
    val ctx = LocalContext.current
    Turni.ver.intValue
    val y = Turni.Y; val m = Turni.M
    val oggi = oggiK()
    val fest = remember(y) { festivi(y) }
    val gm = Turni.giorniMese(y, m)
    val lav = gm.filter { it.second.t == "L" }
    val oreM = gm.sumOf { Turni.lavorate(it.second) }
    val strM = gm.sumOf { it.second.s ?: 0 }
    val fp = gm.count { it.second.t == "F" || it.second.t == "P" }
    val ex = gm.count { it.second.ex == true }
    val ga = Turni.giorniAnno(y)
    val oreA = ga.sumOf { Turni.lavorate(it.second) }
    val strA = ga.sumOf { it.second.s ?: 0 }
    val ferU = ga.count { it.second.t == "F" }
    val ferT = Turni.d.conf.ferie
    var det by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Turni", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton({ Turni.mese(-1) }, shape = RoundedCornerShape(12.dp)) { Text("‹", fontSize = 22.sp) }
            Text(
                nomeMese(y, m), Modifier.weight(1f).combinedClickable(onClick = {}, onLongClick = { chiediSvuota() }),
                textAlign = TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            )
            FilledTonalButton({ Turni.mese(1) }, shape = RoundedCornerShape(12.dp)) { Text("›", fontSize = 22.sp) }
        }
        // ===== calendario =====
        Row { listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        val primo = primoGiorno(y, m)
        val n = giorniNelMese(y, m)
        val celle = List(primo) { 0 } + (1..n).toList()
        celle.chunked(7).forEach { sett ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                sett.forEach { d ->
                    if (d == 0) Spacer(Modifier.weight(1f).aspectRatio(1f))
                    else {
                        val k = key(y, m, d)
                        val g = Turni.g(k)
                        val c = COL_TIPO[g?.t]
                        val fg = if (c != null) Color.White else MaterialTheme.colorScheme.onSurface
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .background(c ?: MaterialTheme.colorScheme.surfaceVariant)
                                .then(if (k == oggi) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)
                                .clickable { Turni.aperto = k },
                        ) {
                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$d", color = if (c == null && k in fest) Color(0xFFDC2626) else fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                if (g?.t == "L") Text(hmm(Turni.oreG(g)), color = fg, fontSize = 10.sp)
                                else if (c == null && k in fest) Text("festa", color = Color(0xFFDC2626), fontSize = 9.sp)
                            }
                            if (c != null && k in fest) Box(Modifier.align(Alignment.BottomEnd).padding(3.dp).size(9.dp).clip(RoundedCornerShape(50)).background(Color(0xFFDC2626)).border(1.dp, Color.White, RoundedCornerShape(50)))   // festa anche se ci hai lavorato
                            if ((g?.s ?: 0) > 0) Text("+", Modifier.align(Alignment.TopEnd).padding(end = 4.dp), color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (g?.hasInfo() == true) Text(if (g.ex == true) "⭐" else "📍", Modifier.align(Alignment.TopStart).padding(start = 2.dp), fontSize = 8.sp)
                        }
                    }
                }
                repeat(7 - sett.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NOMI.forEach { (t, nome) ->
                Row(verticalAlignment = Alignment.CenterVertically) { Pallino(COL_TIPO[t]!!); Spacer(Modifier.width(4.dp)); Piccolo(nome) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {   // su più righe: di lato uscivano dallo schermo
            Bottone("📅 Settimana tipo") { val c = Turni.settimanaTipo(); Ui.toast("✅ Riempiti $c giorni vuoti") }
            Bottone("📤 Riepilogo") { Azioni.condividi(ctx, Turni.riepilogo()) }
            Bottone("🖨️ PDF del mese") { pdfMese(ctx) }
            Bottone("🗑️ Svuota mese", col = Rosso) { chiediSvuota() }
        }

        // ===== totali =====
        val tot = listOf(
            Triple("sOre", "Ore lavorate nel mese", hmm(oreM)),
            Triple("sGg", "Giorni di lavoro", "${lav.size}"),
            Triple("sPrev", "Ore previste", hmm(lav.size * Turni.ore)),
            Triple("sStr", "Straordinari del mese", hmm(strM)),
            Triple("sOreA", "Ore lavorate nel $y", hmm(oreA)),
            Triple("sFp", "Ferie e permessi", "$fp"),
            Triple("sEx", "Turni extra / mercato", "$ex"),
            Triple("sStrA", "Straordinari nel $y", hmm(strA)),
        )
        tot.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (id, l, v) ->
                    Riquadro(Modifier.weight(1f).clickable { det = id }) {
                        Piccolo(l)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(v, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
        Riquadro(Modifier.clickable { det = "fer" }) {
            Text("🏖️ Ferie $y: usate $ferU · restano ${maxOf(0, ferT - ferU)} di $ferT", fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(
                { if (ferT > 0) (ferU.toFloat() / ferT).coerceIn(0f, 1f) else 0f },
                Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                color = COL_TIPO["F"]!!, trackColor = MaterialTheme.colorScheme.outline,
            )
        }

        // ===== dettaglio del mese =====
        Titolo2("Dettaglio di ${nomeMese(y, m)}")
        val righe = gm.filter { it.second.t != "R" }
        if (righe.isEmpty()) Piccolo("Nessun giorno segnato. Tocca un giorno del calendario, oppure usa 🎤 Dimmi il turno nella scheda Oggi.")
        righe.forEach { (k, g) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Turni.aperto = k }.padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.width(6.dp).height(36.dp).clip(RoundedCornerShape(3.dp)).background(COL_TIPO[g.t] ?: MaterialTheme.colorScheme.outline))
                Column(Modifier.weight(1f)) {
                    Text(giornoBreve(k), fontWeight = FontWeight.Bold)
                    val d = Turni.descr(g)
                    if (d.isNotBlank()) Piccolo(d)
                }
                Text(if (g.t == "L") hmm(Turni.lavorate(g)) + if ((g.s ?: 0) > 0) " (+${hmm(g.s)})" else "" else NOMI[g.t] ?: "", fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
        Piccolo("I turni restano su questo telefono. Ogni tanto fai ⚙️ → Salva copia (scheda Oggi).")
        Spacer(Modifier.height(10.dp))
    }
    det?.let { DettaglioTotale(it) { det = null } }
}

private fun chiediSvuota() {
    Ui.chiedi("Svuotare ${nomeMese(Turni.Y, Turni.M)}? Tutti i giorni del mese tornano vuoti, gli altri mesi non si toccano.") {
        val c = Turni.svuotaMese(); Ui.toast("🗑️ Mese svuotato ($c giorni)")
    }
}

@Composable
fun DettaglioTotale(id: String, onClose: () -> Unit) {
    val y = Turni.Y; val me = nomeMese(Turni.Y, Turni.M)
    val gm = Turni.giorniMese()
    val lav = gm.filter { it.second.t == "L" }
    val (titolo, righe, piede) = when (id) {
        "sOre", "sGg" -> Triple(if (id == "sOre") "Ore lavorate · $me" else "Giorni di lavoro · $me", lav.map { it.first to hmm(Turni.lavorate(it.second)) },
            "Totale: ${lav.size} giorni · ${hmm(lav.sumOf { Turni.lavorate(it.second) })}")
        "sPrev" -> {
            val fatte = lav.sumOf { Turni.lavorate(it.second) }; val prev = lav.size * Turni.ore
            Triple("Ore previste · $me", emptyList(), "${lav.size} giorni × ${hmm(Turni.ore)} = ${hmm(prev)}\nOre fatte davvero: ${hmm(fatte)} (${if (fatte >= prev) "+" else ""}${hmm(fatte - prev)})")
        }
        "sStr" -> gm.filter { (it.second.s ?: 0) > 0 }.let { l -> Triple("Straordinari · $me", l.map { it.first to "+" + hmm(it.second.s) }, "Totale: ${hmm(l.sumOf { it.second.s ?: 0 })}") }
        "sOreA", "sStrA" -> {
            val per = IntArray(12)
            Turni.giorniAnno(y).forEach { (k, g) -> per[k.substring(5, 7).toInt() - 1] += if (id == "sOreA") Turni.lavorate(g) else (g.s ?: 0) }
            Triple((if (id == "sOreA") "Ore lavorate nel " else "Straordinari nel ") + y,
                (0..11).filter { per[it] > 0 }.map { nomeMese(y, it) to hmm(per[it]) }, "Totale: ${hmm(per.sum())}")
        }
        "sFp" -> Triple("Ferie e permessi · $me", gm.filter { it.second.t == "F" || it.second.t == "P" }.map { it.first to (NOMI[it.second.t] ?: "") }, "")
        "sEx" -> Triple("Turni extra / mercato · $me", gm.filter { it.second.ex == true }.map { it.first to hmm(Turni.lavorate(it.second)) }, "")
        else -> Turni.giorniAnno(y).filter { it.second.t == "F" }.let { l ->
            Triple("Ferie del $y", l.map { it.first to "Ferie" }, "Usate ${l.size} di ${Turni.d.conf.ferie} · restano ${maxOf(0, Turni.d.conf.ferie - l.size)}")
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(titolo) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                if (righe.isEmpty() && piede.isBlank()) Text("Niente da mostrare.")
                righe.forEach { (k, v) ->
                    val giorno = Regex("""^\d{4}-\d\d-\d\d$""").matches(k)
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = giorno) { onClose(); Turni.vaiA(k); Turni.aperto = k }.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(if (giorno) giornoBreve(k) else k)
                        Text(v, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
                if (piede.isNotBlank()) Text(piede, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = { TextButton(onClose) { Text("Chiudi") } },
    )
}

/* PDF del mese, da stampare o mandare all'ufficio */
fun pdfMese(ctx: Context) {
    try {
        val y = Turni.Y; val m = Turni.M
        val doc = PdfDocument()
        val W = 595; val H = 842; val mx = 40f
        val tit = Paint().apply { textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
        val txt = Paint().apply { textSize = 10.5f; isAntiAlias = true }
        val bold = Paint(txt).apply { isFakeBoldText = true }
        val grigio = Paint().apply { color = 0xFFDDDDDD.toInt() }
        var pagina = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pagina).create())
        var c = page.canvas
        var yy = 50f
        fun nuova() { doc.finishPage(page); pagina++; page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pagina).create()); c = page.canvas; yy = 50f }
        c.drawText("Turni – ${nomeMese(y, m)}", mx, yy, tit); yy += 26f
        val gm = Turni.giorniMese(y, m)
        val lav = gm.filter { it.second.t == "L" }
        c.drawText("Giorni di lavoro: ${lav.size}   Ore: ${hmm(gm.sumOf { Turni.lavorate(it.second) })}   Straordinari: ${hmm(gm.sumOf { it.second.s ?: 0 })}   Ferie: ${gm.count { it.second.t == "F" }}   Permessi: ${gm.count { it.second.t == "P" }}", mx, yy, txt)
        yy += 24f
        val col = floatArrayOf(mx, mx + 80, mx + 150, mx + 215, mx + 270)
        listOf("Giorno", "Tipo", "Orario", "Ore", "Dettagli").forEachIndexed { i, s -> c.drawText(s, col[i], yy, bold) }
        yy += 6f; c.drawRect(mx, yy, W - mx, yy + 1, grigio); yy += 14f
        for (d in 1..giorniNelMese(y, m)) {
            if (yy > H - 50) nuova()
            val k = key(y, m, d)
            val g = Turni.g(k)
            c.drawText(fmt(k, "EEE dd/MM"), col[0], yy, txt)
            if (g != null) {
                c.drawText(NOMI[g.t] ?: "", col[1], yy, txt)
                if (g.entrata != null && g.uscita != null) c.drawText("${g.entrata}-${g.uscita}", col[2], yy, txt)
                if (g.t == "L") c.drawText(hmm(Turni.lavorate(g)) + if ((g.s ?: 0) > 0) " (+${hmm(g.s)})" else "", col[3], yy, txt)
                var det = listOfNotNull(g.co, g.cm?.let { "camion $it" }, g.cn?.let { "con $it" }, g.ma?.joinToString(", ") { it.substringAfter(" ") }, g.no).joinToString(" · ")
                while (txt.measureText(det) > W - mx - col[4] && det.length > 4) det = det.dropLast(4) + "…"
                c.drawText(det, col[4], yy, txt)
            }
            yy += 4f; c.drawRect(mx, yy, W - mx, yy + 0.5f, grigio); yy += 13f
        }
        doc.finishPage(page)
        val f = File(ctx.cacheDir, "Turni-${key(y, m, 1).take(7)}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(Azioni.uri(ctx, f), "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(Intent.createChooser(i, "Apri il PDF (per stamparlo o mandarlo)")) }
        catch (_: Exception) { Azioni.condividi(ctx, "Turni ${nomeMese(y, m)}", listOf(f)) }
    } catch (_: Exception) { Ui.toast("Non riesco a creare il PDF") }
}
