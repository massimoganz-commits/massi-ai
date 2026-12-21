package com.massi.codiceai.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.massi.codiceai.StatoApp
import com.massi.codiceai.agente.ClienteAI
import com.massi.codiceai.agente.MessaggioChat

@Composable
fun SchermataAgente(stato: StatoApp) {
    var testoInput by remember { mutableStateOf("") }
    var mostraImpostazioni by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val statoLista = rememberLazyListState()
    val chiaveMancante = stato.impostazioni.chiaveApi.isBlank()

    LaunchedEffect(stato.messaggi.size, stato.agenteStaRispondendo) {
        val ultimo = stato.messaggi.size - 1
        if (ultimo >= 0) statoLista.animateScrollToItem(ultimo)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Agente AI", style = MaterialTheme.typography.headlineMedium)
                Text(
                    when {
                        stato.fileAperto != null ->
                            "Contesto: file «${stato.fileAperto?.name}»"
                        stato.progettoCorrente != null ->
                            "Progetto: «${stato.progettoCorrente?.name}» (nessun file aperto)"
                        else -> "Nessun progetto aperto"
                    },
                    color = Colori.TestoDebole,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            IconButton(onClick = { mostraImpostazioni = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "Impostazioni agente")
            }
        }

        if (chiaveMancante) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(Colori.SuperficieAlta, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        "Per parlare con l'agente serve la tua chiave API.",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "La chiave resta salvata solo sul telefono e viene inviata " +
                            "unicamente al servizio AI che configuri.",
                        color = Colori.TestoDebole
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { mostraImpostazioni = true }) {
                        Text("Inserisci la chiave API")
                    }
                }
            }
        }

        LazyColumn(
            state = statoLista,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(stato.messaggi) { messaggio ->
                BollaMessaggio(stato, messaggio)
            }
            if (stato.agenteStaRispondendo) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("L'agente sta pensando…", color = Colori.TestoDebole)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = testoInput,
                onValueChange = { testoInput = it },
                placeholder = { Text("Chiedi qualcosa sul codice…") },
                modifier = Modifier.weight(1f),
                maxLines = 5
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    stato.inviaMessaggioAgente(testoInput, ambito)
                    testoInput = ""
                },
                enabled = testoInput.isNotBlank() && !stato.agenteStaRispondendo
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Invia")
                Spacer(Modifier.width(6.dp))
                Text("Invia")
            }
        }
    }

    if (mostraImpostazioni) {
        DialogoImpostazioniAI(stato = stato, onChiudi = { mostraImpostazioni = false })
    }
}

@Composable
private fun BollaMessaggio(stato: StatoApp, messaggio: MessaggioChat) {
    val bloccoCodice = if (!messaggio.daUtente) {
        ClienteAI.estraiBloccoCodice(messaggio.testo)
    } else {
        null
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (messaggio.daUtente) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(if (messaggio.daUtente) 0.85f else 0.95f)
                .background(
                    if (messaggio.daUtente) Colori.Primario.copy(alpha = 0.18f)
                    else Colori.Superficie,
                    RoundedCornerShape(16.dp)
                )
                .padding(14.dp)
        ) {
            Text(
                if (messaggio.daUtente) "Tu" else "Agente",
                color = if (messaggio.daUtente) Colori.Primario else Colori.Secondario,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(4.dp))
            // Il codice dentro i blocchi ``` viene mostrato in monospace
            messaggio.testo.split("```").forEachIndexed { indice, parte ->
                if (parte.isBlank()) return@forEachIndexed
                if (indice % 2 == 1) {
                    val codice = parte.substringAfter('\n', parte).trimEnd()
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .background(Colori.EditorSfondo, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            codice,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                } else {
                    Text(parte.trim())
                }
                Spacer(Modifier.height(6.dp))
            }
            if (bloccoCodice != null) {
                Button(
                    onClick = { stato.applicaCodiceAlFile(bloccoCodice) },
                    enabled = stato.fileAperto != null
                ) {
                    Icon(Icons.Filled.Code, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (stato.fileAperto != null) {
                            "Applica al file «${stato.fileAperto?.name}»"
                        } else {
                            "Apri un file per applicare il codice"
                        }
                    )
                }
            }
        }
    }
}

/** Impostazioni dell'agente: chiave API, URL base compatibile OpenAI, modello. */
@Composable
fun DialogoImpostazioniAI(stato: StatoApp, onChiudi: () -> Unit) {
    var chiave by remember { mutableStateOf(stato.impostazioni.chiaveApi) }
    var urlBase by remember { mutableStateOf(stato.impostazioni.urlBase) }
    var modello by remember { mutableStateOf(stato.impostazioni.modello) }

    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text("Impostazioni agente AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Funziona con qualsiasi servizio compatibile con l'API OpenAI. " +
                        "La chiave resta sul telefono.",
                    color = Colori.TestoDebole
                )
                OutlinedTextField(
                    value = chiave,
                    onValueChange = { chiave = it },
                    label = { Text("Chiave API") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = urlBase,
                    onValueChange = { urlBase = it },
                    label = { Text("URL base (compatibile OpenAI)") },
                    placeholder = { Text("https://api.openai.com/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modello,
                    onValueChange = { modello = it },
                    label = { Text("Modello") },
                    placeholder = { Text("gpt-4o-mini") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                stato.impostazioni.chiaveApi = chiave
                stato.impostazioni.urlBase = urlBase
                stato.impostazioni.modello = modello
                stato.mostraMessaggio("Impostazioni agente salvate.")
                onChiudi()
            }) { Text("Salva impostazioni") }
        },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Annulla") } }
    )
}
