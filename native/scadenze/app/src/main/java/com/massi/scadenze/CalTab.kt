package com.massi.scadenze

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun CalTab() {
    Store.ver.intValue
    var mese by remember { mutableStateOf(oggi().withDayOfMonth(1)) }
    var sel by remember { mutableStateOf<LocalDate?>(null) }
    val fine = mese.withDayOfMonth(mese.lengthOfMonth())
    val per = HashMap<LocalDate, MutableList<Voce>>()
    for (v in Store.d.v) for (d in occ(v, fine)) { val x = dd(d); if (!x.isBefore(mese)) per.getOrPut(x) { mutableListOf() }.add(v) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ mese = mese.minusMonths(1); sel = null }) { Text("‹", fontSize = 30.sp) }
            Text(mese.format(DateTimeFormatter.ofPattern("MMMM yyyy", ITL)).replaceFirstChar { it.uppercase() },
                Modifier.weight(1f).clickable { mese = oggi().withDayOfMonth(1); sel = null }, textAlign = TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            IconButton({ mese = mese.plusMonths(1); sel = null }) { Text("›", fontSize = 30.sp) }
        }
        Riquadro {
            Row { listOf("L", "M", "M", "G", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = Col.mut, fontWeight = FontWeight.Bold, fontSize = 13.sp) } }
            val off = mese.dayOfWeek.value - 1
            val celle = off + mese.lengthOfMonth()
            for (r in 0 until (celle + 6) / 7) Row {
                for (c in 0 until 7) {
                    val g = r * 7 + c - off + 1
                    if (g < 1 || g > mese.lengthOfMonth()) Spacer(Modifier.weight(1f).height(48.dp))
                    else {
                        val d = mese.withDayOfMonth(g); val l = per[d].orEmpty()
                        val oggiQ = d == oggi(); val s = d == sel
                        Column(
                            Modifier.weight(1f).height(48.dp).padding(2.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (s) MaterialTheme.colorScheme.primary else if (l.isNotEmpty()) Col.chip else MaterialTheme.colorScheme.surfaceVariant)
                                .then(if (oggiQ && !s) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable { sel = if (s) null else d },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Text("$g", fontWeight = if (oggiQ || l.isNotEmpty()) FontWeight.ExtraBold else FontWeight.Normal, fontSize = 15.sp,
                                color = if (s) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            if (l.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                l.take(4).forEach { _ ->
                                    Box(Modifier.size(5.dp).clip(CircleShape).background(
                                        if (s) MaterialTheme.colorScheme.onPrimary else if (!d.isAfter(oggi())) Col.rosso else MaterialTheme.colorScheme.primary))
                                }
                            }
                        }
                    }
                }
            }
        }
        val s0 = sel
        val mostra = if (s0 != null) per[s0].orEmpty().map { s0 to it } else per.entries.sortedBy { it.key }.flatMap { e -> e.value.map { e.key to it } }
        val tot = mostra.sumOf { it.second.imp }
        val fmt = DateTimeFormatter.ofPattern("EEEE d MMMM", ITL)
        Piccolo(if (mostra.isEmpty()) (if (s0 != null) "Niente in questo giorno." else "Niente in questo mese.")
            else "${if (s0 != null) s0.format(fmt).replaceFirstChar { it.uppercase() } else "In questo mese"}: ${mostra.size} ${if (mostra.size == 1) "scadenza" else "scadenze"}${if (tot > 0) ", " + euro(tot) else ""}")
        val f2 = DateTimeFormatter.ofPattern("EEE d MMM", ITL)
        mostra.forEach { (d, v) -> RigaVoce(v, sotto = d.format(f2), conPagato = false) }
        if (s0 != null) OutlinedButton({ Store.scheda = Voce(data = s0.toString()) }, Modifier.fillMaxWidth()) { Text("＋ Aggiungi in questo giorno") }
    }
}
