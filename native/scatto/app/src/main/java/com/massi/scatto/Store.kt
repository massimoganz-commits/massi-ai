package com.massi.scatto

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson
import java.io.File

data class Ruota(var x: Float = 0f, var y: Float = 0f, var l: Float = 0f)

data class Grade(
    var ev: Float = 0f, var con: Float = 0f, var hi: Float = 0f, var sh: Float = 0f, var wh: Float = 0f, var bl: Float = 0f,
    var temp: Float = 0f, var tint: Float = 0f, var sat: Float = 0f, var vib: Float = 0f, var sharp: Float = 0f, var vig: Float = 0f,
    var lift: Ruota = Ruota(), var gam: Ruota = Ruota(), var gain: Ruota = Ruota(), var look: String = "none",
) {
    fun copia(): Grade = Gson().fromJson(Gson().toJson(this), Grade::class.java)
    fun neutro() = this == Grade()
}

data class Ai(
    var voto: Double = 0.0, var giudizio: String = "", var soggetto: String = "", var esposizione: String = "", var messa_a_fuoco: String = "",
    var composizione: String = "", var luce: String = "", var colori: String = "", var occhi_chiusi: Boolean? = null,
    var problemi: List<String> = emptyList(), var punti_forti: List<String> = emptyList(), var consigli: List<String> = emptyList(),
    var probabilita_ai: Double = 0.0, var motivi_ai: String = "", var tenere: Boolean? = null,
)

data class Social(
    var titolo: String = "", var instagram: String = "", var facebook: String = "", var tiktok: String = "",
    var hashtag: List<String> = emptyList(), var orario: String = "", var formato: String = "",
)

data class Foto(
    var id: String = "", var uri: String = "", var nome: String = "", var data: Long = 0, var aggiunta: Long = 0,
    var w: Int = 0, var h: Int = 0, var score: Int = 0, var cat: String = "rivedere", var auto: String = "rivedere",
    var motivi: List<String> = emptyList(), var hash: String = "", var manuale: Boolean = false, var dupOf: String? = null,
    var volto: FloatArray? = null, // x,y,w,h in 0..1 del volto principale (per i ritagli)
    var ai: Ai? = null, var social: Social? = null, var grade: Grade? = null, var preferita: Boolean = false,
)

data class Dati(
    var foto: MutableList<Foto> = mutableListOf(),
    var severita: Float = 1f,
    var aiAuto: Boolean = true,
    var chiave: String = "",
)

object Store {
    lateinit var app: Context
    private val gson = Gson()
    var d = Dati()
    val ver = mutableIntStateOf(0)
    private val file get() = File(app.filesDir, "dati.json")
    val cartella get() = File(app.filesDir, "foto").apply { mkdirs() }

    fun init(c: Context) {
        Riserve.init(c)
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati() } catch (_: Exception) { d = Dati() }
    }

    fun salva() {
        try { val t = File(app.filesDir, "dati.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file) } catch (_: Exception) {}
        ver.intValue++
    }

    fun miniatura(f: Foto) = File(cartella, f.id + ".jpg")
    fun trova(id: String) = d.foto.find { it.id == id }

    fun togli(f: Foto) { d.foto.remove(f); miniatura(f).delete(); salva() }

    /* categorie */
    val CAT = linkedMapOf("buona" to "✅ Da tenere", "rivedere" to "🤔 Da rivedere", "scartare" to "🗑️ Da scartare", "doppione" to "👯 Doppioni")
    fun conta(c: String) = d.foto.count { it.cat == c }

    fun catDaAi(f: Foto) {
        val a = f.ai ?: return
        if (f.manuale || f.cat == "doppione") return
        val v = a.voto
        f.cat = if (a.occhi_chiusi == true || v < 5 || (a.tenere == false && v < 6)) "scartare" else if (v >= 7 && a.tenere != false) "buona" else "rivedere"
    }

    /* doppioni: foto vicine nel tempo e quasi uguali (dHash) — tiene la migliore */
    fun doppioni() {
        d.foto.forEach { if (it.cat == "doppione" && !it.manuale) { it.cat = it.auto; it.dupOf = null } }
        val perTempo = d.foto.sortedBy { it.data }; val visti = HashSet<String>()
        for (i in perTempo.indices) {
            if (perTempo[i].id in visti) continue
            val g = mutableListOf(perTempo[i])
            var j = i + 1
            while (j < perTempo.size && j < i + 15) { if (perTempo[j].id !in visti && ham(perTempo[i].hash, perTempo[j].hash) <= 6) g.add(perTempo[j]); j++ }
            if (g.size < 2) continue
            g.forEach { visti.add(it.id) }
            g.sortByDescending { it.score }
            val tieni = g[0]
            g.drop(1).forEach { x -> if (!x.manuale) { x.dupOf = tieni.id; if (x.cat != "scartare") x.cat = "doppione" } }
        }
    }

    private fun ham(a: String, b: String): Int { if (a.length != b.length || a.isEmpty()) return 99; var n = 0; for (i in a.indices) if (a[i] != b[i]) n++; return n }
}
