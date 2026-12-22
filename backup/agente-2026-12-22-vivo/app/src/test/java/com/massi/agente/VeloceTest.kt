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
    @Test fun allAI() { assertNull(v("Leggi l'ultima email che mi è arrivata")); assertNull(v("dammi la ricetta della carbonara")); assertNull(v("trovami un parrucchiere qui vicino")); assertNull(v("apri gmail e leggi l'ultima email")); assertNull(v("crea un pdf con la lista della spesa")) }
}
