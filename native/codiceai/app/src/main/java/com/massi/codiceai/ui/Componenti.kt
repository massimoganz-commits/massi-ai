package com.massi.codiceai.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Dialogo con un campo di testo, usato per creare e rinominare. */
@Composable
fun DialogoTesto(
    titolo: String,
    etichettaCampo: String,
    valoreIniziale: String = "",
    testoConferma: String = "Conferma",
    onChiudi: () -> Unit,
    onConferma: (String) -> Unit
) {
    var valore by remember { mutableStateOf(valoreIniziale) }
    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text(titolo) },
        text = {
            OutlinedTextField(
                value = valore,
                onValueChange = { valore = it },
                label = { Text(etichettaCampo) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (valore.isNotBlank()) onConferma(valore.trim()) },
                enabled = valore.isNotBlank()
            ) { Text(testoConferma) }
        },
        dismissButton = {
            TextButton(onClick = onChiudi) { Text("Annulla") }
        }
    )
}

/** Dialogo di conferma per azioni distruttive (eliminazioni). */
@Composable
fun DialogoConferma(
    titolo: String,
    messaggio: String,
    testoConferma: String = "Elimina",
    onChiudi: () -> Unit,
    onConferma: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text(titolo) },
        text = { Text(messaggio) },
        confirmButton = {
            TextButton(onClick = onConferma) { Text(testoConferma, color = Colori.Errore) }
        },
        dismissButton = {
            TextButton(onClick = onChiudi) { Text("Annulla") }
        }
    )
}

/** Messaggio centrato per le schermate vuote, con eventuale azione. */
@Composable
fun StatoVuoto(
    titolo: String,
    descrizione: String,
    testoAzione: String? = null,
    onAzione: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(titolo, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(descrizione, color = Colori.TestoDebole)
        if (testoAzione != null && onAzione != null) {
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.Button(onClick = onAzione) { Text(testoAzione) }
        }
    }
}
