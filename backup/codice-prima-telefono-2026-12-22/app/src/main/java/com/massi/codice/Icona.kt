package com.massi.codice

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.Normalizer

/**
 * L'icona delle app create: un simbolo su sfondo colorato, oppure una foto del telefono.
 * La scelta resta nel progetto (file nascosti .icona.json e .icona.png), così ricreando l'app l'icona non cambia.
 */
object Icona {
    const val LATO = 432        // 108dp: il telefono mostra solo i 2/3 centrali
    private const val VISTA = 288

    data class Scelta(val simbolo: String, val colore: Int, val foto: Boolean)

    val COLORI = listOf(
        0xFF5B7CFA.toInt() to 0xFF2B3FC4.toInt(), 0xFF22C58B.toInt() to 0xFF0B7A5A.toInt(), 0xFFFF8A4C.toInt() to 0xFFD9481C.toInt(),
        0xFFFF6B9A.toInt() to 0xFFC2275F.toInt(), 0xFFA970FF.toInt() to 0xFF6527C9.toInt(), 0xFF35C3E8.toInt() to 0xFF0E6FA8.toInt(),
        0xFFFFC94A.toInt() to 0xFFE08A00.toInt(), 0xFF4A5568.toInt() to 0xFF1A202C.toInt())
    val SIMBOLI = listOf("🧮", "🎮", "🧠", "📝", "📔", "✅", "📅", "⏰", "🎵", "📷", "💰", "🛒", "🍝", "🏋️", "🌤️", "🗺️", "🐱", "📚", "🌍", "🎲", "❤️", "⭐", "🚀", "🔧", "💬", "⚽")

    private val PAROLE = listOf(
        "calcol" to "🧮", "memory" to "🧠", "quiz" to "❓", "tetris" to "🧱", "snake" to "🐍", "serpent" to "🐍", "scacch" to "♟️", "tris" to "❌", "dadi" to "🎲",
        "gioc" to "🎮", "game" to "🎮", "diari" to "📔", "nota" to "📝", "note" to "📝", "appunt" to "📝", "todo" to "✅", "cose da fare" to "✅", "attivita" to "✅",
        "calendar" to "📅", "agenda" to "📅", "turni" to "📅", "timer" to "⏱️", "cronomet" to "⏱️", "svegl" to "⏰", "orolog" to "⏰", "music" to "🎵", "foto" to "📷",
        "spes" to "🛒", "lista" to "🛒", "soldi" to "💰", "bilanc" to "💰", "conti" to "💰", "ricett" to "🍝", "cucin" to "🍝", "ristorant" to "🍽️", "palestr" to "🏋️",
        "allenam" to "🏋️", "meteo" to "🌤️", "mappa" to "🗺️", "viagg" to "✈️", "gatt" to "🐱", "cane" to "🐶", "libr" to "📚", "tradutt" to "🌍", "salut" to "❤️", "chat" to "💬", "calcio" to "⚽")

    /** Simbolo adatto al nome dell'app, oppure null. */
    fun daNome(nome: String): String? {
        val n = Normalizer.normalize(nome, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
        return PAROLE.firstOrNull { (p, _) -> Regex("\\b" + Regex.escape(p)).containsMatchIn(n) }?.second
    }

    /** L'AI deve dare un simbolo solo: parole o frasi non si accettano. */
    fun simboloValido(s: String): String? = s.trim().takeIf { it.isNotEmpty() && it.length <= 11 && it.none { ch -> ch.isLetterOrDigit() || ch.isWhitespace() || ch == '<' } && it.codePointAt(0) > 0x2000 }

    private fun fileScelta(p: File) = File(p, ".icona.json")
    private fun fileFoto(p: File) = File(p, ".icona.png")
    private fun json(p: File) = try { JSONObject(fileScelta(p).readText()) } catch (_: Exception) { JSONObject() }

    fun leggi(p: File, nome: String): Scelta {
        val j = json(p)
        val simbolo = j.optString("simbolo").ifBlank { daNome(nome) ?: j.optString("ai").ifBlank { nome.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "★" } }
        return Scelta(simbolo, j.optInt("colore", (p.name.hashCode() and 0x7fffffff) % COLORI.size).coerceIn(COLORI.indices), j.optBoolean("foto") && fileFoto(p).isFile)
    }
    fun salva(p: File, s: Scelta) { fileScelta(p).writeText(json(p).put("simbolo", s.simbolo).put("colore", s.colore).put("foto", s.foto).toString()) }
    /** Simbolo proposto dall'agente: vale solo se Massi non ne ha scelto uno. */
    fun proponi(p: File, simbolo: String) { simboloValido(simbolo)?.let { fileScelta(p).writeText(json(p).put("ai", it).toString()) } }

    /** Copia nel progetto la foto scelta, ritagliata quadrata. */
    fun salvaFoto(c: Context, p: File, u: Uri): Boolean {
        val b: Bitmap = (if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, u)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val m = minOf(info.size.width, info.size.height); if (m > 1024) d.setTargetSampleSize(m / 512)
        } else c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) }) ?: return false
        val l = minOf(b.width, b.height)
        val q = Bitmap.createScaledBitmap(Bitmap.createBitmap(b, (b.width - l) / 2, (b.height - l) / 2, l, l), LATO, LATO, true)
        fileFoto(p).outputStream().use { q.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return true
    }

    fun disegna(p: File, s: Scelta): Bitmap {
        val b = Bitmap.createBitmap(LATO, LATO, Bitmap.Config.ARGB_8888); val cv = Canvas(b); val m = LATO / 2f
        val pt = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val foto = if (s.foto) BitmapFactory.decodeFile(fileFoto(p).path) else null
        if (foto != null) {
            // attorno la foto sfocata (il bordo si vede solo muovendo le icone), al centro la foto intera
            cv.drawBitmap(Bitmap.createScaledBitmap(foto, 12, 12, true), null, Rect(0, 0, LATO, LATO), pt)
            val o = (LATO - VISTA) / 2f - 2
            cv.drawBitmap(foto, null, RectF(o, o, LATO - o, LATO - o), pt)
            return b
        }
        val (su, giu) = COLORI[s.colore]
        pt.shader = LinearGradient(0f, 0f, LATO.toFloat(), LATO.toFloat(), su, giu, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, LATO.toFloat(), LATO.toFloat(), pt)
        pt.shader = null; pt.color = 0x26FFFFFF; cv.drawCircle(m - 60, m - 80, 150f, pt)   // riflesso leggero
        pt.color = 0xFFFFFFFF.toInt(); pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 200f
        val r = Rect(); pt.getTextBounds(s.simbolo, 0, s.simbolo.length, r)
        val grande = maxOf(r.width(), r.height()).coerceAtLeast(1)
        pt.textSize = 200f * 165f / grande; pt.getTextBounds(s.simbolo, 0, s.simbolo.length, r)
        pt.setShadowLayer(10f, 0f, 6f, 0x55000000)
        cv.drawText(s.simbolo, m - r.exactCenterX(), m - r.exactCenterY(), pt)
        return b
    }

    /** Come si vedrà sul telefono (solo la parte centrale). */
    fun anteprima(p: File, s: Scelta): Bitmap = ((LATO - VISTA) / 2).let { Bitmap.createBitmap(disegna(p, s), it, it, VISTA, VISTA) }

    fun png(p: File, nome: String): ByteArray = ByteArrayOutputStream().also { disegna(p, leggi(p, nome)).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
