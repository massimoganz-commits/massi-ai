package com.massi.codice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgenteTest {
    @Test fun rispostaInterrottaTieneFileInteriEInizioDelTagliato() {
        // come arriva quando il server taglia a 2000 token: script.js si ferma a metà parola
        val t = "{\"testo\":\"Ecco Memory\",\"file\":[{\"percorso\":\"index.html\",\"contenuto\":\"<html>\\n<body>\\n</body>\\n</html>\"}," +
            "{\"percorso\":\"script.js\",\"contenuto\":\"let a = 1;\\nlet b = \\\"x\\\";\\nfunction f() {\\n  retu"
        val pronti = LinkedHashMap<String, String>(); val iniziati = LinkedHashMap<String, String>()
        Agente.recupera(t, pronti, iniziati)
        assertEquals("<html>\n<body>\n</body>\n</html>", pronti["index.html"])
        assertEquals("let a = 1;\nlet b = \"x\";\nfunction f() {", iniziati["script.js"])   // l'ultima riga a metà si riscrive
        assertNull(Agente.leggiOk(t))
    }

    @Test fun fileSoloNominatiDaScrivere() {
        val pronti = LinkedHashMap<String, String>(); val iniziati = LinkedHashMap<String, String>()
        Agente.recupera("{\"testo\":\"ok\",\"file\":[{\"percorso\":\"style.css\"", pronti, iniziati)
        assertTrue(pronti.isEmpty()); assertEquals("", iniziati["style.css"])
    }

    @Test fun codiceInChatFiniscoNeiFile() {
        val t = "Ecco il gioco:\n**index.html**\n```html\n<!DOCTYPE html>\n<p>x</p>\n```\nE lo stile:\n```css\nbody { margin: 0; }\n```\nE il codice:\n```javascript\nconsole.log(1);\n```"
        val j = Agente.daBlocchi(t)!!
        val f = j.getJSONArray("file")
        val mappa = (0 until f.length()).associate { f.getJSONObject(it).getString("percorso") to f.getJSONObject(it).getString("contenuto") }
        assertEquals("<!DOCTYPE html>\n<p>x</p>\n", mappa["index.html"])
        assertEquals("body { margin: 0; }\n", mappa["style.css"])
        assertEquals("console.log(1);\n", mappa["script.js"])
        assertFalse(j.getString("testo").contains("```"))
    }

    @Test fun rispostaAParoleResta() {
        assertNull(Agente.daBlocchi("Il file script.js conta i tocchi e aggiorna il testo."))
        assertEquals("ciao", Agente.leggi("ciao").getString("testo"))
        assertEquals("ok", Agente.leggi("```json\n{\"testo\":\"ok\"}\n```").getString("testo"))
    }
}
