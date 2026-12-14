package com.massi.scadenze

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/* Gemini tramite il server di Massi (Apps Script): legge le bollette dalla foto e capisce le frasi dette a voce. */
object Gemini {
    private const val PONTE = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"

    data class Letto(val nome: String?, val imp: Double?, val data: String?, val cat: String?, val rip: String?, val note: String? = null)

    private fun schema() = """Rispondi SOLO in JSON: {"nome":"cosa è, breve, es. Luce Enel","importo":numero in euro o null,"scadenza":"AAAA-MM-GG" o null,"categoria":"casa|bollette|auto|abbon|tasse|salute|gatti|altro","ripete":"no|m|2m|3m|6m|a|2a","note":"codice cliente, IBAN o numero avviso se presenti, altrimenti null"}. Non inventare: se un dato non c'è metti null. Oggi è ${LocalDate.now()}."""

    private fun post(body: String): String {
        val c = URL(PONTE).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true
        c.connectTimeout = 15000; c.readTimeout = 45000
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(body.toByteArray()) }
        val code = c.responseCode
        return try { (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "" } finally { c.disconnect() }
    }

    private fun leggi(t: String): Letto? {
        val s = t.replace("```json", "").replace("```", "").trim()
        val a = s.indexOf('{'); val b = s.lastIndexOf('}')
        if (a < 0 || b <= a) return null
        val j = JSONObject(s.substring(a, b + 1))
        fun str(k: String) = if (j.isNull(k)) null else j.optString(k).trim().ifBlank { null }?.takeIf { it != "null" }
        val imp = if (j.isNull("importo")) null else j.optDouble("importo").takeIf { !it.isNaN() && it > 0 }
        val data = str("scadenza")?.takeIf { Regex("""^\d{4}-\d\d-\d\d$""").matches(it) }
        return Letto(str("nome"), imp, data, str("categoria")?.takeIf { CAT.containsKey(it) }, str("ripete")?.takeIf { RIP.containsKey(it) }, str("note"))
    }

    private fun chiedi(sys: String, testo: String, img: String? = null): Letto? {
        val m = JSONObject().put("role", "user").put("text", testo)
        if (img != null) m.put("img", img)
        val body = JSONObject().put("json", true).put("system", sys).put("messages", JSONArray().put(m)).toString()
        val r = JSONObject(post(body)).optString("text")
        return if (r.isBlank()) null else leggi(r)
    }

    suspend fun foto(ctx: Context, u: Uri): Letto? = withContext(Dispatchers.IO) {
        try {
            val bmp = carica(ctx, u, 1600) ?: return@withContext null
            val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            chiedi("Leggi bollette, avvisi di pagamento, F24, PagoPA, bollo, multe, ricevute. " + schema(), "Leggi questo documento di pagamento.", b64)
        } catch (_: Exception) { null }
    }

    suspend fun frase(f: String): Letto? = withContext(Dispatchers.IO) {
        try {
            chiedi("L'utente detta a voce in italiano una scadenza da ricordare (bolletta, affitto, bollo, abbonamento, visita…). Calcola la data esatta: \"il 31 gennaio\" = prossimo 31 gennaio, \"fine mese\" = ultimo giorno del mese, \"tra 2 settimane\" ecc. " + schema(), f)
        } catch (_: Exception) { null } ?: locale(f)
    }

    /* senza internet: capisce importo, ripetizione e "il 15" */
    fun locale(f: String): Letto {
        val s = f.lowercase(ITL)
        val imp = Regex("""(\d+(?:[.,]\d{1,2})?)\s*(?:euro|€)""").find(s)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        val rip = when {
            "ogni mese" in s || "mensile" in s -> "m"; "ogni due mesi" in s || "ogni 2 mesi" in s || "bimestrale" in s -> "2m"
            "ogni tre mesi" in s || "ogni 3 mesi" in s || "trimestrale" in s -> "3m"; "ogni sei mesi" in s || "ogni 6 mesi" in s || "semestrale" in s -> "6m"
            "ogni anno" in s || "annuale" in s -> "a"; "ogni due anni" in s || "ogni 2 anni" in s -> "2a"; else -> null
        }
        var data: String? = null
        val o = LocalDate.now()
        if ("domani" in s) data = o.plusDays(1).toString()
        else if ("fine mese" in s) data = o.withDayOfMonth(o.lengthOfMonth()).toString()
        else Regex("""\b(?:il|entro il|del)\s+(\d{1,2})\b""").find(s)?.groupValues?.get(1)?.toIntOrNull()?.let { g ->
            var d = o.withDayOfMonth(minOf(g, o.lengthOfMonth()))
            if (d.isBefore(o)) d = o.plusMonths(1).let { it.withDayOfMonth(minOf(g, it.lengthOfMonth())) }
            data = d.toString()
        }
        val preset = PRESET.find { s.contains(it.first.lowercase(ITL)) }
        val nome = preset?.first ?: f.replace(Regex("""\d+(?:[.,]\d+)?\s*(euro|€)"""), "").split(" ogni ", " il ", " entro ", " da ").first().trim()
            .replaceFirstChar { it.uppercase() }.take(40).ifBlank { null }
        return Letto(nome, imp, data, preset?.second, rip ?: preset?.third)
    }

    fun carica(ctx: Context, u: Uri, max: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2
        val b = ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
        val rot = try {
            ctx.contentResolver.openInputStream(u)?.use { ExifInterface(it).rotationDegrees } ?: 0
        } catch (_: Exception) { 0 }
        val sc = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        if (rot == 0 && sc >= 1f) return b
        val m = Matrix().apply { postScale(sc, sc); postRotate(rot.toFloat()) }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }
}
