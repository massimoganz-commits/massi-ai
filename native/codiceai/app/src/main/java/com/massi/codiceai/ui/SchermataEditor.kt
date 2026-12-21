package com.massi.codiceai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.massi.codiceai.Scheda
import com.massi.codiceai.StatoApp
import com.massi.codiceai.editor.EvidenziazioneSintassi

@Composable
fun SchermataEditor(stato: StatoApp) {
    val file = stato.fileAperto
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        if (file == null) {
            Text("Editor", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Colori.Superficie),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    StatoVuoto(
                        titolo = "Nessun file aperto",
                        descrizione = if (stato.progettoCorrente == null) {
                            "Apri o crea un progetto nella scheda Progetti, poi tocca un file per modificarlo qui."
                        } else {
                            "Torna alla scheda Progetti e tocca un file del progetto «${stato.progettoCorrente?.name}» per aprirlo qui."
                        },
                        testoAzione = "Vai ai progetti",
                        onAzione = { stato.scheda = Scheda.PROGETTI }
                    )
                }
            }
            return@Column
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (stato.modificheNonSalvate) "● Modifiche non salvate"
                    else "Salvato",
                    color = if (stato.modificheNonSalvate) Colori.Secondario else Colori.Accento,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Button(
                onClick = { stato.salvaFileAperto() },
                enabled = stato.modificheNonSalvate
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Salva")
            }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Text(
                "Chiedi all'agente di modificare questo file:",
                color = Colori.TestoDebole,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.TextButton(onClick = { stato.scheda = Scheda.AGENTE }) {
                Icon(Icons.Filled.SmartToy, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Apri agente")
            }
        }
        Spacer(Modifier.height(4.dp))

        val scorrimentoVerticale = rememberScrollState()
        val scorrimentoOrizzontale = rememberScrollState()
        val evidenziazione = remember { EvidenziazioneSintassi() }
        val numeroRighe = stato.contenutoEditor.count { it == '\n' } + 1
        val stileCodice = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = Colori.Testo
        )

        Box(
            modifier = Modifier.fillMaxSize()
                .background(Colori.EditorSfondo, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Numeri di riga, scorrono insieme al codice
                Text(
                    text = (1..numeroRighe).joinToString("\n"),
                    style = stileCodice.copy(color = Colori.TestoDebole),
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .width(36.dp)
                        .verticalScroll(scorrimentoVerticale)
                )
                Spacer(Modifier.width(12.dp))
                BasicTextField(
                    value = stato.contenutoEditor,
                    onValueChange = { stato.contenutoEditor = it },
                    textStyle = stileCodice,
                    cursorBrush = SolidColor(Colori.Primario),
                    visualTransformation = evidenziazione,
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scorrimentoVerticale)
                        .horizontalScroll(scorrimentoOrizzontale)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
