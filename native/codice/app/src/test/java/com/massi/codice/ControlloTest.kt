package com.massi.codice

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ControlloTest {
    private fun msg(t: String) = JSONArray().put(JSONObject().put("role", "user").put("text", t))
    private fun testi(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it).getString("text") }

    @Test fun ilServerNonTagliaPiu() {
        val t = "RICHIESTA: calcolatrice\n" + "riga di codice abbastanza lunga\n".repeat(500) + "FILE DA SCRIVERE ORA: script.js"
        val p = testi(Controllo.spezza(msg(t)))
        assertTrue(p.size <= 10); assertTrue(p.all { it.length <= 4000 }); assertEquals(t, p.joinToString(""))
    }
    @Test fun troppoLungoTieneInizioEFine() {
        val p = testi(Controllo.spezza(msg("RICHIESTA: x\n" + "a".repeat(90_000) + "\nFINE QUI")))
        assertEquals(10, p.size); assertTrue(p.first().startsWith("RICHIESTA")); assertTrue(p.last().endsWith("FINE QUI"))
    }
    @Test fun paginaSenzaInizioERotta() {   // il caso vero della native-155
        assertNotNull(Controllo.rotto("index.html", "1fr);\n  gap: 12px;\n}\n.btn { color: red; }"))
        assertNotNull(Controllo.rotto("index.html", "<!DOCTYPE html><html><body><p>"))
        assertNull(Controllo.rotto("index.html", "<!DOCTYPE html>\n<html><head><style>a{}</style></head><body></body></html>"))
    }
    @Test fun css() {
        assertNotNull(Controllo.rotto("style.css", "1fr); }\n.a { }")); assertNotNull(Controllo.rotto("style.css", ".a { color: red;"))
        assertNull(Controllo.rotto("style.css", "/* { */ .a::before { content: \"}\"; } @media print { b { c: d } }"))
    }
    @Test fun attaccaToglieRipetizioni() {
        val a = "function somma(a, b) {\n  return a + b;\n}"
        assertEquals("$a\nlet x = 1;", Controllo.attacca(a, "return a + b;\n}\nlet x = 1;".let { "function somma(a, b) {\n  $it" }))
        assertEquals("$a\nlet x = 1;", Controllo.attacca(a, "let x = 1;"))
        assertEquals("<html>nuovo", Controllo.attacca("vecchio", "<html>nuovo"))
    }
    @Test fun testataRicopiata() {
        assertEquals("const a = 1", Controllo.senzaTestata("=== script.js (nuovo) ===\nconst a = 1", "script.js"))
        assertEquals("const a = 1", Controllo.senzaTestata("\nscript.js\n===\nconst a = 1\n===", "script.js"))
        assertEquals("if (a === b) {}", Controllo.senzaTestata("if (a === b) {}", "script.js"))
    }
    @Test fun riprendeDaDoveSiFerma() {
        val mezzo = "<!DOCTYPE html>\n<html><head><title>x</title></head>\n<body>\n" + "<p>riga di prova abbastanza lunga</p>\n".repeat(10)
        assertTrue(Controllo.troncato("index.html", mezzo)); assertFalse(Controllo.troncato("index.html", mezzo + "</body></html>")); assertFalse(Controllo.troncato("index.html", "ciao"))
    }
}
