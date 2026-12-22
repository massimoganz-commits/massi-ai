package com.massi.agente

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VeloceTest {
    private val r = listOf("Francesco Fotografo", "Francesco Bianchi", "Soraya", "Peppe", "Mamma", "Marco Rossi", "Anna Maria Verdi")
    private val a = listOf("Gmail", "WhatsApp", "WhatsApp Business", "Fotocamera", "YouTube", "Google Maps")
    private fun v(t: String) = Veloce.capisci(t, r, a)?.let { "${it.azione}|${it.chi}|${it.testo}|${it.app}" }
    @Test fun chiama() { assertEquals("chiama|Soraya||", v("Chiama Soraya")); assertEquals("chiama|Marco Rossi||", v("per favore telefona a Marco")); assertEquals("chiama|Anna Maria Verdi||", v("chiama anna maria verdi.")); assertEquals("rispondi|||", v("Chiama Francesco")); assertEquals("chiama|333 1234567||", v("chiama 333 1234567")); assertNull(v("chiama il parrucchiere di Casteggio")); assertNull(v("chiama Soraya e dille che arrivo")) }
    @Test fun messaggi() { assertEquals("whatsapp|Soraya|Arrivo alle 8|", v("Manda un WhatsApp a Soraya: arrivo alle 8")); assertEquals("whatsapp|Peppe|Arrivo tardi|", v("manda un messaggio su whatsapp a Peppe arrivo tardi")); assertEquals("whatsapp|Mamma|Sto bene|", v("Scrivi un messaggio a mamma che sto bene")); assertEquals("sms|Marco Rossi|Ci vediamo domani|", v("manda un sms a Marco Rossi ci vediamo domani")); assertNull(v("manda un whatsapp a Soraya")); assertNull(v("scrivi una poesia a Soraya")) }
    @Test fun telefono() { assertEquals("foto||foto|", v("Scatta una foto")); assertEquals("foto||selfie|", v("fai un selfie")); assertEquals("registra||parti|", v("Apri il registratore")); assertEquals("registra||parti|", v("apri il microfono")); assertEquals("registra||ferma|", v("ferma la registrazione")); assertEquals("torcia||accesa|", v("accendi la torcia")); assertEquals("apri|||fotocamera", v("Apri la fotocamera")); assertEquals("apri|||Gmail", v("apri Gmail")); assertEquals("apri|||WhatsApp", v("agente apri whatsapp")); assertEquals("apri|||Google Maps", v("apri maps")) }
    @Test fun dentro() { val l = a + listOf("Calcolatrice", "Impostazioni")
        for (t in listOf("Apri la calcolatrice e fai 6 per 8", "apri calcolatrice 5 * 5", "agente apri la calcolatrice, fai 7 più 8", "Apri Gmail e leggi l'ultima email", "apri le impostazioni e attiva il tema scuro", "apri google maps e cerca Voghera")) assertEquals(t, true, Veloce.dentroApp(t, l))
        for (t in listOf("apri la calcolatrice", "quanto fa 6 per 8", "apri whatsapp e manda un messaggio a Soraya", "apri la fotocamera e scatta una foto", "apri whatsapp business", "apri il frigo e dimmi cosa c'è")) assertEquals(t, false, Veloce.dentroApp(t, l)) }
    @Test fun conti() { fun c(t: String) = Veloce.conto(t)?.joinToString("")
        assertEquals("6*8", c("Apri la calcolatrice e fai 6 per 8")); assertEquals("5*5", c("apri calcolatrice 5 * 5")); assertEquals("7+8", c("fai 7 più 8")); assertEquals("100/4", c("fai 100 diviso 4")); assertEquals("12,5-3", c("fai 12,5 meno 3"))
        assertNull(c("fai il 20% di 50")); assertNull(c("apri la calcolatrice")); assertNull(c("fai la radice di 9 per 2")) }
    @Test fun calcolatriceVivo() {
        // nomi dei tasti come li descrivono le calcolatrici Vivo/Google in italiano, piu gli id tecnici
        assertTrue(Veloce.tasto("*", "moltiplicazione")); assertTrue(Veloce.tasto("*", "×")); assertTrue(Veloce.tasto("*", "", "op_mul"))
        assertTrue(Veloce.tasto("/", "divisione")); assertTrue(Veloce.tasto("+", "più")); assertTrue(Veloce.tasto("-", "meno"))
        assertTrue(Veloce.tasto("=", "uguale")); assertTrue(Veloce.tasto("=", "", "eq")); assertTrue(Veloce.tasto(",", "virgola"))
        assertTrue(Veloce.tasto("6", "sei")); assertTrue(Veloce.tasto("6", "6 · tasto")); assertTrue(Veloce.tasto("7", "", "digit7"))
        assertFalse(Veloce.tasto("1", "10")); assertFalse(Veloce.tasto("*", "per cento")); assertFalse(Veloce.tasto("+", "più o meno"))
        assertTrue(Veloce.tastoCancella("AC")); assertTrue(Veloce.tastoCancella("cancella tutto")); assertTrue(Veloce.tastoCancella("", "clr"))
        assertFalse(Veloce.tastoCancella("cancella"))
    }
    @Test fun contoParoleERisultato() {
        assertEquals("6*8", Veloce.conto("apri la calcolatrice e fai sei per otto")?.joinToString(""))
        assertEquals("48", Veloce.risultato(listOf("6", "*", "8")))
        assertEquals("14", Veloce.risultato(listOf("2", "+", "3", "*", "4")))
        assertEquals("2,5", Veloce.risultato(listOf("1", "0", "/", "4")))
        assertNull(Veloce.risultato(listOf("1", "/", "0")))
    }
    @Test fun risultatoVisto() {
        assertTrue(Veloce.siVede("48", "campo \"48\"")); assertTrue(Veloce.siVede("1234", "1.234")); assertTrue(Veloce.siVede("1234567", "1.234.567")); assertTrue(Veloce.siVede("2,5", "2,5")); assertTrue(Veloce.siVede("-3", "= -3"))
        assertFalse(Veloce.siVede("48", "6×8")); assertFalse(Veloce.siVede("48", "4,8")); assertFalse(Veloce.siVede("3", "-3")); assertTrue(Veloce.tasto(",", ".")); assertFalse(Veloce.tasto("=", "", "result"))
    }
    @Test fun tastiVivoVeri() { // letti dal V2413 di Massi il 22/12/2026
        assertFalse(Veloce.tasto("+", "Aggiungi il valore e il valore in memoria", "madd")); assertFalse(Veloce.tasto("-", "Sottrai il valore dal valore della memoria", "mminus"))
        assertTrue(Veloce.tastoId("7", "digit_7")); assertTrue(Veloce.tastoId("*", "op_mul")); assertTrue(Veloce.tastoId("=", "eq")); assertTrue(Veloce.tastoId(",", "dec_point")); assertTrue(Veloce.tasto("*", "Moltiplica"))
        assertTrue(Veloce.tastoCancella("Cancella", "clr")); assertFalse(Veloce.tastoCancella("Cancella memoria", "mc")); assertFalse(Veloce.tasto("+", "Cambia simbolo", "positive_and_negative")) }
    @Test fun dentroAlias() {
        assertEquals(true, Veloce.dentroApp("Apri la calcolatrice e fai 6 per 8", listOf("Calculator", "Gmail")))
        assertEquals(true, Veloce.dentroApp("Apri le impostazioni e attiva il tema scuro", listOf("Settings")))
        assertEquals(false, Veloce.dentroApp("Apri la calcolatrice", listOf("Calculator")))
    }
    @Test fun allAI() { assertNull(v("Leggi l'ultima email che mi è arrivata")); assertNull(v("dammi la ricetta della carbonara")); assertNull(v("trovami un parrucchiere qui vicino")); assertNull(v("apri gmail e leggi l'ultima email")); assertNull(v("crea un pdf con la lista della spesa")) }
    @Test fun datoGiusto() {
        val o = "Guarda nelle impostazioni la versione di Android e dimmela"
        val letto = Veloce.righe("[1] tasto \"Versione Android · 17\"\n[2] lista (si scorre)\nVersione kernel\n6.6.127-android15-8\n[3] tasto senza nome (back)")
        assertEquals(listOf("Versione Android · 17", "Versione kernel", "6.6.127-android15-8"), letto)
        assertTrue(Veloce.dubbio(o, "Versione kernel 6.6.127-android15-8", "Hai Android 15.", letto) != null)
        assertTrue(Veloce.dubbio(o, "", "La versione è la 15 (numero kernel 6.6.127-android15-8).", letto) != null)
        assertTrue(Veloce.dubbio(o, "Batteria 80 per cento", "Hai l'80%.", letto) != null)
        assertTrue(Veloce.dubbio(o, "", "Hai Android 17.", letto) != null)
        assertNull(Veloce.dubbio(o, "Versione Android · 17", "Hai Android 17.", letto))
        assertNull(Veloce.dubbio("dimmi la versione del kernel", "Versione kernel 6.6.127-android15-8", "Il kernel è 6.6.127.", letto))
        assertNull(Veloce.dubbio(o, "", "Fatto.", letto))
    }
    @Test fun datoCerto() {
        val d = listOf("Versione Android: 17", "Marca e modello: vivo V2413", "Aggiornamento di sicurezza: 2026-12-01", "Batteria: 80%", "Memoria interna libera: 120 GB")
        for (o in listOf("Guarda nelle impostazioni la versione di Android di questo telefono e dimmela", "che versione di Android ho?", "Apri le impostazioni e dimmi che Android ho")) assertEquals(o, "Hai Android 17.", Veloce.certo(o, d)?.second)
        for (o in listOf("Apri le impostazioni e dimmi quanta batteria ha il telefono", "quanta batteria c'è")) assertEquals(o, "Batteria: 80%.", Veloce.certo(o, d)?.second)
        assertEquals("Il telefono è un vivo V2413.", Veloce.certo("dimmi il modello del telefono", d)?.second)
        assertEquals("Hai 120 GB liberi nella memoria interna.", Veloce.certo("quanto spazio libero ho sul telefono", d)?.second)
        for (o in listOf("dimmi la versione di Android e mandala a Peppe", "dimmi la versione del kernel android", "quanta batteria ha l'orologio", "apri le impostazioni della batteria e attiva il risparmio", "dimmi la versione di WhatsApp", "Apri le impostazioni", "apri android", "scatta una foto")) assertNull(o, Veloce.certo(o, d))
        assertNull(Veloce.certo("quanta batteria ho", listOf("Versione Android: 17")))
    }
}
