package com.massi.scadenze

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun SpeseTab(act: MainActivity) {
    Store.ver.intValue
    val o = oggi()
    val v = Store.d.v
    val tot = v.sumOf { annuo(it) }
    val abb = v.filter { it.cat == "abbon" }.sumOf { annuo(it) }
    fun dataPag(p: Pag) = Instant.ofEpochMilli(p.ts).atZone(ZoneId.systemDefault()).toLocalDate()
    val pagAnno = Store.d.pag.filter { dataPag(it).year == o.year }.sumOf { it.imp }
    // 12 mesi: da pagare (con le scadute nel primo) + già pagato questo mese
    val mm = (0 until 12).map { i ->
        val ini = o.withDayOfMonth(1).plusMonths(i.toLong()); val fi = ini.withDayOfMonth(ini.lengthOfMonth())
        var da = 0.0
        for (x in v) for (d in occ(x, fi)) if (!dd(d).isBefore(ini) || i == 0) da += x.imp
        val pg = if (i == 0) Store.d.pag.filter { val t = dataPag(it); t.month == o.month && t.year == o.year }.sumOf { it.imp } else 0.0
        Triple(ini, da, pg)
    }
    val mx = maxOf(1.0, mm.maxOf { it.second + it.third })

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Spese", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Totale("Spese fisse all'anno", euro(tot.roundToInt().toDouble()), Modifier.weight(1f))
            Totale("In media al mese", euro((tot / 12).roundToInt().toDouble()), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Totale("Pagato nel ${o.year}", euro(pagAnno), Modifier.weight(1f))
            Totale("Abbonamenti all'anno", euro(abb.roundToInt().toDouble()), Modifier.weight(1f))
        }
        Titolo("I prossimi 12 mesi")
        Riquadro {
            Row(Modifier.fillMaxWidth().height(170.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                mm.forEach { (_, da, pg) ->
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (da + pg > 0) Text("${(da + pg).roundToInt()}", fontSize = 9.5.sp, color = Col.mut, maxLines = 1)
                        if (da > 0) Box(Modifier.fillMaxWidth().height((da / mx * 135).dp).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(MaterialTheme.colorScheme.primary))
                        if (pg > 0) Box(Modifier.fillMaxWidth().height((pg / mx * 135).dp).clip(if (da > 0) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(Col.mut.copy(alpha = .45f)))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val f = DateTimeFormatter.ofPattern("MMM", ITL)
                mm.forEach { Text(it.first.format(f).take(3), Modifier.weight(1f), fontSize = 10.sp, textAlign = TextAlign.Center, color = Col.mut) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Leg("da pagare", MaterialTheme.colorScheme.primary); Leg("già pagato", Col.mut.copy(alpha = .45f))
            }
        }
        Titolo("Quanto ti costa all'anno")
        val pc = v.groupBy { it.cat }.mapValues { e -> e.value.sumOf { annuo(it) } }.filter { it.value > 0 }.toList().sortedByDescending { it.second }
        val m2 = maxOf(1.0, pc.maxOfOrNull { it.second } ?: 1.0)
        Riquadro {
            if (pc.isEmpty()) Piccolo("Aggiungi le scadenze con l'importo per vedere quanto spendi.")
            pc.forEach { (k, n) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${CAT[k]?.first} ${CAT[k]?.second}", Modifier.width(130.dp), fontSize = 14.sp, maxLines = 1)
                    Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Col.chip)) {
                        Box(Modifier.fillMaxWidth((n / m2).toFloat()).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary))
                    }
                    Text(euro(n.roundToInt().toDouble()), Modifier.width(72.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
        }
        // consigli
        val c = mutableListOf<String>()
        val ab = v.filter { it.cat == "abbon" && it.imp > 0 }
        if (ab.isNotEmpty()) c.add("📱 Gli abbonamenti ti costano ${euro(abb.roundToInt().toDouble())} all'anno: ${ab.joinToString(", ") { "${it.nome} ${euro(annuo(it).roundToInt().toDouble())}" }}. Controlla se li usi tutti.")
        val auto = v.filter { it.cat == "auto" }.sumOf { annuo(it) }
        if (auto > 0) c.add("🚗 L'auto ti costa ${euro(auto.roundToInt().toDouble())} all'anno solo di scadenze fisse (${euro((auto / 12).roundToInt().toDouble())} al mese).")
        val pic = mm.maxByOrNull { it.second }
        if (pic != null && tot > 0 && pic.second > tot / 12 * 1.5) c.add("📈 Il mese più pesante è ${pic.first.format(DateTimeFormatter.ofPattern("MMMM", ITL))}: ${euro(pic.second.roundToInt().toDouble())}. Metti da parte ${euro((pic.second / 3).roundToInt().toDouble())} al mese nei 3 mesi prima.")
        if (tot > 0) c.add("💡 Per stare tranquillo metti da parte ${euro((tot / 12).roundToInt().toDouble())} al mese: copri tutte le spese fisse dell'anno.")
        c.forEach { Riquadro { Text(it, fontSize = 15.sp, lineHeight = 21.sp) } }
        if (v.isNotEmpty()) OutlinedButton({ act.condividiTesto(riepilogo(mm.map { it.first to it.second })) }, Modifier.fillMaxWidth()) { Text("↗ Condividi il riepilogo") }
    }
}

@Composable
private fun Leg(t: String, c: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c)); Text("  $t", fontSize = 12.sp, color = Col.mut)
    }
}

private fun riepilogo(mm: List<Pair<java.time.LocalDate, Double>>): String {
    val sb = StringBuilder("📅 Le mie scadenze\n\n")
    Store.ordinate().take(15).forEach { sb.append("• ${dataBella(it.data)} — ${it.nome}${if (it.imp > 0) " " + euro(it.imp) else ""}\n") }
    sb.append("\nPer mese:\n")
    val f = DateTimeFormatter.ofPattern("MMMM yyyy", ITL)
    mm.take(6).forEach { sb.append("${it.first.format(f)}: ${euro(it.second.roundToInt().toDouble())}\n") }
    return sb.toString()
}
