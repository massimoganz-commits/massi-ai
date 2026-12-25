package com.massi.giro

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object Azioni {
    fun uri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    fun apri(ctx: Context, u: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
        catch (_: ActivityNotFoundException) { Ui.toast("Nessuna app per aprirlo") }
    }

    /* il punto in Google Maps, se c'è quello vero; se no nell'app di mappe che c'è. Mai la pagina web: sul Vivo finiva su Maps Go (25/12) */
    fun inMaps(ctx: Context, ll: String) {
        val u = Uri.parse("geo:$ll?q=$ll")
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, u).setPackage("com.google.android.apps.maps")) } catch (_: Exception) { apri(ctx, u.toString()) }
    }

    fun copia(ctx: Context, t: String) {
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Giro", t))
        Ui.toast("Copiato")
    }

    /* testo + foto su WhatsApp, mail, ecc. */
    fun condividi(ctx: Context, testo: String, files: List<File> = emptyList()) {
        val uris = files.filter { it.exists() }.map { uri(ctx, it) }
        val i = when {
            uris.isEmpty() -> Intent(Intent.ACTION_SEND).setType("text/plain")
            uris.size == 1 -> Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uris[0])
            else -> Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg").putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        i.putExtra(Intent.EXTRA_TEXT, testo)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(Intent.createChooser(i, "Invia con…")) } catch (_: Exception) { Ui.toast("Non riesco a inviare") }
    }

    fun email(ctx: Context, testo: String) {
        val m = Regex("^Oggetto:\\s*(.+)$", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE)).find(testo)
        val sub = m?.groupValues?.get(1) ?: "Resoconto giro"
        val body = testo.replace(Regex("^Oggetto:.*\\n+", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE)), "")
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_SUBJECT, sub).putExtra(Intent.EXTRA_TEXT, body)
        try { ctx.startActivity(i) } catch (_: Exception) { condividi(ctx, testo) }
    }

    fun testo(g: Giro): String {
        val cnt = LinkedHashMap<String, Int>()
        g.ev.forEach { cnt[it.k] = (cnt[it.k] ?: 0) + it.q() }
        val pz = (g.pausaMs() / 60000).toInt()
        val km = g.km()
        val sb = StringBuilder()
        sb.append("GIRO ${g.mat.uppercase()} – ${g.com}\n")
        sb.append("${giornoLungo(g.inizio)}, ${ora(g.inizio)}–${ora(g.fine ?: System.currentTimeMillis())} (${hm(g.durMin())}")
        if (pz > 0) sb.append(", pause ${hm(pz)}")
        if (km > 0.05) sb.append(", ${f1(km)} km")
        sb.append(")")
        if (!g.mez.isNullOrBlank()) sb.append("\nMezzo: ${g.mez}")
        if (!g.con.isNullOrBlank()) sb.append("\nCon: ${g.con}")
        sb.append("\n")
        if (g.ev.isEmpty()) return sb.append("\nNessun problema segnalato. ✅").toString()
        sb.append("\nRIEPILOGO\n")
        sb.append(cnt.entries.joinToString("\n") { "${tipo(it.key).e} ${tipo(it.key).t}: ${it.value}" })
        sb.append("\n\nDETTAGLIO\n")
        sb.append(g.ev.joinToString("\n") { e ->
            val s = StringBuilder("${ora(e.ts)} ${tipo(e.k).t}")
            if (e.q() > 1) s.append(" ×${e.q()}")
            e.ind?.let { s.append(" – $it") }
            e.nota?.let { s.append(" – $it") }
            if (e.f().isNotEmpty()) s.append(" (📷 ${e.f().size})")
            if (e.lat != null) s.append("\n   https://maps.google.com/?q=${e.lat},${e.lon}")
            s.toString()
        })
        return sb.toString()
    }

    fun testoUna(g: Giro, e: Ev): String {
        val t = tipo(e.k)
        val s = StringBuilder("${t.e} ${t.t.uppercase()}")
        if (e.q() > 1) s.append(" ×${e.q()}")
        s.append("\n${g.com} – giro ${g.mat}, ${giorno(e.ts)} ore ${ora(e.ts)}")
        e.ind?.let { s.append("\n📍 $it") }
        e.nota?.let { s.append("\n📝 $it") }
        if (e.lat != null) s.append("\nhttps://maps.google.com/?q=${e.lat},${e.lon}")
        return s.toString()
    }

    fun inviaUna(ctx: Context, e: Ev) {
        val g = Store.giroDi(e) ?: return
        condividi(ctx, testoUna(g, e), e.f().map { Store.fotoFile(it) })
    }

    fun inviaGiro(ctx: Context, g: Giro) =
        condividi(ctx, testo(g), g.ev.flatMap { e -> e.f().map { Store.fotoFile(it) } })

    private fun x(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /* percorso per OsmAnd */
    fun gpx(ctx: Context, g: Giro?) {
        val p = g?.path
        if (g == null || p == null || p.size < 2) { Ui.toast("Nessun percorso registrato in questo giro"); return }
        val nome = "Giro ${g.mat} ${g.com} ${dataBreve(g.inizio).replace("/", "-")}"
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"Giro\" xmlns=\"http://www.topografix.com/GPX/1/1\"><metadata><name>${x(nome)}</name></metadata>")
        for (e in g.ev) if (e.lat != null) {
            sb.append("<wpt lat=\"${e.lat}\" lon=\"${e.lon}\"><name>${x(tipo(e.k).t + (e.ind?.let { " – $it" } ?: ""))}</name>")
            e.nota?.let { sb.append("<desc>${x(it)}</desc>") }
            sb.append("</wpt>")
        }
        g.soste?.forEach { s -> sb.append("<wpt lat=\"${s.lat}\" lon=\"${s.lon}\"><name>${x("Fermo ${hm(((s.a - s.da) / 60000).toInt())} dalle ${ora(s.da)}")}</name></wpt>") }
        g.mem?.forEach { m -> if (m.lat != null) sb.append("<wpt lat=\"${m.lat}\" lon=\"${m.lon}\"><name>${x((MEM[m.t]?.second ?: "Nota") + " " + ora(m.ts) + (m.testo?.let { ": $it" } ?: ""))}</name></wpt>") }
        sb.append("<trk><name>${x(nome)}</name><trkseg>")
        punti(sb, g)
        sb.append("</trkseg></trk></gpx>")
        val f = File(ctx.cacheDir, nome.replace(Regex("[^\\w\\- ]+"), "").trim().replace(Regex(" +"), "_") + ".gpx")
        f.writeText(sb.toString())
        val i = Intent(Intent.ACTION_SEND).setType("application/gpx+xml").putExtra(Intent.EXTRA_STREAM, uri(ctx, f))
            .putExtra(Intent.EXTRA_SUBJECT, nome).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(Intent.createChooser(i, "Apri con OsmAnd…")) } catch (_: Exception) { Ui.toast("Non riesco a inviare") }
    }

    /* i punti con l'ora, se c'è: così OsmAnd fa vedere anche velocità e soste */
    private fun punti(sb: StringBuilder, g: Giro) {
        val p = g.path ?: return; val t = g.tempi?.takeIf { it.size == p.size }
        val f = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        p.forEachIndexed { i, q -> sb.append("<trkpt lat=\"${q[0]}\" lon=\"${q[1]}\"" + if (t != null) "><time>${f.format(java.util.Date(t[i]))}</time></trkpt>" else "/>") }
    }

    fun fileGpx(ctx: Context, g: Giro): File? {
        val p = g.path ?: return null
        if (p.size < 2) return null
        val nome = "Giro ${g.mat} ${g.com} ${dataBreve(g.inizio).replace("/", "-")}"
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"Giro\" xmlns=\"http://www.topografix.com/GPX/1/1\"><metadata><name>${x(nome)}</name></metadata>")
        for (e in g.ev) if (e.lat != null) sb.append("<wpt lat=\"${e.lat}\" lon=\"${e.lon}\"><name>${x(tipo(e.k).t + (e.ind?.let { " – $it" } ?: ""))}</name></wpt>")
        g.soste?.forEach { s -> sb.append("<wpt lat=\"${s.lat}\" lon=\"${s.lon}\"><name>${x("Fermo ${hm(((s.a - s.da) / 60000).toInt())} dalle ${ora(s.da)}")}</name></wpt>") }
        g.mem?.forEach { m -> if (m.lat != null) sb.append("<wpt lat=\"${m.lat}\" lon=\"${m.lon}\"><name>${x((MEM[m.t]?.second ?: "Nota") + " " + ora(m.ts) + (m.testo?.let { ": $it" } ?: ""))}</name></wpt>") }
        sb.append("<trk><name>${x(nome)}</name><trkseg>")
        punti(sb, g)
        sb.append("</trkseg></trk></gpx>")
        val f = File(ctx.cacheDir, nome.replace(Regex("[^\\w\\- ]+"), "").trim().replace(Regex(" +"), "_") + ".gpx")
        f.writeText(sb.toString())
        return f
    }

    /* il percorso registrato nel navigatore: OsmAnd, Organic Maps, Locus… (file GPX) */
    fun apriNelNavigatore(ctx: Context, g: Giro) {
        val f = fileGpx(ctx, g) ?: run { Ui.toast("Nessun percorso registrato in questo giro"); return }
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri(ctx, f), "application/gpx+xml").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(Intent.createChooser(i, "Apri il percorso con…")) }
        catch (_: Exception) { gpx(ctx, g) }
    }

    fun linkMaps(g: Giro): String? {
        val p = g.path ?: return null
        if (p.size < 2) return null
        val n = p.size
        val tappe = (1..8).map { it * (n - 1) / 9 }.filter { it in 1 until n - 1 }.distinct()
        val wp = tappe.joinToString("|") { "${p[it][0]},${p[it][1]}" }
        return "https://www.google.com/maps/dir/?api=1&origin=${p[0][0]},${p[0][1]}&destination=${p[n - 1][0]},${p[n - 1][1]}" +
            (if (wp.isNotEmpty()) "&waypoints=" + Uri.encode(wp) else "") + "&travelmode=driving"
    }

    /* condividi il giro salvato: file GPX (per OsmAnd o per Giro e Turni di un collega) + link Google Maps */
    fun condividiGiro(ctx: Context, g: Giro) {
        val f = fileGpx(ctx, g) ?: run { Ui.toast("Nessun percorso registrato in questo giro"); return }
        val t = "🚛 Giro ${g.mat} – ${g.com}, ${giorno(g.inizio)} (${f1(g.km())} km, ${g.ev.size} segnalazioni)\n" +
            "Aprilo con Giro e Turni, OsmAnd o un altro navigatore (file allegato)." + (linkMaps(g)?.let { "\nSu Google Maps: $it" } ?: "")
        val i = Intent(Intent.ACTION_SEND).setType("application/gpx+xml").putExtra(Intent.EXTRA_STREAM, uri(ctx, f))
            .putExtra(Intent.EXTRA_TEXT, t).putExtra(Intent.EXTRA_SUBJECT, "Giro ${g.mat} ${g.com}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(Intent.createChooser(i, "Condividi il giro con…")) } catch (_: Exception) { Ui.toast("Non riesco a condividere") }
    }

    /* apre un giro ricevuto (file GPX): lo aggiunge ai giri, così si vede sulla mappa e si apre nel navigatore */
    suspend fun importaGpx(ctx: Context, u: Uri): Giro? {
        val txt = withContext(Dispatchers.IO) {
            try { ctx.contentResolver.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) } } catch (_: Exception) { null }
        } ?: return null
        val num = """(-?\d+(?:\.\d+)?)"""
        val pts = Regex("""<trkpt[^>]*?lat="$num"[^>]*?lon="$num"""").findAll(txt).map { doubleArrayOf(it.groupValues[1].toDouble(), it.groupValues[2].toDouble()) }.toMutableList()
        Regex("""<trkpt[^>]*?lon="$num"[^>]*?lat="$num"""").findAll(txt).forEach { pts.add(doubleArrayOf(it.groupValues[2].toDouble(), it.groupValues[1].toDouble())) }
        if (pts.size < 2) Regex("""<rtept[^>]*?lat="$num"[^>]*?lon="$num"""").findAll(txt).forEach { pts.add(doubleArrayOf(it.groupValues[1].toDouble(), it.groupValues[2].toDouble())) }
        if (pts.size < 2) return null
        val nome = Regex("""<name>([^<]{1,80})</name>""").find(txt)?.groupValues?.get(1)?.trim() ?: "Giro ricevuto"
        val now = System.currentTimeMillis()
        val ev = Regex("""<wpt[^>]*?lat="$num"[^>]*?lon="$num"[^>]*>\s*<name>([^<]*)</name>""").findAll(txt).map {
            val n = it.groupValues[3]
            Ev(k = TIPI.find { t -> n.startsWith(t.t) }?.k ?: "altro", ts = now, lat = it.groupValues[1].toDouble(), lon = it.groupValues[2].toDouble(),
                ind = n.substringAfter(" – ", "").ifBlank { null }, nota = n)
        }.toMutableList()
        val g = Giro(id = now, inizio = now, fine = now, com = "📥 Ricevuto", mat = nome, ev = ev, path = pts)
        Store.d.giri.add(g)
        Store.save()
        return g
    }

    /* Google Maps non legge i GPX: apre il percorso con fino a 8 tappe prese dalla traccia */
    fun apriInGoogleMaps(ctx: Context, g: Giro) {
        val p = g.path
        if (p == null || p.size < 2) { Ui.toast("Nessun percorso registrato in questo giro"); return }
        val n = p.size
        val tappe = (1..8).map { it * (n - 1) / 9 }.filter { it in 1 until n - 1 }.distinct()
        val wp = tappe.joinToString("|") { "${p[it][0]},${p[it][1]}" }
        val url = "https://www.google.com/maps/dir/?api=1&origin=${p[0][0]},${p[0][1]}&destination=${p[n - 1][0]},${p[n - 1][1]}" +
            (if (wp.isNotEmpty()) "&waypoints=" + Uri.encode(wp) else "") + "&travelmode=driving"
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.google.android.apps.maps")
        try { ctx.startActivity(i) } catch (_: Exception) { Ui.toast("Google Maps non c'è: apro il percorso con un'altra app"); apriNelNavigatore(ctx, g) }
    }

    /* foto: ridotta a 1200 px, girata nel verso giusto */
    suspend fun importaFoto(ctx: Context, u: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val cr = ctx.contentResolver
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1200) s *= 2
            val b0 = cr.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return@withContext null
            val rot = try {
                cr.openInputStream(u)?.use {
                    when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) { 0f }
            val sc = minOf(1f, 1200f / maxOf(b0.width, b0.height))
            val m = Matrix().apply { postScale(sc, sc); postRotate(rot) }
            val b = Bitmap.createBitmap(b0, 0, 0, b0.width, b0.height, m, true)
            val id = Store.nuovoId()
            Store.fotoFile(id).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 72, it) }
            id
        } catch (_: Exception) { null }
    }

    /* ===== tabella e copie di sicurezza ===== */
    fun csv(): String {
        fun q(v: Any?) = "\"" + (v?.toString() ?: "").replace("\"", "\"\"") + "\""
        val righe = mutableListOf(listOf("Data", "Ora", "Comune", "Raccolta", "Problema", "Quanti", "Indirizzo", "Nota", "Foto", "Risolto", "Lat", "Lon", "Mappa"))
        for (g in Store.tutti()) for (e in g.ev) righe.add(listOf(
            dataBreve(e.ts), ora(e.ts), g.com, g.mat, tipo(e.k).t, e.q().toString(), e.ind ?: "", e.nota ?: "",
            e.f().size.toString(), e.risolto?.let { dataBreve(it) } ?: "", e.lat?.toString() ?: "", e.lon?.toString() ?: "",
            if (e.lat != null) "https://maps.google.com/?q=${e.lat},${e.lon}" else "",
        ))
        return "﻿" + righe.joinToString("\n") { r -> r.joinToString(";") { q(it) } }
    }

    suspend fun scrivi(ctx: Context, u: Uri, testo: String) = withContext(Dispatchers.IO) {
        ctx.contentResolver.openOutputStream(u, "wt")?.use { it.write(testo.toByteArray()) }
    }

    suspend fun copiaSicurezza(ctx: Context, u: Uri): Int {
        val giri = Store.gson.toJsonTree(Store.d.giri)
        val extra = Store.gson.toJsonTree(Store.d.comExtra ?: mutableListOf<String>())
        val ids = Store.d.giri.flatMap { g -> g.ev.flatMap { it.f() } + (g.mem ?: emptyList<Mem>()).filter { it.t == "foto" }.mapNotNull { it.file } }
        return withContext(Dispatchers.IO) {
            val o = JsonObject()
            o.addProperty("app", "giro"); o.addProperty("v", 2)
            o.add("giri", giri); o.add("comExtra", extra)
            val f = JsonObject()
            for (id in ids) {
                val file = Store.fotoFile(id)
                if (file.exists()) f.addProperty(id, "data:image/jpeg;base64," + Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
            }
            o.add("foto", f)
            ctx.contentResolver.openOutputStream(u, "wt")?.use { it.write(Store.gson.toJson(o).toByteArray()) }
            f.size()
        }
    }

    suspend fun caricaCopia(ctx: Context, u: Uri): Int? {
        val r = withContext(Dispatchers.IO) {
            try {
                val txt = ctx.contentResolver.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@withContext null
                val o = JsonParser.parseString(txt).asJsonObject
                val giri = Store.gson.fromJson(o.get("giri"), Array<Giro>::class.java)?.toMutableList() ?: return@withContext null
                o.getAsJsonObject("foto")?.entrySet()?.forEach { (id, v) ->
                    try { Store.fotoFile(id).writeBytes(Base64.decode(v.asString.substringAfter(","), Base64.DEFAULT)) } catch (_: Exception) {}
                }
                val ce = o.get("comExtra")?.let { Store.gson.fromJson(it, Array<String>::class.java)?.toMutableList() }
                giri to ce
            } catch (_: Exception) { null }
        } ?: return null
        Store.d.giri = r.first
        r.second?.let { Store.d.comExtra = it }
        Store.sistema()
        Store.save()
        return r.first.size
    }
}
