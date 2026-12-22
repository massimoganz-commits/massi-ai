package com.massi.agente

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Crea un PDF in formato A4 e lo salva nei Download. */
object Documento {
    private const val L = 595; private const val A = 842; private const val M = 56

    fun nome(t: String) = t.replace(Regex("[^\\p{L}\\p{N} _-]"), " ").replace(Regex("\\s+"), " ").trim().take(60).ifBlank { "Documento" }

    fun crea(c: Context, titolo: String, testo: String): Uri? {
        if (Build.VERSION.SDK_INT < 29) return null
        val doc = PdfDocument(); var num = 1
        var pag = doc.startPage(PdfDocument.PageInfo.Builder(L, A, num).create()); var y = M.toFloat()
        val piede = Paint().apply { textSize = 9f; color = Color.GRAY; textAlign = Paint.Align.CENTER; isAntiAlias = true }
        fun chiudi() { pag.canvas.drawText("$num", L / 2f, A - 28f, piede); doc.finishPage(pag) }
        fun nuova() { chiudi(); num++; pag = doc.startPage(PdfDocument.PageInfo.Builder(L, A, num).create()); y = M.toFloat() }
        fun blocco(t: String, dim: Float, forte: Boolean, prima: Float, rientro: Int = 0) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dim; color = Color.BLACK; typeface = Typeface.create(Typeface.SANS_SERIF, if (forte) Typeface.BOLD else Typeface.NORMAL) }
            val s = StaticLayout.Builder.obtain(t, 0, t.length, p, L - 2 * M - rientro).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.25f).build()
            y += prima
            // riga per riga, così un paragrafo lungo passa alla pagina dopo senza tagliarsi
            for (r in 0 until s.lineCount) {
                val h = (s.getLineBottom(r) - s.getLineTop(r)).toFloat()
                if (y + h > A - M) nuova()
                val riga = t.substring(s.getLineStart(r), s.getLineEnd(r)).trimEnd()
                pag.canvas.drawText(riga, (M + rientro).toFloat(), y - p.ascent(), p); y += h
            }
        }
        blocco(titolo, 21f, true, 0f); y += 8f
        for (x in testo.take(80000).replace("\\n", "\n").replace("**", "").lines()) {
            val r = x.trim()
            when {
                r.isEmpty() -> y += 7f
                r.startsWith("#") -> blocco(r.trimStart('#').trim(), 14.5f, true, 9f)
                r.startsWith("- ") || r.startsWith("• ") || r.startsWith("* ") -> blocco("•  " + r.drop(2).trim(), 11.5f, false, 2f, 12)
                else -> blocco(r, 11.5f, false, 3f)
            }
        }
        chiudi()
        var u: Uri? = null
        return try {
            val v = ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, nome(titolo) + ".pdf"); put(MediaStore.Downloads.MIME_TYPE, "application/pdf"); put(MediaStore.Downloads.IS_PENDING, 1) }
            u = c.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return null
            val out = c.contentResolver.openOutputStream(u!!) ?: return null
            out.use { doc.writeTo(it) }
            c.contentResolver.update(u!!, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            u
        } catch (_: Exception) {
            u?.let { try { c.contentResolver.delete(it, null, null) } catch (_: Exception) {} }   // niente PDF vuoti nei Download
            null
        } finally { doc.close() }
    }
}
