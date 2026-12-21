package com.massi.codiceai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.massi.codiceai.StatoApp

@Composable
fun SchermataTerminale(stato: StatoApp) {
    var comando by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    val statoLista = rememberLazyListState()

    LaunchedEffect(stato.righeTerminale.size) {
        val ultimo = stato.righeTerminale.size - 1
        if (ultimo >= 0) statoLista.scrollToItem(ultimo)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Terminale", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (stato.progettoCorrente != null) {
                        "Cartella: ${stato.progettoCorrente?.name}"
                    } else {
                        "Nessun progetto aperto: i comandi richiedono un progetto."
                    },
                    color = Colori.TestoDebole,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            IconButton(onClick = {
                stato.righeTerminale.clear()
                stato.righeTerminale.add("Terminale ripulito.")
                stato.righeTerminale.add("")
            }) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Pulisci terminale")
            }
        }
        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .background(Colori.EditorSfondo, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            LazyColumn(state = statoLista, modifier = Modifier.fillMaxSize()) {
                items(stato.righeTerminale) { riga ->
                    Text(
                        text = if (riga.isEmpty()) " " else riga,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = if (riga.startsWith("$ ")) Colori.Accento else Colori.Testo
                    )
                }
            }
        }

        if (stato.cronologiaComandi.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Cronologia (tocca per riusare):", color = Colori.TestoDebole)
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                stato.cronologiaComandi.takeLast(4).reversed().forEach { vecchio ->
                    Text(
                        text = "↺ $vecchio",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = Colori.Primario,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { comando = vecchio }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = comando,
                onValueChange = { comando = it },
                placeholder = { Text("Comando, es. ls -la") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace
                )
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    stato.eseguiComando(comando, ambito)
                    comando = ""
                },
                enabled = comando.isNotBlank() && !stato.comandoInEsecuzione
            ) {
                if (stato.comandoInEsecuzione) {
                    CircularProgressIndicator(
                        modifier = Modifier.width(18.dp).height(18.dp),
                        color = Colori.Sfondo
                    )
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                }
                Spacer(Modifier.width(6.dp))
                Text("Esegui")
            }
        }
    }
}
