package com.massi.codiceai.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.massi.codiceai.Scheda
import com.massi.codiceai.StatoApp
import com.massi.codiceai.dati.TipoProgetto
import java.io.File

@Composable
fun SchermataProgetti(stato: StatoApp) {
    val progetto = stato.progettoCorrente
    if (progetto == null) {
        ElencoProgetti(stato)
    } else {
        DettaglioProgetto(stato, progetto)
    }
}

@Composable
private fun ElencoProgetti(stato: StatoApp) {
    var mostraCrea by remember { mutableStateOf(false) }
    var daRinominare by remember { mutableStateOf<File?>(null) }
    var daEliminare by remember { mutableStateOf<File?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Text("I tuoi progetti", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Crea un'app web o Android, poi modificala con l'editor e l'agente AI.",
                    color = Colori.TestoDebole
                )
                Spacer(Modifier.height(4.dp))
            }
            if (stato.progetti.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Colori.Superficie),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            StatoVuoto(
                                titolo = "Nessun progetto ancora",
                                descrizione = "Premi il pulsante + per creare il primo progetto: " +
                                    "un'app web da vedere subito in Anteprima, oppure un'app Android " +
                                    "Kotlin + Compose da compilare in APK con GitHub Actions.",
                                testoAzione = "Crea il primo progetto",
                                onAzione = { mostraCrea = true }
                            )
                        }
                    }
                }
            }
            items(stato.progetti, key = { it.absolutePath }) { progetto ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Colori.Superficie),
                    modifier = Modifier.fillMaxWidth().clickable { stato.apriProgetto(progetto) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Folder,
                            contentDescription = null,
                            tint = if (File(progetto, "index.html").exists()) Colori.Accento else Colori.Primario
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(progetto.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (File(progetto, "index.html").exists()) "App web"
                                else if (File(progetto, "app/build.gradle.kts").exists()) "App Android"
                                else "Progetto",
                                color = Colori.TestoDebole,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        MenuElemento(
                            onRinomina = { daRinominare = progetto },
                            onElimina = { daEliminare = progetto },
                            onDuplica = {
                                val copia = stato.archivio.duplicaProgetto(progetto)
                                stato.aggiornaProgetti()
                                stato.mostraMessaggio(
                                    if (copia != null) "Progetto duplicato: ${copia.name}"
                                    else "Duplicazione non riuscita."
                                )
                            }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(84.dp)) }
        }
        FloatingActionButton(
            onClick = { mostraCrea = true },
            containerColor = Colori.Primario,
            contentColor = Colori.Sfondo,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Nuovo progetto")
        }
    }

    if (mostraCrea) {
        DialogoNuovoProgetto(
            onChiudi = { mostraCrea = false },
            onCrea = { nome, tipo ->
                val creato = stato.archivio.creaProgetto(nome, tipo)
                mostraCrea = false
                if (creato != null) {
                    stato.aggiornaProgetti()
                    stato.apriProgetto(creato)
                    stato.mostraMessaggio("Progetto creato: ${creato.name}")
                } else {
                    stato.mostraMessaggio("Nome già usato o non valido: scegline un altro.")
                }
            }
        )
    }
    daRinominare?.let { progetto ->
        DialogoTesto(
            titolo = "Rinomina progetto",
            etichettaCampo = "Nuovo nome",
            valoreIniziale = progetto.name,
            testoConferma = "Rinomina",
            onChiudi = { daRinominare = null },
            onConferma = { nuovoNome ->
                val rinominato = stato.archivio.rinomina(progetto, nuovoNome)
                daRinominare = null
                stato.aggiornaProgetti()
                stato.mostraMessaggio(
                    if (rinominato != null) "Progetto rinominato: ${rinominato.name}"
                    else "Rinomina non riuscita: nome già usato o non valido."
                )
            }
        )
    }
    daEliminare?.let { progetto ->
        DialogoConferma(
            titolo = "Eliminare il progetto?",
            messaggio = "«${progetto.name}» e tutti i suoi file verranno eliminati definitivamente dal telefono.",
            onChiudi = { daEliminare = null },
            onConferma = {
                stato.archivio.elimina(progetto)
                daEliminare = null
                stato.aggiornaProgetti()
                stato.mostraMessaggio("Progetto eliminato: ${progetto.name}")
            }
        )
    }
}

@Composable
private fun DialogoNuovoProgetto(
    onChiudi: () -> Unit,
    onCrea: (String, TipoProgetto) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf(TipoProgetto.WEB) }
    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text("Nuovo progetto") },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome del progetto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                TipoProgetto.entries.forEach { opzione ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { tipo = opzione }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = tipo == opzione, onClick = { tipo = opzione })
                        Spacer(Modifier.width(8.dp))
                        Text(opzione.etichetta)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (nome.isNotBlank()) onCrea(nome.trim(), tipo) },
                enabled = nome.isNotBlank()
            ) { Text("Crea progetto") }
        },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Annulla") } }
    )
}

@Composable
private fun MenuElemento(
    onRinomina: () -> Unit,
    onElimina: () -> Unit,
    onDuplica: (() -> Unit)? = null
) {
    var aperto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { aperto = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Altre azioni")
        }
        DropdownMenu(expanded = aperto, onDismissRequest = { aperto = false }) {
            DropdownMenuItem(
                text = { Text("Rinomina") },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                onClick = { aperto = false; onRinomina() }
            )
            if (onDuplica != null) {
                DropdownMenuItem(
                    text = { Text("Duplica") },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                    onClick = { aperto = false; onDuplica() }
                )
            }
            DropdownMenuItem(
                text = { Text("Elimina", color = Colori.Errore) },
                leadingIcon = {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = Colori.Errore)
                },
                onClick = { aperto = false; onElimina() }
            )
        }
    }
}

/** Riga dell'albero file: elemento + livello di indentazione. */
private data class RigaFile(val file: File, val livello: Int)

private fun costruisciAlbero(cartella: File, espanse: Set<String>, livello: Int = 0): List<RigaFile> {
    val elementi = cartella.listFiles()
        ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        ?: return emptyList()
    val righe = mutableListOf<RigaFile>()
    for (elemento in elementi) {
        righe.add(RigaFile(elemento, livello))
        if (elemento.isDirectory && espanse.contains(elemento.absolutePath)) {
            righe.addAll(costruisciAlbero(elemento, espanse, livello + 1))
        }
    }
    return righe
}

@Composable
private fun DettaglioProgetto(stato: StatoApp, progetto: File) {
    val contesto = LocalContext.current
    val espanse = remember(progetto.absolutePath) { mutableStateListOf<String>() }
    var cartellaDiCreazione by remember { mutableStateOf<File?>(null) }
    var creaCartella by remember { mutableStateOf(false) }
    var daRinominare by remember { mutableStateOf<File?>(null) }
    var daEliminare by remember { mutableStateOf<File?>(null) }
    var mostraCompila by remember { mutableStateOf(false) }

    // versioneFile forza la rilettura dell'albero dopo ogni modifica
    val versione = stato.versioneFile
    val righe = remember(progetto.absolutePath, espanse.toList(), versione) {
        costruisciAlbero(progetto, espanse.toSet())
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { stato.progettoCorrente = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tutti i progetti")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(progetto.name, style = MaterialTheme.typography.titleLarge)
                Text("Tocca un file per aprirlo nell'editor", color = Colori.TestoDebole)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { creaCartella = false; cartellaDiCreazione = progetto }) {
                Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Nuovo file")
            }
            OutlinedButton(onClick = { creaCartella = true; cartellaDiCreazione = progetto }) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Cartella")
            }
            Button(onClick = { mostraCompila = true }) {
                Icon(Icons.Filled.Build, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Compila APK")
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(righe, key = { it.file.absolutePath }) { riga ->
                val file = riga.file
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable {
                            if (file.isDirectory) {
                                if (espanse.contains(file.absolutePath)) {
                                    espanse.remove(file.absolutePath)
                                } else {
                                    espanse.add(file.absolutePath)
                                }
                            } else {
                                stato.apriFile(file)
                            }
                        }
                        .padding(start = (8 + riga.livello * 20).dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            file.isDirectory && espanse.contains(file.absolutePath) ->
                                Icons.Filled.FolderOpen
                            file.isDirectory -> Icons.Filled.Folder
                            else -> Icons.Filled.Description
                        },
                        contentDescription = null,
                        tint = if (file.isDirectory) Colori.Secondario else Colori.TestoDebole
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        file.name,
                        modifier = Modifier.weight(1f),
                        fontWeight = if (file.isDirectory) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (file.isDirectory) {
                        IconButton(onClick = {
                            creaCartella = false
                            cartellaDiCreazione = file
                            if (!espanse.contains(file.absolutePath)) espanse.add(file.absolutePath)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = "Nuovo file in ${file.name}")
                        }
                    }
                    MenuElemento(
                        onRinomina = { daRinominare = file },
                        onElimina = { daEliminare = file }
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    cartellaDiCreazione?.let { cartella ->
        DialogoTesto(
            titolo = if (creaCartella) "Nuova cartella" else "Nuovo file",
            etichettaCampo = if (creaCartella) "Nome cartella" else "Nome file (es. pagina.html)",
            testoConferma = "Crea",
            onChiudi = { cartellaDiCreazione = null },
            onConferma = { nome ->
                val creato = if (creaCartella) {
                    stato.archivio.creaCartella(cartella, nome)
                } else {
                    stato.archivio.creaFile(cartella, nome)
                }
                cartellaDiCreazione = null
                stato.versioneFile++
                if (creato != null && !creaCartella) {
                    stato.apriFile(creato)
                } else {
                    stato.mostraMessaggio(
                        if (creato != null) "Creato: ${creato.name}"
                        else "Nome già usato o non valido."
                    )
                }
            }
        )
    }
    daRinominare?.let { file ->
        DialogoTesto(
            titolo = "Rinomina",
            etichettaCampo = "Nuovo nome",
            valoreIniziale = file.name,
            testoConferma = "Rinomina",
            onChiudi = { daRinominare = null },
            onConferma = { nuovoNome ->
                val rinominato = stato.archivio.rinomina(file, nuovoNome)
                daRinominare = null
                if (rinominato != null && stato.fileAperto?.absolutePath == file.absolutePath) {
                    stato.fileAperto = rinominato
                }
                stato.versioneFile++
                stato.mostraMessaggio(
                    if (rinominato != null) "Rinominato: ${rinominato.name}"
                    else "Rinomina non riuscita: nome già usato o non valido."
                )
            }
        )
    }
    daEliminare?.let { file ->
        DialogoConferma(
            titolo = "Eliminare?",
            messaggio = if (file.isDirectory) {
                "La cartella «${file.name}» e tutto il suo contenuto verranno eliminati definitivamente."
            } else {
                "Il file «${file.name}» verrà eliminato definitivamente."
            },
            onChiudi = { daEliminare = null },
            onConferma = {
                stato.archivio.elimina(file)
                if (stato.fileAperto?.absolutePath == file.absolutePath) {
                    stato.fileAperto = null
                    stato.contenutoEditor = ""
                    stato.contenutoSalvato = ""
                }
                daEliminare = null
                stato.versioneFile++
                stato.mostraMessaggio("Eliminato: ${file.name}")
            }
        )
    }
    if (mostraCompila) {
        DialogoCompilaApk(
            stato = stato,
            progetto = progetto,
            onChiudi = { mostraCompila = false },
            onCondividiZip = {
                mostraCompila = false
                stato.condividiZipProgetto(contesto, progetto)
            }
        )
    }
}

/**
 * Compilazione APK onesta: sul telefono non ci sono SDK Android e Gradle,
 * quindi l'app genera lo ZIP completo del progetto (con il workflow GitHub
 * Actions già incluso nel template Android) e lo condivide per la compilazione.
 */
@Composable
fun DialogoCompilaApk(
    stato: StatoApp,
    progetto: File,
    onChiudi: () -> Unit,
    onCondividiZip: () -> Unit
) {
    val eAndroid = File(progetto, "app/build.gradle.kts").exists()
    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text("Compila APK") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Sul telefono Android non include l'SDK e Gradle, quindi l'APK non può " +
                        "essere compilato direttamente qui dentro. Codice AI fa però tutto il resto:",
                    color = Colori.TestoDebole
                )
                Spacer(Modifier.height(10.dp))
                if (eAndroid) {
                    Text("1. Genera lo ZIP completo del progetto, workflow GitHub Actions incluso.")
                    Text("2. Carica lo ZIP (scompattato) in un repository GitHub.")
                    Text(
                        "3. GitHub compila l'APK gratis: scheda Actions → ultima esecuzione → " +
                            "scarica l'artefatto «app-debug-apk»."
                    )
                    Text(
                        "In alternativa apri la cartella in Android Studio sul computer: " +
                            "Build → Build APK(s)."
                    )
                } else {
                    Text(
                        "Questo è un progetto web: non serve un APK, lo vedi subito nella " +
                            "scheda Anteprima. Puoi comunque esportare lo ZIP per pubblicarlo " +
                            "su un hosting o trasformarlo in app."
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        onChiudi()
                        stato.scheda = Scheda.ANTEPRIMA
                    }) { Text("Vai all'anteprima") }
                }
            }
        },
        confirmButton = {
            Button(onClick = onCondividiZip) { Text("Genera e condividi ZIP") }
        },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Chiudi") } }
    )
}
