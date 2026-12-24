package com.massi.stati

import org.junit.Assert.*
import org.junit.Test

class CartelleTest {
    private val wa = "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
    @Test fun cartellaProposta() { assertEquals(listOf(wa), Cartelle.strade(Fonte.WA.daAprire, Fonte.WA)); assertEquals(listOf("primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses"), Cartelle.strade(Fonte.WB.daAprire, Fonte.WB)) }
    @Test fun anchePiuSuOPiuGiu() { for (s in listOf("primary:Android/media", "primary:Android/media/com.whatsapp/WhatsApp", "primary:Android/media/com.whatsapp/WhatsApp/Media", wa)) assertTrue(s, wa in Cartelle.strade(s, Fonte.WA)) }
    @Test fun cartellaSbagliata() { for (s in listOf("primary:Download", "primary:Android/media/com.whatsapp.w4b", "primary:Android/media/com.whatsapp/WhatsApp/Backups")) assertFalse(s, Cartelle.giusta(s, Fonte.WA)); assertFalse(Cartelle.giusta(wa, Fonte.WB)) }
    @Test fun telefoniVecchi() { assertEquals(listOf("primary:WhatsApp/Media/.Statuses"), Cartelle.strade("primary:WhatsApp", Fonte.WA)) }
    @Test fun piuNumeri() { assertEquals("primary:Android/media/com.whatsapp/WhatsApp/accounts", Cartelle.conti(Fonte.WA.daAprire, Fonte.WA)); assertNull(Cartelle.conti(wa, Fonte.WA)) }
    @Test fun fotoEVideo() { assertTrue(Cartelle.video("", "a.mp4")); assertTrue(Cartelle.foto("image/jpeg", "a")); assertFalse(Cartelle.foto("application/octet-stream", ".nomedia")); assertEquals("Stato_a_b.jpg", Cartelle.nomeSalvato("a b.jpg")) }
}
