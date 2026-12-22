package com.massi.agente

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    @Test fun allAI() { assertNull(v("Leggi l'ultima email che mi è arrivata")); assertNull(v("dammi la ricetta della carbonara")); assertNull(v("trovami un parrucchiere qui vicino")); assertNull(v("apri gmail e leggi l'ultima email")); assertNull(v("crea un pdf con la lista della spesa")) }
}
