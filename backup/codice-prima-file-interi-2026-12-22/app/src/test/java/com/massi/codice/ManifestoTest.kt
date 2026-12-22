package com.massi.codice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class ManifestoTest {
    // il manifest vero del guscio, copiato negli assets dalla build
    private val originale = ZipFile(File("build/guscio/guscio.apk")).use { z -> z.getInputStream(z.getEntry("AndroidManifest.xml")).readBytes() }

    @Test fun senzaCambiRestaUguale() {
        assertArrayEquals(originale, Manifesto.sostituisci(originale, emptyMap()))
    }

    @Test fun cambiaNomeEPacchetto() {
        val nuovo = Manifesto.sostituisci(originale, mapOf("com.massi.codice.miaapp" to "com.massi.calcolatrice", "La mia app" to "Calcolatrice è bella"))
        val s = Manifesto.stringhe(nuovo)
        assertTrue(s.contains("com.massi.calcolatrice")); assertTrue(s.contains("Calcolatrice è bella"))
        assertFalse(s.contains("com.massi.codice.miaapp")); assertFalse(s.contains("La mia app"))
        assertTrue(s.contains("com.massi.codice.guscio.Guscio"))   // il resto non si tocca
        File("build/manifest-prova.xml").writeBytes(nuovo)          // per controllarlo con aapt2
    }

    @Test fun pacchettoDalNome() {
        assertEquals("com.massi.calcolatrice", Apk.pacchetto("Calcolatrice"))
        assertEquals("com.massi.cittaebella", Apk.pacchetto("Città è bella!"))
        assertEquals("com.massi.app2048", Apk.pacchetto("2048"))
        assertEquals("com.massi.app", Apk.pacchetto("???"))
        assertEquals("com.massi.codicemia", Apk.pacchetto("Codice"))   // non si scontra con le app di Massi
    }
}
