package com.massi.stati

/** Dove WhatsApp tiene gli stati già visti. Solo testo, senza Android: si prova con CartelleTest. */
enum class Fonte(val pacchetto: String, val cartella: String, val nome: String) {
    WA("com.whatsapp", "WhatsApp", "WhatsApp"), WB("com.whatsapp.w4b", "WhatsApp Business", "WhatsApp Business");
    /** la cartella da aprire quando si chiede il permesso */
    val daAprire get() = "primary:Android/media/$pacchetto"
}

object Cartelle {
    private const val FINE = "Media/.Statuses"
    /** Il permesso copre la cartella scelta e quello che c'è sotto: le strade possibili, solo se ci stanno dentro. */
    fun strade(scelta: String, f: Fonte): List<String> {
        val s = scelta.trimEnd('/')
        if (s.endsWith("/.Statuses")) return if (diFonte(s, f)) listOf(s) else emptyList()
        val vol = s.substringBefore(':', "primary")
        return listOf("$vol:Android/media/${f.pacchetto}/${f.cartella}/$FINE", "$vol:${f.cartella}/$FINE").filter { dentro(it, s) }
    }
    /** WhatsApp con più numeri: un'altra cartella per ogni numero */
    fun conti(scelta: String, f: Fonte): String? { val s = scelta.trimEnd('/'); val vol = s.substringBefore(':', "primary")
        return "$vol:Android/media/${f.pacchetto}/${f.cartella}/accounts".takeIf { dentro(it, s) } }
    fun delConto(conto: String) = "$conto/$FINE"
    fun giusta(scelta: String, f: Fonte) = strade(scelta, f).isNotEmpty()
    private fun dentro(strada: String, sopra: String) = strada == sopra || strada.startsWith(if (sopra.endsWith(":")) sopra else "$sopra/")
    private fun diFonte(s: String, f: Fonte) = "/${f.pacchetto}/" in s || s.substringAfter(':').startsWith("${f.cartella}/")

    fun video(mime: String, nome: String) = mime.startsWith("video/") || nome.substringAfterLast('.').lowercase() in setOf("mp4", "3gp", "mkv", "webm")
    fun foto(mime: String, nome: String) = mime.startsWith("image/") || nome.substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif")
    fun nomeSalvato(nome: String) = "Stato_" + nome.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
