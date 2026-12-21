package com.massi.codiceai

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.massi.codiceai.agente.ClienteAI
import com.massi.codiceai.agente.EsitoAI
import com.massi.codiceai.agente.ImpostazioniAI
import com.massi.codiceai.agente.MessaggioChat
import com.massi.codiceai.dati.ArchivioProgetti
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Schede principali dell'app. */
enum class Scheda(val etichetta: String) {
    PROGETTI("Progetti"),
    EDITOR("Editor"),
    AGENTE("Agente"),
    TERMINALE("Terminale"),
    ANTEPRIMA("Anteprima")
}

/**
 * Stato condiviso dell'app: progetto corrente, file aperto, chat, terminale.
 * I dati veri (progetti e file) vivono sul disco, qui c'è solo lo stato della schermata.
 */
class StatoApp(contesto: Context) {

    val archivio = ArchivioProgetti(contesto.applicationContext)
    val impostazioni = ImpostazioniAI(contesto.applicationContext)

    var scheda by mutableStateOf(Scheda.PROGETTI)

    // --- Progetti e file ---
    val progetti = mutableStateListOf<File>()
    var progettoCorrente by mutableStateOf<File?>(null)
    /** Incrementato a ogni modifica ai file, per ridisegnare l'albero. */
    var versioneFile by mutableStateOf(0)

    // --- Editor ---
    var fileAperto by mutableStateOf<File?>(null)
    var contenutoEditor by mutableStateOf("")
    var contenutoSalvato by mutableStateOf("")
    val modificheNonSalvate: Boolean
        get() = contenutoEditor != contenutoSalvato

    // --- Chat agente ---
    val messaggi = mutableStateListOf<MessaggioChat>()
    var agenteStaRispondendo by mutableStateOf(false)

    // --- Terminale ---
    val righeTerminale = mutableStateListOf<String>()
    val cronologiaComandi = mutableStateListOf<String>()
    var comandoInEsecuzione by mutableStateOf(false)

    // --- Messaggi brevi (snackbar) ---
    var messaggioBreve by mutableStateOf<String?>(null)

    init {
        aggiornaProgetti()
        if (messaggi.isEmpty()) {
            messaggi.add(
                MessaggioChat(
                    daUtente = false,
                    testo = "Ciao Massi! Sono il tuo agente di programmazione. " +
                        "Apri un file nell'editor e chiedimi di spiegarlo, correggerlo o migliorarlo: " +
                        "se ti propongo codice, potrai applicarlo al file con un tocco.\n\n" +
                        "Prima di iniziare, inserisci la tua chiave API nelle impostazioni " +
                        "(icona ingranaggio in alto a destra)."
                )
            )
        }
        if (righeTerminale.isEmpty()) {
            righeTerminale.add("Terminale Codice AI — shell di Android (/system/bin/sh).")
            righeTerminale.add("Ogni comando gira nella cartella del progetto aperto.")
            righeTerminale.add("Prova: ls, pwd, cat index.html, echo ciao > prova.txt")
            righeTerminale.add("")
        }
    }

    fun mostraMessaggio(testo: String) {
        messaggioBreve = testo
    }

    fun aggiornaProgetti() {
        progetti.clear()
        progetti.addAll(archivio.elencoProgetti())
        if (progettoCorrente != null && progettoCorrente?.exists() != true) {
            progettoCorrente = null
        }
    }

    fun apriProgetto(progetto: File) {
        progettoCorrente = progetto
        fileAperto = null
        contenutoEditor = ""
        contenutoSalvato = ""
        versioneFile++
    }

    fun apriFile(file: File) {
        try {
            val testo = file.readText()
            fileAperto = file
            contenutoEditor = testo
            contenutoSalvato = testo
            scheda = Scheda.EDITOR
        } catch (e: Exception) {
            mostraMessaggio("Non riesco ad aprire ${file.name}: ${e.message}")
        }
    }

    fun salvaFileAperto() {
        val file = fileAperto ?: return
        try {
            file.writeText(contenutoEditor)
            contenutoSalvato = contenutoEditor
            versioneFile++
            mostraMessaggio("Salvato: ${file.name}")
        } catch (e: Exception) {
            mostraMessaggio("Salvataggio non riuscito: ${e.message}")
        }
    }

    /** Sostituisce il contenuto dell'editor con il codice proposto dall'agente (da salvare poi). */
    fun applicaCodiceAlFile(codice: String) {
        if (fileAperto == null) {
            mostraMessaggio("Apri prima un file nell'editor, poi applica il codice.")
            return
        }
        contenutoEditor = codice
        scheda = Scheda.EDITOR
        mostraMessaggio("Codice applicato a ${fileAperto?.name}. Controllalo e premi Salva.")
    }

    fun inviaMessaggioAgente(testo: String, ambito: CoroutineScope) {
        val pulito = testo.trim()
        if (pulito.isEmpty() || agenteStaRispondendo) return
        messaggi.add(MessaggioChat(daUtente = true, testo = pulito))
        agenteStaRispondendo = true
        val cronologia = messaggi.toList()
        val nomeFile = fileAperto?.name
        val contenutoFile = if (fileAperto != null) contenutoEditor else null
        ambito.launch {
            val esito = withContext(Dispatchers.IO) {
                ClienteAI.invia(impostazioni, cronologia, nomeFile, contenutoFile)
            }
            agenteStaRispondendo = false
            when (esito) {
                is EsitoAI.Successo ->
                    messaggi.add(MessaggioChat(daUtente = false, testo = esito.testo))
                is EsitoAI.Errore ->
                    messaggi.add(MessaggioChat(daUtente = false, testo = "⚠️ " + esito.messaggio))
            }
        }
    }

    fun eseguiComando(comando: String, ambito: CoroutineScope) {
        val pulito = comando.trim()
        if (pulito.isEmpty() || comandoInEsecuzione) return
        val cartella = progettoCorrente
        righeTerminale.add("$ $pulito")
        if (cronologiaComandi.lastOrNull() != pulito) cronologiaComandi.add(pulito)
        if (cartella == null) {
            righeTerminale.add("Nessun progetto aperto: apri un progetto dalla scheda Progetti.")
            righeTerminale.add("")
            return
        }
        comandoInEsecuzione = true
        ambito.launch {
            val uscita = withContext(Dispatchers.IO) {
                try {
                    val processo = ProcessBuilder("/system/bin/sh", "-c", pulito)
                        .directory(cartella)
                        .redirectErrorStream(true)
                        .start()
                    val testo = processo.inputStream.bufferedReader().readText()
                    val codiceUscita = processo.waitFor()
                    testo.trimEnd() to codiceUscita
                } catch (e: Exception) {
                    ("Errore: ${e.message}") to -1
                }
            }
            if (uscita.first.isNotEmpty()) {
                uscita.first.lines().forEach { righeTerminale.add(it) }
            }
            if (uscita.second != 0) {
                righeTerminale.add("[codice di uscita: ${uscita.second}]")
            }
            righeTerminale.add("")
            comandoInEsecuzione = false
            versioneFile++ // i comandi possono aver creato o modificato file
        }
    }

    /** Genera lo ZIP del progetto e apre la condivisione di Android. */
    fun condividiZipProgetto(contesto: Context, progetto: File) {
        val zip = archivio.creaZipProgetto(progetto)
        if (zip == null) {
            mostraMessaggio("Creazione dello ZIP non riuscita.")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                contesto,
                contesto.packageName + ".fileprovider",
                zip
            )
            val intento = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Progetto ${progetto.name}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            contesto.startActivity(Intent.createChooser(intento, "Condividi il progetto (ZIP)"))
        } catch (e: Exception) {
            mostraMessaggio("Condivisione non riuscita: ${e.message}")
        }
    }
}
