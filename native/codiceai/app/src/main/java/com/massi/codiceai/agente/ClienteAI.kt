package com.massi.codiceai.agente

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Un messaggio della conversazione con l'agente. */
data class MessaggioChat(
    val daUtente: Boolean,
    val testo: String
)

/**
 * Impostazioni dell'agente AI, salvate nelle SharedPreferences dell'app.
 * L'URL base deve essere compatibile con l'API OpenAI
 * (endpoint POST {urlBase}/chat/completions).
 */
class ImpostazioniAI(contesto: Context) {
    private val preferenze = contesto.getSharedPreferences("agente_ai", Context.MODE_PRIVATE)

    var chiaveApi: String
        get() = preferenze.getString("chiave_api", "") ?: ""
        set(valore) = preferenze.edit().putString("chiave_api", valore.trim()).apply()

    var urlBase: String
        get() = preferenze.getString("url_base", URL_PREDEFINITO) ?: URL_PREDEFINITO
        set(valore) = preferenze.edit()
            .putString("url_base", valore.trim().trimEnd('/').ifEmpty { URL_PREDEFINITO })
            .apply()

    var modello: String
        get() = preferenze.getString("modello", MODELLO_PREDEFINITO) ?: MODELLO_PREDEFINITO
        set(valore) = preferenze.edit()
            .putString("modello", valore.trim().ifEmpty { MODELLO_PREDEFINITO })
            .apply()

    companion object {
        const val URL_PREDEFINITO = "https://api.openai.com/v1"
        const val MODELLO_PREDEFINITO = "gpt-4o-mini"
    }
}

/** Esito di una richiesta all'agente: testo di risposta oppure errore in italiano. */
sealed class EsitoAI {
    data class Successo(val testo: String) : EsitoAI()
    data class Errore(val messaggio: String) : EsitoAI()
}

/**
 * Cliente HTTPS per API compatibili OpenAI.
 * Usa solo HttpURLConnection e org.json, inclusi in Android: nessuna dipendenza extra.
 * Va chiamato da un thread di background (Dispatchers.IO).
 */
object ClienteAI {

    fun invia(
        impostazioni: ImpostazioniAI,
        cronologia: List<MessaggioChat>,
        nomeFileAperto: String?,
        contenutoFileAperto: String?
    ): EsitoAI {
        if (impostazioni.chiaveApi.isBlank()) {
            return EsitoAI.Errore(
                "Manca la chiave API. Apri le impostazioni (icona ingranaggio in alto) " +
                    "e inserisci la tua chiave per parlare con l'agente."
            )
        }

        val corpo = JSONObject().apply {
            put("model", impostazioni.modello)
            put("temperature", 0.4)
            val messaggi = JSONArray()

            val istruzioni = StringBuilder(
                "Sei un assistente di programmazione dentro l'app Codice AI. " +
                    "Rispondi in italiano, in modo chiaro e concreto. " +
                    "Quando proponi codice, mettilo in un blocco ``` con il linguaggio, " +
                    "così l'utente può applicarlo al file aperto con un tocco. " +
                    "Se ti viene chiesto di modificare il file aperto, restituisci il file " +
                    "completo e aggiornato in un unico blocco di codice."
            )
            if (!nomeFileAperto.isNullOrBlank() && contenutoFileAperto != null) {
                istruzioni.append("\n\nFile attualmente aperto: ").append(nomeFileAperto)
                istruzioni.append("\n```\n")
                istruzioni.append(contenutoFileAperto.take(12_000))
                istruzioni.append("\n```")
            }
            messaggi.put(JSONObject().put("role", "system").put("content", istruzioni.toString()))

            // Ultimi 20 messaggi per non superare i limiti del modello
            cronologia.takeLast(20).forEach { messaggio ->
                messaggi.put(
                    JSONObject()
                        .put("role", if (messaggio.daUtente) "user" else "assistant")
                        .put("content", messaggio.testo)
                )
            }
            put("messages", messaggi)
        }

        var connessione: HttpURLConnection? = null
        return try {
            val url = URL(impostazioni.urlBase.trimEnd('/') + "/chat/completions")
            connessione = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 30_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer " + impostazioni.chiaveApi)
            }
            connessione.outputStream.use { it.write(corpo.toString().toByteArray(Charsets.UTF_8)) }

            val codice = connessione.responseCode
            val flusso = if (codice in 200..299) connessione.inputStream else connessione.errorStream
            val risposta = flusso?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { lettore ->
                    lettore.readText()
                }
            } ?: ""

            if (codice !in 200..299) {
                val dettaglio = try {
                    JSONObject(risposta).optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                } catch (e: Exception) {
                    null
                }
                val spiegazione = when (codice) {
                    401 -> "Chiave API non valida o scaduta (errore 401). Controllala nelle impostazioni."
                    403 -> "Accesso negato dal servizio (errore 403). Controlla chiave e permessi."
                    404 -> "Modello o indirizzo non trovato (errore 404). Controlla URL base e nome del modello."
                    429 -> "Troppe richieste o credito esaurito (errore 429). Riprova tra poco."
                    in 500..599 -> "Il servizio AI ha un problema temporaneo (errore $codice). Riprova tra poco."
                    else -> "Il servizio AI ha risposto con errore $codice."
                }
                EsitoAI.Errore(if (dettaglio != null) "$spiegazione\nDettaglio: $dettaglio" else spiegazione)
            } else {
                val testo = JSONObject(risposta)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                if (testo.isNullOrEmpty()) {
                    EsitoAI.Errore("Il servizio AI ha risposto senza testo. Riprova.")
                } else {
                    EsitoAI.Successo(testo)
                }
            }
        } catch (e: Exception) {
            EsitoAI.Errore(
                "Connessione non riuscita: ${e.message ?: "errore sconosciuto"}.\n" +
                    "Controlla la connessione internet e l'URL base nelle impostazioni."
            )
        } finally {
            connessione?.disconnect()
        }
    }

    /** Estrae il primo blocco di codice ```...``` da una risposta, se presente. */
    fun estraiBloccoCodice(testo: String): String? {
        val regex = Regex("```[A-Za-z0-9_+-]*\\n([\\s\\S]*?)```")
        return regex.find(testo)?.groupValues?.get(1)?.trimEnd('\n')
    }
}
