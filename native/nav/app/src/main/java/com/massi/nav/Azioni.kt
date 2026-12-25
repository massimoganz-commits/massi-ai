package com.massi.nav

import kotlinx.coroutines.launch
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Azioni {
    private fun iso(t: Long): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(t))
    fun data(t: Long): String = SimpleDateFormat("EEE d MMM, HH:mm", Locale.ITALIAN).format(Date(t))

    fun inizia(): Traccia {
        val t = Traccia(System.currentTimeMillis(), "Percorso del " + data(System.currentTimeMillis()), System.currentTimeMillis(), 0L, mutableListOf())
        Store.pos?.let { t.pts.add(Pt(it.latitude, it.longitude, System.currentTimeMillis())) }
        Store.d.cur = t; Store.salva(); return t
    }

    /* in pausa non si registrano punti, distanza e tempo */
    fun pausa() {
        val t = Store.d.cur ?: return
        if (!t.inPausa) { t.pausaDa = System.currentTimeMillis(); Store.salva() }
    }

    fun riprendi() {
        val t = Store.d.cur ?: return
        if (t.inPausa) { t.pausaMs += System.currentTimeMillis() - t.pausaDa; t.pausaDa = 0L; t.seg++; Store.salva() }
    }

    fun ferma(): Traccia? {
        val t = Store.d.cur ?: return null
        riprendi()
        t.fine = System.currentTimeMillis()
        Store.d.cur = null
        if (t.pts.size >= 2) Store.d.tracce.add(0, t)
        Store.salva(); return t.takeIf { it.pts.size >= 2 }
    }

    fun gpx(t: Traccia): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"Massi Nav\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        append("<trk><name>").append(t.nome.replace("&", "e").replace("<", "")).append("</name><trkseg>\n")
        for ((i, p) in t.pts.withIndex()) {
            if (i > 0 && p.seg != t.pts[i - 1].seg) append("</trkseg><trkseg>\n")   // dopo una pausa: pezzo nuovo
            append("<trkpt lat=\"${p.lat}\" lon=\"${p.lon}\"><ele>${p.alt}</ele><time>${iso(p.t)}</time></trkpt>\n")
        }
        append("</trkseg></trk>\n</gpx>\n")
    }

    fun condividi(ctx: Context, t: Traccia) {
        try {
            val f = File(ctx.cacheDir, "percorso-${t.id}.gpx"); f.writeText(gpx(t))
            val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/gpx+xml")
                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Manda il percorso").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { Log.w("Nav", "condividi: $e"); Ui.toast("Non riesco a mandare il file") }
    }

    /* file .gpx ricevuto (da Giro o da altri) */
    fun importa(ctx: Context, u: Uri): Traccia? = try {
        val x = ctx.contentResolver.openInputStream(u)!!.bufferedReader().use { it.readText() }
        val re = Regex("<(?:trkpt|rtept|wpt)[^>]*?lat=\"([-0-9.]+)\"[^>]*?lon=\"([-0-9.]+)\"|<(?:trkpt|rtept|wpt)[^>]*?lon=\"([-0-9.]+)\"[^>]*?lat=\"([-0-9.]+)\"")
        val pts = re.findAll(x).map { m ->
            if (m.groupValues[1].isNotEmpty()) Pt(m.groupValues[1].toDouble(), m.groupValues[2].toDouble()) else Pt(m.groupValues[4].toDouble(), m.groupValues[3].toDouble())
        }.toMutableList()
        val nome = Regex("<name>([^<]{1,80})</name>").find(x)?.groupValues?.get(1) ?: "Percorso ricevuto"
        if (pts.size < 2) null else Traccia(System.currentTimeMillis(), nome, System.currentTimeMillis(), System.currentTimeMillis(), pts).also { Store.d.tracce.add(0, it); Store.salva() }
    } catch (e: Exception) { Log.w("Nav", "importa: $e"); null }

    /* apre la meta in un'altra app di mappe */
    fun apriFuori(ctx: Context, lat: Double, lon: Double) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { Ui.toast("Nessuna altra app di mappe") }
    }

    /* la foto della strada davanti al posto (Street View, si apre fuori dall'app) */
    fun strada(ctx: Context, lat: Double, lon: Double) {
        // mai la pagina web: sul Vivo finiva su Maps Go (25/12). Street View se c'è Google Maps vero, se no il satellite qui dentro
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("google.streetview:cbll=$lat,$lon")).setPackage("com.google.android.apps.maps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) {
            Store.d.strato = 2; Store.salva(); Vista.segui = false; Vista.vaiA = org.osmdroid.util.GeoPoint(lat, lon)
            Guida.scope.launch { kotlinx.coroutines.delay(700); Vista.mv?.controller?.setZoom(18.5) }
            Ui.toast("🛰️ Ti mostro il posto dal satellite. Col tasto 🗺️ torni alla mappa di prima")
        }
    }

    /* la mia posizione: link Google Maps (si apre su ogni telefono, anteprima su WhatsApp) e OpenStreetMap */
    fun condividiPosizione(ctx: Context, lat: Double, lon: Double) {
        val la = String.format(Locale.US, "%.6f", lat); val lo = String.format(Locale.US, "%.6f", lon)
        val t = "📍 Sono qui: https://maps.google.com/?q=$la,$lo\n(OpenStreetMap: https://www.openstreetmap.org/?mlat=$la&mlon=$lo#map=18/$la/$lo)"
        try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Manda la mia posizione").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }

    fun condividiPosto(ctx: Context, nome: String, lat: Double, lon: Double) {
        val t = "$nome\nhttps://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=18/$lat/$lon"
        try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Manda il posto").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}
