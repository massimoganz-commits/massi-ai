package com.massi.agente

/** I comandi semplici si capiscono qui, subito e senza internet: chiama, apri, scatta, registra, torcia, manda un messaggio. Tutto il resto va all'AI. */
object Veloce {
    class Ordine(val azione: String, val chi: String = "", val testo: String = "", val app: String = "", val dire: String = "")
    private val GARBO = Regex("^(ehi |ok |senti |allora |dai )*(agente massi |agente |massi )?(per favore |per piacere |puoi |potresti |mi |vorrei che |devi )*", RegexOption.IGNORE_CASE)
    private fun norma(t: String) = t.lowercase().replace('’', '\'').replace(Regex("\\s+"), " ").trim().trimEnd('.', '!', '?')

    /** Le persone in rubrica che corrispondono all'inizio della frase, con quello che resta dopo il nome. */
    private fun persone(resto: String, rubrica: List<String>): Pair<List<String>, String> {
        val r = norma(resto)
        fun inizia(n: String) = r == n || r.startsWith("$n ") || r.startsWith("$n:") || r.startsWith("$n,")
        val intero = rubrica.filter { it.isNotBlank() && inizia(norma(it)) }.maxByOrNull { it.length }
        if (intero != null) return listOf(intero) to resto.trim().drop(intero.length)
        val primo = r.substringBefore(' ').trimEnd(':', ','); if (primo.length < 3) return emptyList<String>() to resto
        return rubrica.filter { n -> norma(n).split(' ').firstOrNull() == primo }.distinct() to resto.trim().drop(primo.length)
    }

    /** "Apri la calcolatrice e fai 6 per 8": aprire un'app installata E farci qualcosa. Si fa nell'app, non si risponde a voce. Foto, messaggi e chiamate hanno già la loro azione. */
    private val ALTRE = Regex("\\b(messagg\\w*|whatsapp|sms|telegram|chiama|telefona|foto|fotografia|selfie|video|registra\\w*|torcia)\\b")
    private val FAI = Regex("^(,|e |ed |poi |per |fai |fammi |calcola |cerca |scrivi |leggi |metti |trova |vai |guarda |dimmi |crea |aggiungi |attiva |disattiva |accendi |spegni |\\d).*")
    fun dentroApp(frase: String, app: List<String>): Boolean {
        val f = norma(frase.trim().replace(GARBO, "")); if (ALTRE.containsMatchIn(f)) return false
        val r = (Regex("^(apri|avvia|lancia|aprimi)( l'app| l'applicazione| app)?( di)? (.+)$").find(f) ?: return false).groupValues[4].replace(Regex("^(la |il |lo |le |i |gli |l')"), "").trim()
        val n = app.map { norma(it) }.filter { it.isNotBlank() && r.startsWith(it) && r.length > it.length && r[it.length] in " ,:" }.maxByOrNull { it.length } ?: return false
        return FAI.matches(r.drop(n.length).trimStart(' ', ':'))
    }

    /** Un conto semplice detto a voce ("6 per 8", "12,5 + 3", "100 diviso 4"): i tasti da premere, in ordine. Null se non è un conto semplice. */
    fun conto(frase: String): List<String>? {
        val f = norma(frase).replace(Regex("moltiplicato per|moltiplicato| per | x | × |×|\\*"), " * ").replace(Regex("diviso per|diviso|÷|/"), " / ").replace(Regex("\\bpi[uù]\\b|\\+"), " + ").replace(Regex("\\bmeno\\b|−|–|(?<=\\d) ?- ?(?=\\d)"), " - ")
        val m = Regex("\\d+([.,]\\d+)?( +[-+*/] +\\d+([.,]\\d+)?)+").findAll(f).toList().singleOrNull() ?: return null
        val resto = f.removeRange(m.range); if (resto.any { it.isDigit() } || "%" in resto || "radice" in resto || "perc" in resto || Regex("[-+*/]").containsMatchIn(resto)) return null
        return m.value.filter { it != ' ' }.map { if (it == '.') "," else it.toString() }
    }
    private val NOMI = mapOf("*" to "× x * per moltiplica moltiplicazione moltiplicato multiply multiplication times", "/" to "÷ / : diviso dividi divisione divide division", "+" to "+ più piu addizione somma aggiungi plus add addition",
        "-" to "− - – meno sottrazione sottrai minus subtract subtraction", "=" to "= uguale risultato calcola equals equal", "," to ", . virgola punto decimale comma point decimal")
    private val CIFRE = "zero uno due tre quattro cinque sei sette otto nove".split(" ")
    /** Il tasto della calcolatrice con questo nome è quello che cerco? */
    fun tasto(t: String, nome: String): Boolean { val n = nome.trim().lowercase(); return n == t || n in (NOMI[t]?.split(" ") ?: emptyList()) || t.length == 1 && t[0].isDigit() && n == CIFRE[t[0] - '0'] }

    fun capisci(frase: String, rubrica: List<String>, app: List<String>): Ordine? {
        val pulita = frase.trim().trimEnd('.', '!', '?').replace(GARBO, ""); val f = norma(pulita); if (f.isBlank()) return null
        fun quale(l: List<String>) = Ordine("rispondi", dire = "Ne ho più di uno: ${l.take(4).joinToString(", ")}. Dimmi nome e cognome.")
        Regex("^(chiama|telefona a|fai una chiamata a|fai una telefonata a) (.+)$").find(f)?.let { m ->
            val chi = pulita.trim().takeLast(m.groupValues[2].length); if (Regex("^[+\\d][\\d\\s]{5,}$").matches(chi)) return Ordine("chiama", chi, dire = "Chiamo $chi.")
            val (l, dopo) = persone(chi, rubrica); if (dopo.isNotBlank()) return null
            return when (l.size) { 0 -> null; 1 -> Ordine("chiama", l[0], dire = "Chiamo ${l[0]}."); else -> quale(l) }
        }
        if (Regex("^(scatta|scattami|fai|fammi|fare) (una |un |uno )?(foto|fotografia|selfie|video)( con la fotocamera| adesso| ora| subito)?$").matches(f)) return Ordine("foto", testo = if ("selfie" in f) "selfie" else if ("video" in f) "video" else "foto")
        if (Regex("^(ferma|fermati|stop|basta|smetti|termina|interrompi|salva).*registra").containsMatchIn(f)) return Ordine("registra", testo = "ferma")
        if (Regex("^(registra|registrami|inizia a registrare|comincia a registrare|avvia la registrazione|fai una registrazione|(apri|accendi|avvia) (il |la )?(registratore|registratore vocale|microfono|registrazione))$").matches(f)) return Ordine("registra", testo = "parti")
        Regex("^(accendi|spegni) (la )?(torcia|luce del telefono|pila)$").find(f)?.let { return Ordine("torcia", testo = if (it.groupValues[1] == "spegni") "spenta" else "accesa") }
        Regex("^(apri|avvia|lancia|aprimi|vai su)( l'app| l'applicazione| app)?( di)? (.+)$").find(f)?.let { m ->
            val n = m.groupValues[4].replace(Regex("^(la |il |lo |le |i |gli |l')"), "").trim()
            if (n == "fotocamera" || n == "camera") return Ordine("apri", app = "fotocamera", dire = "Apro la fotocamera.")
            val a = app.firstOrNull { norma(it) == n } ?: app.filter { norma(it).startsWith("$n ") || norma(it).endsWith(" $n") }.singleOrNull() ?: return null
            return Ordine("apri", app = a, dire = "Apro $a.")
        }
        Regex("^(manda|mandami|invia|scrivi)( un| una)?( messaggio| messaggino)?( su| con| di| un)?( whatsapp| sms)?( un)?( messaggio)? (a|ad) (.+)$").find(f)?.let { m ->
            if ("messag" !in f && "whatsapp" !in f && "sms" !in f) return null
            val (l, dopo) = persone(pulita.trim().takeLast(m.groupValues[9].length), rubrica); if (l.isEmpty()) return null; if (l.size > 1) return quale(l)
            val sms = "sms" in f
            val t = dopo.trim().trimStart(':', ',').trim().replace(Regex("^(su whatsapp|con whatsapp|per sms)[:,]? ?", RegexOption.IGNORE_CASE), "").replace(Regex("^(e )?(che|dicendo che|dicendo|scrivendo|digli che|dille che|digli|dille|scrivigli|scrivile|con scritto|scrivi)[:,]? ", RegexOption.IGNORE_CASE), "").trim()
            if (t.isBlank()) return null
            return Ordine(if (sms) "sms" else "whatsapp", l[0], t.replaceFirstChar { it.uppercase() }, dire = "Mando a ${l[0]}: $t.")
        }
        return null
    }
}
