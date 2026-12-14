package com.massi.scadenze

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AltroTab(act: MainActivity) {
    Store.ver.intValue
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Altro", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Riquadro {
            Text("🔔 Promemoria", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (!Ui.permessoNotifiche) {
                Piccolo("Spenti: il telefono non mi lascia mandare avvisi.")
                Button({ act.chiediNotifiche() }) { Text("Attiva i promemoria") }
            } else Piccolo("Ogni giorno alle ${Store.d.ora ?: 9}:00 ti avviso di quello che scade (anche ad app chiusa). Dall'avviso puoi toccare \"Pagato\".")
            Text("A che ora?", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(7, 8, 9, 12, 14, 18, 20)) { h ->
                    Chip("$h:00", (Store.d.ora ?: 9) == h) { Store.d.ora = h; Store.salva(); Avvisi.programma(); Ui.toast("Ti avviso alle $h:00") }
                }
            }
            OutlinedButton({
                val n = Avvisi.controlla()
                Ui.toast(if (!Ui.permessoNotifiche) "Prima attiva i promemoria" else if (n == 0) "Oggi non c'è niente da ricordare" else "Mandati $n avvisi")
            }) { Text("Manda gli avvisi adesso") }
        }
        Riquadro {
            Text("📱 Riquadro sulla schermata Home", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Piccolo("Tieni premuto su uno spazio vuoto della Home → Widget → Scadenze. Vedi sempre le prossime 4 scadenze e quanto pagare nei 30 giorni.")
        }
        Riquadro {
            Text("💾 Copia di sicurezza", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Piccolo("Le scadenze restano solo su questo telefono. Salva una copia ogni tanto (va bene anche quella della vecchia app web).")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ act.salvaCopia() }, Modifier.weight(1f)) { Text("Salva copia") }
                OutlinedButton({ act.caricaCopia() }, Modifier.weight(1f)) { Text("Carica copia") }
            }
            OutlinedButton({ act.condividiCopia() }, Modifier.fillMaxWidth()) { Text("↗ Manda la copia (WhatsApp, Drive, email…)") }
        }
        Riquadro {
            Text("Cosa sa fare", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Piccolo("• 📷 Fotografa una bolletta: leggo cosa è, importo e scadenza\n• 🎤 Dimmi a voce: «bollo auto 180 euro il 31 gennaio ogni anno»\n• ✓ Pagato: passa da solo alla prossima data\n• 📅 Mettila anche nel calendario del telefono\n• 📊 Spese: quanto ti costa all'anno e i mesi più pesanti")
        }
        Piccolo("Scadenze nativa · versione ${try { act.packageManager.getPackageInfo(act.packageName, 0).versionName } catch (_: Exception) { "" }}")
        if (Store.d.v.isNotEmpty()) TextButton({
            Ui.chiedi("Cancellare tutte le ${Store.d.v.size} scadenze e lo storico dei pagamenti?") {
                Store.d.v.clear(); Store.d.pag.clear(); Store.salva(); Ui.toast("Tutto cancellato")
            }
        }) { Text("Cancella tutto", color = Col.rosso) }
    }
}
