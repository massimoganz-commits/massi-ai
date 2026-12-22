package com.massi.codice

import org.json.JSONObject
import java.io.File

/**
 * Cosa può usare un'app creata: lo si legge dal codice, e Massi può accendere o spegnere a mano in "Crea APK".
 * Nel guscio i permessi ci sono tutti: quelli che non servono si spengono cambiandone il nome nel manifest
 * (Android ignora un permesso che non esiste), così una calcolatrice non chiede mai la fotocamera.
 */
object Permessi {
    enum class Cosa(val nome: String, val simbolo: String, val android: List<String>) {
        FOTOCAMERA("Fotocamera", "📷", listOf("android.permission.CAMERA")),
        MICROFONO("Microfono", "🎤", listOf("android.permission.RECORD_AUDIO", "android.permission.MODIFY_AUDIO_SETTINGS")),
        POSIZIONE("Posizione", "📍", listOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION")),
    }

    /** Cosa usa questo codice (HTML e JavaScript insieme). */
    fun nelCodice(t: String): Set<Cosa> {
        val s = mutableSetOf<Cosa>()
        if (Regex("geolocation\\b").containsMatchIn(t)) s += Cosa.POSIZIONE
        if (Regex("html5-?qrcode|instascan|zxing|quagga", RegexOption.IGNORE_CASE).containsMatchIn(t)) s += Cosa.FOTOCAMERA
        if (Regex("\\bgetUserMedia\\b").containsMatchIn(t)) {
            val acceso = "[\"']?\\s*:\\s*(?!\\s*(false|null|undefined)\\b)"
            val video = Regex("(?<![\\w.])[\"']?video$acceso").containsMatchIn(t) || "facingMode" in t
            val audio = Regex("(?<![\\w.])[\"']?audio$acceso").containsMatchIn(t)
            if (video || !audio) s += Cosa.FOTOCAMERA
            if (audio || !video) s += Cosa.MICROFONO
        }
        return s
    }

    private fun trovati(p: File): Set<Cosa> = nelCodice(p.walkTopDown().onEnter { !it.name.startsWith(".") || it == p }
        .filter { it.isFile && it.extension.lowercase() in setOf("html", "htm", "js", "mjs") && it.length() < 2_000_000 }.joinToString("\n") { it.readText() })

    private fun scelte(p: File) = File(p, ".permessi.json")
    private fun json(p: File) = try { JSONObject(scelte(p).readText()) } catch (_: Exception) { JSONObject() }

    /** Quelli trovati nel codice, corretti dalle scelte fatte a mano. */
    fun leggi(p: File): Set<Cosa> { val t = trovati(p); val j = json(p); return Cosa.entries.filter { if (j.has(it.name)) j.getBoolean(it.name) else it in t }.toSet() }
    fun imposta(p: File, c: Cosa, si: Boolean) { scelte(p).writeText(json(p).put(c.name, si).toString()) }

    /** I cambi da fare nel manifest del guscio per lasciare accesi solo questi. */
    fun cambi(accesi: Set<Cosa>): Map<String, String> = Cosa.entries.filter { it !in accesi }.flatMap { it.android }.associateWith { "com.massi.spento." + it.substringAfterLast('.') }

    fun elenco(s: Set<Cosa>) = s.map { it.nome.lowercase() }.let { if (it.size < 2) it.joinToString() else it.dropLast(1).joinToString() + " e " + it.last() }
}
