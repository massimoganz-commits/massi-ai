package com.massi.ricette

import java.util.Locale

/* Stima di costo e calorie dagli ingredienti, con prezzi medi da supermercato italiano (fine 2026, indicativi) */
object Info {
    // parola chiave -> (€ al kg o al litro, kcal per 100 g, grammi di un "pezzo")
    private data class V(val eur: Double, val kcal: Int, val pezzo: Int = 100)
    private val T: List<Pair<Regex, V>> = listOf(
        "guanciale" to V(16.0, 650), "pancetta" to V(13.0, 600), "salsicc" to V(9.0, 300, 100), "prosciutto crudo" to V(28.0, 270), "prosciutto" to V(18.0, 200),
        "salame" to V(18.0, 400), "mortadella" to V(13.0, 310), "manzo|vitello|bistecc|spezzatino|fettin|tagliata" to V(17.0, 180), "macinat|carne" to V(10.0, 220),
        "agnello" to V(16.0, 230), "pollo|petto|sovracosc|cosce" to V(8.5, 150), "maiale|lonza|braciol|costin" to V(9.0, 240), "fegato" to V(9.0, 140), "trippa" to V(8.0, 90),
        "tonno" to V(14.0, 190, 80), "acciugh|alici" to V(28.0, 210, 5), "sgombro" to V(13.0, 200, 125), "baccal|merluzz|nasell" to V(14.0, 85), "salmone" to V(22.0, 200),
        "cozze" to V(4.5, 85), "vongole" to V(12.0, 75), "gamber" to V(16.0, 85), "calamar|seppi|polp" to V(14.0, 80),
        "parmigiano|grana" to V(18.0, 390), "pecorino" to V(16.0, 390), "mozzarella|fior di latte" to V(9.0, 250, 125), "provola|scamorza|caciocavallo|provolone" to V(12.0, 330),
        "ricotta" to V(6.5, 150), "feta" to V(11.0, 260), "gorgonzola" to V(12.0, 330), "formaggio" to V(13.0, 380), "burro" to V(10.0, 740), "panna" to V(6.0, 340),
        "latte" to V(1.5, 64), "yogurt" to V(3.5, 60), "uov" to V(4.8, 140, 55), "tuorl" to V(4.8, 320, 18),
        "pasta|spaghetti|bucatini|rigatoni|ditalini|penne|fusilli|linguine|ziti|vermicelli|orecchiette|maltagliati|fettuccine|tagliatelle|paccheri|mezze maniche" to V(1.9, 355),
        "gnocchi" to V(3.0, 160), "riso" to V(2.6, 350), "cous cous|couscous" to V(3.5, 360), "farina|semola|semolino" to V(1.1, 350), "pane|pancarr|panin|piadin|tortill" to V(3.5, 270, 60),
        "pangrattato" to V(3.0, 360), "lievito" to V(10.0, 100, 7), "zucchero" to V(1.3, 390), "miele" to V(10.0, 300), "cacao" to V(14.0, 360), "cioccolat" to V(13.0, 540),
        "mandorl|noc|nocciol|pinol|pistacch" to V(16.0, 600), "uvetta" to V(8.0, 300),
        "fagiol|ceci|lenticch|cannellin|borlott|piselli|fave" to V(3.2, 110, 240), "pelati|passata|polpa|pomodor" to V(1.6, 25, 120), "concentrato" to V(5.0, 90, 15),
        "patat" to V(1.4, 80, 200), "cipoll|cipollott" to V(1.6, 40, 100), "carot" to V(1.4, 40, 80), "sedano" to V(2.0, 15, 40), "aglio" to V(8.0, 120, 5),
        "zucchin" to V(2.2, 17, 200), "melanzan" to V(2.0, 25, 300), "peperon" to V(2.8, 30, 180), "zucca" to V(1.8, 25), "funghi" to V(7.0, 25),
        "spinaci|bietol|cicori|scarola|friariell|broccol|cavol|verza|carciof|puntarell|cime" to V(2.8, 30, 250), "insalat|lattug|rucola" to V(5.0, 18, 150),
        "fagiolini" to V(4.0, 30), "mais" to V(4.0, 90, 150), "cetriol" to V(2.0, 12, 200), "olive" to V(9.0, 150), "capperi" to V(20.0, 30, 10),
        "limon|lime|arancia" to V(2.2, 35, 120), "mele|mela" to V(2.0, 52, 180), "banan" to V(1.8, 90, 150), "frutti di bosco" to V(14.0, 50),
        "vino" to V(5.0, 80), "brodo" to V(1.0, 5), "aceto" to V(3.0, 20), "soia" to V(8.0, 60), "marmellata" to V(7.0, 250), "besciamella" to V(4.5, 140),
        "olio" to V(9.5, 900), "zafferano" to V(800.0, 300, 1), "spezie|curry|cumino|paprika|curcuma|garam|cannella|noce moscata|zenzero" to V(25.0, 300, 3),
    ).map { (k, v) -> Regex(k, RegexOption.IGNORE_CASE) to v }

    data class Stima(val totale: Double, val porzione: Double, val kcal: Int, val voci: List<Pair<String, Double>>)

    private fun grammi(riga: String, pezzo: Int): Double? {
        val r = riga.lowercase(Locale.ITALIAN)
        val m = Regex("^(\\d+(?:[.,]\\d+)?|\\d+/\\d+)\\s*(kg|g|gr|ml|l|litr\\w*|cucchiain\\w*|cucchia\\w*|bicchier\\w*|spicch\\w*|barattol\\w*|scatolett\\w*|fett\\w*|pizzic\\w*)?").find(r) ?: return null
        val n = m.groupValues[1].let { if (it.contains("/")) it.split("/").let { p -> p[0].toDouble() / p[1].toDouble() } else it.replace(",", ".").toDouble() }
        val u = m.groupValues[2]
        val tra = Regex("\\((\\d+)\\s*g\\)").find(r)?.groupValues?.get(1)?.toDoubleOrNull()
        return when {
            u == "kg" -> n * 1000; u == "g" || u == "gr" -> n; u == "ml" -> n; u == "l" || u.startsWith("litr") -> n * 1000
            u.startsWith("cucchiain") -> n * 5; u.startsWith("cucchia") -> n * 12; u.startsWith("bicchier") -> n * 120
            u.startsWith("spicch") -> n * 5; u.startsWith("barattol") || u.startsWith("scatolett") -> n * (tra ?: 240.0)
            u.startsWith("fett") -> n * 40; u.startsWith("pizzic") -> 1.0
            else -> n * pezzo
        }
    }

    fun stima(r: Ricetta, persone: Int): Stima {
        val f = persone.toDouble() / r.porz
        var tot = 0.0; var kcal = 0.0; val voci = ArrayList<Pair<String, Double>>()
        for (riga in r.ing) {
            val v = T.firstOrNull { it.first.containsMatchIn(riga) }?.second
            val g = v?.let { grammi(riga, it.pezzo) }
            val costo = when {
                v != null && g != null -> g / 1000.0 * v.eur * f
                v != null -> 0.15 * f // "olio, sale, pepe", "q.b."
                else -> 0.20 * f
            }
            if (v != null && g != null) kcal += g / 100.0 * v.kcal * f
            else if (riga.contains("olio", true)) kcal += 25 * 9 * f // un filo d'olio
            tot += costo; voci.add(riga to costo)
        }
        tot += 0.10 * persone // gas/luce, sale e varie
        return Stima(tot, tot / persone, (kcal / persone).toInt(), voci.sortedByDescending { it.second })
    }

    private val CARNE = Regex("guancial|pancett|salsicc|prosciutt|salame|mortadell|manzo|vitello|bistecc|spezzatin|macinat|carne|agnello|pollo|petto|sovracosc|maiale|lonz|braciol|costin|fegato|trippa|coda|pajata|osso|cotenna|strutto", RegexOption.IGNORE_CASE)
    private val PESCE = Regex("tonno|acciug|alici|sgombro|baccal|merluzz|nasell|salmone|cozze|vongole|gamber|calamar|seppi|polp|pesce", RegexOption.IGNORE_CASE)
    private val ANIMALE = Regex("uov|tuorl|latte(?! di (cocco|soia|mandorl))|burro|panna|formagg|parmigian|grana|pecorin|mozzarell|provol|scamorz|caciocavall|ricott|feta|gorgonzol|yogurt|miele|besciamell", RegexOption.IGNORE_CASE)
    private val GLUTINE = Regex("pasta|spaghett|bucatin|rigaton|ditalin|penne|fusill|linguin|ziti|vermicell|orecchiett|maltagliat|fettuccin|tagliatell|paccher|gnocchi|cous|farina(?! di (riso|mais|ceci))|semol|pane|pancarr|panin|piadin|tortill|pangrattat|biscott|orzo|farro|pastella|fogli|seitan|birra", RegexOption.IGNORE_CASE)
    private val LATTOSIO = Regex("latte(?! di (cocco|soia|mandorl))|burro|panna|formagg|parmigian|grana|pecorin|mozzarell|provol|scamorz|caciocavall|ricott|feta|gorgonzol|yogurt|besciamell", RegexOption.IGNORE_CASE)

    fun testo(r: Ricetta) = r.ing.joinToString(" ")
    fun vegetariano(r: Ricetta) = !CARNE.containsMatchIn(testo(r)) && !PESCE.containsMatchIn(testo(r))
    fun vegano(r: Ricetta) = vegetariano(r) && !ANIMALE.containsMatchIn(testo(r))
    fun senzaGlutine(r: Ricetta) = !GLUTINE.containsMatchIn(testo(r))
    fun senzaLattosio(r: Ricetta) = !LATTOSIO.containsMatchIn(testo(r))

    fun difficolta(r: Ricetta): String {
        val p = r.passi.size + r.ing.size / 3 + r.min / 25
        return if (p <= 6) "Facile" else if (p <= 9) "Media" else "Impegnativa"
    }

    fun conservazione(r: Ricetta): String = when (r.cat) {
        "Primi" -> if (r.ing.any { it.contains("brodo", true) || it.contains("fagiol", true) || it.contains("ceci", true) || it.contains("lenticch", true) })
            "In frigo 2 giorni in un contenitore chiuso. Si scalda in pentola con un goccio d'acqua." else "Meglio appena fatta. Avanzata: in frigo 1-2 giorni, poi in padella con un filo d'olio (ottima la frittata di pasta)."
        "Zuppe" -> "In frigo 3 giorni; si può congelare fino a 3 mesi (senza pasta dentro)."
        "Secondi" -> "In frigo 2 giorni ben coperto. Si scalda a fuoco basso con un cucchiaio d'acqua o di sugo."
        "Uova" -> "Da mangiare subito; la frittata si tiene 1 giorno in frigo ed è buona anche fredda nel panino."
        "Contorni" -> "In frigo 2-3 giorni. Le verdure ripassate in padella sono più buone il giorno dopo."
        "Pizze e pane" -> "Il giorno dopo in padella col coperchio o nel forno a 200 °C per 5 minuti. Si congela bene."
        "Dolci" -> "A temperatura ambiente 2-3 giorni sotto una campana; con creme o ricotta in frigo."
        else -> "In frigo 2 giorni in un contenitore chiuso."
    }

    fun euro(v: Double): String = String.format(Locale.ITALY, "%.2f €", v)
}
