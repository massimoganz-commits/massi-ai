package com.massi.codice

import com.massi.codice.Permessi.Cosa.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class PermessiTest {
    @Test fun trovaCosaUsaIlCodice() {
        assertEquals(emptySet<Permessi.Cosa>(), Permessi.nelCodice("<button onclick=\"somma()\">+</button> <video src=\"a.mp4\"></video>"))
        assertEquals(setOf(FOTOCAMERA), Permessi.nelCodice("navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false })"))
        assertEquals(setOf(MICROFONO), Permessi.nelCodice("getUserMedia({audio:true}).then(s => new MediaRecorder(s))"))
        assertEquals(setOf(FOTOCAMERA, MICROFONO), Permessi.nelCodice("const q = {\"video\": true, \"audio\": true}; getUserMedia(q)"))
        assertEquals(setOf(FOTOCAMERA, MICROFONO), Permessi.nelCodice("getUserMedia(opzioni)"))   // non si capisce: meglio tutti e due
        assertEquals(setOf(POSIZIONE), Permessi.nelCodice("navigator.geolocation.watchPosition(f)"))
        assertEquals(setOf(FOTOCAMERA), Permessi.nelCodice("<script src=\"html5-qrcode.min.js\"></script>"))
    }

    @Test fun progettoProntoLiUsaTutti() {
        assertEquals(Permessi.Cosa.entries.toSet(), Permessi.nelCodice(File("src/main/assets/strumenti/script.js").readText()))
    }

    @Test fun sceltaAManoVince() {
        val p = File("build/prova-permessi").apply { deleteRecursively(); mkdirs() }
        File(p, "script.js").writeText("navigator.geolocation.getCurrentPosition(f)")
        assertEquals(setOf(POSIZIONE), Permessi.leggi(p))
        Permessi.imposta(p, POSIZIONE, false); Permessi.imposta(p, FOTOCAMERA, true)
        assertEquals(setOf(FOTOCAMERA), Permessi.leggi(p))
    }

    @Test fun nelManifestRestanoSoloQuelliAccesi() {
        val originale = ZipFile(File("build/guscio/guscio.apk")).use { z -> z.getInputStream(z.getEntry("AndroidManifest.xml")).readBytes() }
        val tutti = Permessi.Cosa.entries.flatMap { it.android }
        assertTrue(Manifesto.stringhe(originale).containsAll(tutti))
        val s = Manifesto.stringhe(Manifesto.sostituisci(originale, Permessi.cambi(setOf(MICROFONO))))
        assertTrue(s.containsAll(MICROFONO.android)); assertTrue(s.contains("android.permission.INTERNET"))
        (tutti - MICROFONO.android.toSet()).forEach { assertFalse(it, it in s) }
        assertEquals(originale.size, Manifesto.sostituisci(originale, Permessi.cambi(Permessi.Cosa.entries.toSet())).size)
    }
}
