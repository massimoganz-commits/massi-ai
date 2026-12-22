package com.massi.agente

/**
 * Le regole di sicurezza di "Usa il telefono", decise dal programma e non dall'AI (niente Android qui: si provano con i test).
 * L'AI può sbagliare o farsi ingannare da un testo sullo schermo: questi controlli valgono sempre.
 * Idea presa da Mika (github.com/wangzan101/Mika, Apache-2.0): le azioni che non si annullano si riconoscono dal nome del tasto.
 */
object Regole {
    enum class Rischio { NIENTE, CONFERMA, MAI }

    // ---------- app in cui non entra mai ----------
    private val APP_VIETATE = Regex("bank|banca|banco|posteitaliane|postepay|bancoposta|paypal|satispay|nexi|revolut|\\bhype\\b|n26|wallet|walletnfcrel|intesa|unicredit|fineco|bper|crypto|binance|coinbase|trading|scommess|bitwarden|1password|onepassword|lastpass|keepass|dashlane|authenticator|authy|cieid|\\bspid\\b|\\bappio\\b|it\\.pagopa", RegexOption.IGNORE_CASE)
    /** Schermate in cui i tasti li tocca solo Massi: permessi e installazioni. */
    private val DI_SISTEMA = Regex("packageinstaller|permissioncontroller", RegexOption.IGNORE_CASE)

    fun vietata(pkg: String, nome: String, extra: String): Boolean =
        APP_VIETATE.containsMatchIn(pkg) || APP_VIETATE.containsMatchIn(nome) ||
            extra.split(",", "\n").map { it.trim().lowercase() }.filter { it.length > 1 }.any { it in nome.lowercase() || it == pkg.lowercase() }
    fun soloMassi(pkg: String) = DI_SISTEMA.containsMatchIn(pkg)

    // ---------- tasti ----------
    private fun parole(vararg p: String) = Regex("(?<![\\p{L}\\d])(${p.joinToString("|")})(?![\\p{L}\\d])", RegexOption.IGNORE_CASE)
    private val PAGARE = parole("paga", "pagare", "paga ora", "acquista", "acquistare", "compra", "compra ora", "ordina ora", "invia ordine", "conferma ordine", "completa ordine", "procedi all.ordine",
        "vai alla cassa", "cassa", "abbonati", "dona", "bonifico", "ricarica ora", "pay", "buy", "buy now", "checkout", "purchase", "place order", "order now", "subscribe for", "donate", "scommetti")
    private val AVVISARE = parole("invia", "inviare", "manda", "spedisci", "pubblica", "posta", "condividi", "inoltra", "rispondi", "commenta", "chiama", "videochiama", "chiamata", "videochiamata",
        "send", "post", "publish", "share", "forward", "reply", "comment", "call", "voice call", "video call",
        "elimina", "cancella", "rimuovi", "svuota", "disinstalla", "ripristina", "formatta", "inizializza", "blocca", "segnala", "esci", "disconnetti", "abbandona",
        "delete", "remove", "uninstall", "erase", "reset", "clear all", "clear data", "block", "report", "log out", "logout", "sign out", "leave",
        "accetta", "consenti", "autorizza", "installa", "conferma", "iscriviti", "registrati", "accedi", "prenota",
        "accept", "allow", "authorize", "install", "confirm", "sign up", "sign in", "log in", "book")
    private val INNOCUI = Regex("^(cancella|clear|elimina|rimuovi) (il )?(testo|ricerca|query|search|text|filtr\\p{L}*)|^(non|don.t) |ordina per|^(leggi|vedi|mostra|visualizza) |chiamate recenti|^(chiamate|calls)$", RegexOption.IGNORE_CASE)
    private val GENERICI = Regex("^(ok|s[iì]|yes|continua|avanti|continue|next|fatto|done|fine|procedi)[.! ]*$", RegexOption.IGNORE_CASE)
    private val ID_INVIO = Regex("(^|[_/.-])(send|submit|publish|share|post|delete|remove|call|buy|pay|checkout)([_-]?(btn|button|icon|message|fab))?$|(btn|button)[_-]?(send|submit|post|delete|call|pay)$", RegexOption.IGNORE_CASE)
    private val ID_PAGA = Regex("(^|[_/.-])(buy|pay|checkout|purchase)([_-]|$)", RegexOption.IGNORE_CASE)
    private val SOLDI = Regex("(€|\\$|£)\\s?\\d|\\d\\s?(€|\\$|£|euro\\b|EUR\\b)", RegexOption.IGNORE_CASE)

    /**
     * Quanto è rischioso toccare questo elemento.
     * [nome] = scritta o descrizione, [id] = nome tecnico, [schermo] = tutto il testo visibile, [dialogo] = è una finestrella, [scritto] = l'agente ha appena scritto qualcosa.
     */
    fun tocco(nome: String, id: String, schermo: String = "", dialogo: Boolean = false, scritto: Boolean = false): Rischio {
        val n = nome.trim().replace(Regex("\\s+"), " ")
        val corto = n.length <= 60          // una riga lunga (un messaggio, una notizia) non è un tasto
        if (corto && !INNOCUI.containsMatchIn(n)) {
            if (PAGARE.containsMatchIn(n)) return Rischio.MAI
            if (AVVISARE.containsMatchIn(n)) return Rischio.CONFERMA
        }
        if (ID_PAGA.containsMatchIn(id)) return Rischio.MAI
        if (ID_INVIO.containsMatchIn(id)) return Rischio.CONFERMA
        // "OK" e "Continua": dipende da cosa c'è scritto intorno
        if (GENERICI.matches(n)) {
            if (PAGARE.containsMatchIn(schermo) && SOLDI.containsMatchIn(schermo)) return Rischio.MAI
            if (dialogo && AVVISARE.containsMatchIn(schermo)) return Rischio.CONFERMA
        }
        // un'icona senza nome dopo aver scritto è quasi sempre "Invia"
        if (n.isBlank() && scritto) return Rischio.CONFERMA
        return Rischio.NIENTE
    }

    // ---------- campi ----------
    private val SEGRETI = Regex("password|passcode|\\bpin\\b|\\bcvv\\b|\\bcvc\\b|\\biban\\b|numero (della )?carta|card number|scadenza carta|codice (di sicurezza|fiscale|otp|di verifica)|\\botp\\b|verification code", RegexOption.IGNORE_CASE)
    fun campoSegreto(nome: String, id: String, password: Boolean) = password || SEGRETI.containsMatchIn(nome) || Regex("password|passwd|cvv|iban|card_?number|otp", RegexOption.IGNORE_CASE).containsMatchIn(id)
    private val RICERCA = Regex("cerca|ricerca|search|url|indirizzo web|address bar|query", RegexOption.IGNORE_CASE)
    /** Premere Invio in un campo di ricerca è innocuo, in una chat manda il messaggio. */
    fun invio(nome: String, id: String) = if (RICERCA.containsMatchIn(nome) || RICERCA.containsMatchIn(id)) Rischio.NIENTE else Rischio.CONFERMA

    /** Codici usa e getta e numeri di carta: all'AI arrivano coperti. */
    fun copri(t: String) = t.replace(Regex("(?<!\\d)(?:\\d[ -]?){13,19}(?!\\d)"), "•••• ").replace(Regex("(?i)((?:codice|code|otp|pin)\\b[^\\d\\n]{0,25})\\d{4,8}(?!\\d)"), "$1••••")
}
