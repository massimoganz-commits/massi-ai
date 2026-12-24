package com.massi.nav

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Video(val id: String, val titolo: String, val canale: String, val durata: String)

/* YouTube senza chiave: leggo i risultati dalla pagina di ricerca (ytInitialData) e apro il video in NewPipe.
   NewPipe dall'esterno accetta solo il link (RouterActivity): la prima volta chiede come aprirlo,
   lì si sceglie «Popup» e «Sempre» e da allora parte nella finestrella sopra la mappa.
   shortcut: se YouTube cambia la pagina la ricerca smette di funzionare; allora passare a un'istanza Piped/Invidious. */
object YouTube {
    const val PKG = "org.schabi.newpipe"
    const val FDROID = "https://f-droid.org/packages/org.schabi.newpipe/"

    fun installato(ctx: Context) = try { ctx.packageManager.getPackageInfo(PKG, 0); true } catch (_: Exception) { false }

    suspend fun cerca(q: String): List<Video>? = withContext(Dispatchers.IO) {
        try {
            val c = URL("https://www.youtube.com/results?hl=it&gl=IT&search_query=" + URLEncoder.encode(q, "UTF-8")).openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36")
            c.setRequestProperty("Accept-Language", "it-IT,it;q=0.9")
            c.setRequestProperty("Cookie", "SOCS=CAI; CONSENT=YES+1")   // salta la pagina del consenso dei cookie
            c.connectTimeout = 8000; c.readTimeout = 12000
            val html = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
            val k = "var ytInitialData = "
            val i = html.indexOf(k); if (i < 0) { Log.w("Nav", "youtube: pagina senza risultati"); return@withContext null }
            val fine = html.indexOf(";</script>", i)
            val out = mutableListOf<Video>()
            fun testo(e: JsonElement?): String {
                val o = e?.takeIf { it.isJsonObject }?.asJsonObject ?: return ""
                o.get("simpleText")?.let { return it.asString }
                return o.getAsJsonArray("runs")?.joinToString("") { it.asJsonObject.get("text")?.asString ?: "" } ?: ""
            }
            fun giro(e: JsonElement) {
                when {
                    e.isJsonObject -> {
                        val o = e.asJsonObject
                        o.getAsJsonObject("videoRenderer")?.let { v ->
                            val id = v.get("videoId")?.asString
                            if (id != null && out.none { it.id == id }) out.add(Video(id, testo(v.get("title")), testo(v.get("ownerText")), testo(v.get("lengthText"))))
                        }
                        for ((_, x) in o.entrySet()) giro(x)
                    }
                    e.isJsonArray -> for (x in e.asJsonArray) giro(x)
                }
            }
            giro(JsonParser.parseString(html.substring(i + k.length, fine)))
            Log.w("Nav", "youtube «$q»: ${out.size} video")
            out
        } catch (e: Exception) { Log.w("Nav", "youtube: $e"); null }
    }

    /* true = aperto in NewPipe; false = NewPipe non c'è */
    fun apri(ctx: Context, v: Video): Boolean {
        if (!installato(ctx)) return false
        return try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${v.id}")).setPackage(PKG).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) { Log.w("Nav", "newpipe: $e"); false }
    }

    fun scarica(ctx: Context) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FDROID)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { Ui.toast(FDROID) }
    }
}
