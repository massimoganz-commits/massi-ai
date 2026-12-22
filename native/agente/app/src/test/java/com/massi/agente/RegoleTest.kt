package com.massi.agente

import com.massi.agente.Regole.Rischio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegoleTest {
    private fun t(nome: String, id: String = "", schermo: String = "", dialogo: Boolean = false, scritto: Boolean = false) = Regole.tocco(nome, id, schermo, dialogo, scritto)

    @Test fun chiedeConfermaPrimaDiCoseCheNonSiAnnullano() {
        for (n in listOf("Invia", "INVIA", "Pubblica", "Elimina chat", "Chiama Francesco", "Send message", "Delete", "Conferma", "Installa", "Rispondi", "Condividi", "Disinstalla", "Voice call"))
            assertEquals(n, CONFERMA, t(n))
        assertEquals(CONFERMA, t("", "send"))                                   // WhatsApp: icona con id "send"
        assertEquals(CONFERMA, t("", "", scritto = true))                       // icona senza nome dopo aver scritto
        assertEquals(CONFERMA, t("OK", "", "Eliminare la chat? Elimina", dialogo = true))
        assertEquals(CONFERMA, t("", "btn_delete"))
    }
    @Test fun maiSoldi() {
        for (n in listOf("Paga ora", "Acquista", "Compra ora", "Pay", "Buy now", "Checkout", "Conferma ordine", "Vai alla cassa", "Paga 12,50 €")) assertEquals(n, MAI, t(n))
        assertEquals(MAI, t("Continua", "", "Totale 20 € Paga con carta"))
        assertEquals(MAI, t("", "pay_button"))
    }
    @Test fun leCoseNormaliPassano() {
        for (n in listOf("Francesco", "Impostazioni", "Cerca", "Wi-Fi", "Batteria", "Indietro", "Schermo", "Ordina per data", "Cancella testo", "Clear text", "Memoria", "Postazione", "Invitati", "Leggi messaggio", "Tema scuro", "Chiamate"))
            assertEquals(n, NIENTE, t(n))
        assertEquals(NIENTE, t("Ieri ho provato a inviare il documento ma non sono riuscito, puoi mandarmi tu la foto quando hai tempo?"))   // un messaggio, non un tasto
        assertEquals(NIENTE, t("OK", "", "Aggiornamento completato", dialogo = true))
        assertEquals(NIENTE, t("", "menu_overflow"))
    }
    @Test fun invioNelleRicercheSiNelleChatChiede() {
        assertEquals(NIENTE, Regole.invio("Cerca su YouTube", "search_edit_text")); assertEquals(NIENTE, Regole.invio("", "url_bar"))
        assertEquals(CONFERMA, Regole.invio("Messaggio", "entry"))
    }
    @Test fun campiSegreti() {
        assertTrue(Regole.campoSegreto("Password", "", false)); assertTrue(Regole.campoSegreto("", "x", true)); assertTrue(Regole.campoSegreto("Numero carta", "", false)); assertTrue(Regole.campoSegreto("Codice OTP", "", false))
        assertFalse(Regole.campoSegreto("Messaggio", "entry", false)); assertFalse(Regole.campoSegreto("Cerca", "search", false))
    }
    @Test fun appVietate() {
        assertTrue(Regole.vietata("posteitaliane.posteapp.appbpol", "BancoPosta", "")); assertTrue(Regole.vietata("com.paypal.android.p2pmobile", "PayPal", "")); assertTrue(Regole.vietata("com.x8bit.bitwarden", "Bitwarden", ""))
        assertTrue(Regole.vietata("com.android.chrome", "Chrome", "tinder, chrome"))
        for ((p, n) in listOf("com.whatsapp" to "WhatsApp", "com.google.android.youtube" to "YouTube", "com.android.settings" to "Impostazioni", "com.openai.chatgpt" to "ChatGPT")) assertFalse(n, Regole.vietata(p, n, ""))
        assertTrue(Regole.soloMassi("com.google.android.permissioncontroller"))
    }
    @Test fun copreCodiciECarte() {
        assertFalse("482913" in Regole.copri("Il tuo codice di verifica è 482913")); assertFalse("4111" in Regole.copri("Carta 4111 1111 1111 1111"))
        assertEquals("Memoria usata 128 GB, ore 18:30, tel 3331234567", Regole.copri("Memoria usata 128 GB, ore 18:30, tel 3331234567"))
    }
}
