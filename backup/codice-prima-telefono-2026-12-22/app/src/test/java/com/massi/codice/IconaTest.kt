package com.massi.codice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class IconaTest {
    @Test fun ilGuscioHaUnaSolaImmagine() =   // è quella che Codice sostituisce con l'icona dell'app
        ZipFile(File("build/guscio/guscio.apk")).use { z -> assertEquals(1, z.entries().asSequence().count { it.name.startsWith("res/") && it.name.endsWith(".png") }) }

    @Test fun simboloDalNome() {
        assertEquals("🧮", Icona.daNome("La mia Calcolatrice")); assertEquals("🧠", Icona.daNome("Memory")); assertNull(Icona.daNome("Benvenuto"))
    }
    @Test fun dallAiSoloUnaEmoji() {
        assertEquals("🧮", Icona.simboloValido(" 🧮 ")); assertNull(Icona.simboloValido("calcolatrice")); assertNull(Icona.simboloValido("")); assertNull(Icona.simboloValido("<svg>"))
    }
}
