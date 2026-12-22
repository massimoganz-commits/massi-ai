package com.massi.agente

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import com.massi.agente.Diario as Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Quello che si vede sopra le altre app mentre l'agente lavora: cosa fa, il tasto Ferma, le conferme. */
object Velo {
    private var barra: View? = null; private var scritta: TextView? = null; private var par: WindowManager.LayoutParams? = null
    private var pannello: View? = null
    private var attesa: CompletableDeferred<String?>? = null
    private var m: AccessibilityService? = null
    private const val VIOLA = 0xFF7C5CFF.toInt(); private const val CARTA = 0xFF1A1D33.toInt(); private const val ROSSO = 0xFFE5484D.toInt(); private const val VERDE = 0xFF1F9D6B.toInt()

    private fun dp(n: Int) = (n * m!!.resources.displayMetrics.density).toInt()
    private fun fondo(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun wm() = m!!.getSystemService(WindowManager::class.java)
    private fun tasto(t: String, c: Int, su: () -> Unit) = TextView(m).apply {
        text = t; setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER; background = fondo(c, 14); minHeight = dp(48)
        setPadding(dp(16), dp(8), dp(16), dp(8)); isClickable = true; contentDescription = t; setOnClickListener { su() }
    }

    fun mostra(s: AccessibilityService, t: String) {
        if (barra != null && m === s) { scritta?.text = t; return }
        via(); m = s
        val r = LinearLayout(s).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = fondo(CARTA, 26); setPadding(dp(16), dp(4), dp(4), dp(4)); elevation = dp(8).toFloat() }
        scritta = TextView(s).apply { text = t; setTextColor(Color.WHITE); textSize = 14f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE }
        r.addView(scritta, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        r.addView(tasto("Ferma", ROSSO) { Guida.ferma() })
        par = WindowManager.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(4) }
        try { wm().addView(r, par); barra = r; r.post { val a = IntArray(2); r.getLocationOnScreen(a); Log.i("Guida", "FERMA ${a[0] + r.width - dp(44)},${a[1] + r.height / 2}") } } catch (e: Exception) { Log.w("Guida", "velo: $e") }
    }

    /** Durante un tocco vero la barra lascia passare il dito. */
    fun trasparente(si: Boolean) {
        val b = barra ?: return; val p = par ?: return
        p.flags = if (si) p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        try { wm().updateViewLayout(b, p) } catch (_: Exception) {}
    }

    fun rispondi(t: String?) { attesa?.complete(t) }

    private suspend fun chiedi(s: AccessibilityService, titolo: String, testo: String, scrivere: Boolean): String? {
        if (m !== s || barra == null) mostra(s, titolo)
        attesa?.complete(null)
        val r = CompletableDeferred<String?>(); attesa = r
        val col = LinearLayout(s).apply { orientation = LinearLayout.VERTICAL; background = fondo(CARTA, 24); setPadding(dp(20), dp(20), dp(20), dp(16)) }
        col.addView(TextView(s).apply { text = titolo; setTextColor(Color.WHITE); textSize = 20f; typeface = android.graphics.Typeface.DEFAULT_BOLD })
        val scorri = android.widget.ScrollView(s)
        scorri.addView(TextView(s).apply { text = testo; setTextColor(0xFFDDE0F5.toInt()); textSize = 16f; setPadding(0, dp(8), 0, dp(16)) })
        col.addView(scorri, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            if (testo.length > 320) dp(240) else ViewGroup.LayoutParams.WRAP_CONTENT))
        var campo: EditText? = null
        if (scrivere) { campo = EditText(s).apply { setTextColor(Color.WHITE); setHintTextColor(0xFF9CA3C7.toInt()); hint = "Scrivi qui"; background = fondo(0xFF242845.toInt(), 12); setPadding(dp(12), dp(12), dp(12), dp(12)) }
            col.addView(campo, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }) }
        val riga = LinearLayout(s).apply { orientation = LinearLayout.HORIZONTAL }
        val no = tasto(if (scrivere) "Lascia stare" else "No", 0xFF3A3F63.toInt()) { r.complete(if (scrivere) null else "no") }
        val si = tasto(if (scrivere) "Rispondi" else "Sì, vai", if (scrivere) VIOLA else VERDE) { if (!scrivere) r.complete("si") else campo!!.text.toString().trim().let { if (it.isNotBlank()) r.complete(it) } }
        riga.addView(no, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }); riga.addView(si, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(riga)
        // sotto si scurisce ma resta toccabile: se intanto lo schermo cambia, Guida se ne accorge e non tocca
        val radice = android.widget.FrameLayout(s).apply {
            setBackgroundColor(0x99000000.toInt()); isClickable = true
            addView(col, android.widget.FrameLayout.LayoutParams(minOf(dp(380), s.resources.displayMetrics.widthPixels - dp(24)),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
        val p = WindowManager.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            if (scrivere) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN }
        try {
            wm().addView(radice, p); pannello = radice
            col.post { val a = IntArray(2); si.getLocationOnScreen(a); val b = IntArray(2); no.getLocationOnScreen(b); Log.i("Guida", "PANNELLO si=${a[0] + si.width / 2},${a[1] + si.height / 2} no=${b[0] + no.width / 2},${b[1] + no.height / 2}") }
            Parla.di("$titolo $testo")
            return withTimeoutOrNull(120_000) { r.await() }
        } finally { try { wm().removeView(radice) } catch (_: Exception) {}; pannello = null; if (attesa === r) attesa = null; Parla.zitto() }
    }

    /** true = sì, false = no, null = nessuna risposta in 2 minuti (o fermato). */
    suspend fun conferma(s: AccessibilityService, t: String): Boolean? = chiedi(s, "Confermi?", t, false)?.let { it == "si" }
    suspend fun domanda(s: AccessibilityService, t: String): String? = chiedi(s, "Ho una domanda", t, true)

    fun via() {
        attesa?.complete(null); attesa = null
        barra?.let { try { wm().removeView(it) } catch (_: Exception) {} }; pannello?.let { try { wm().removeView(it) } catch (_: Exception) {} }
        barra = null; pannello = null; scritta = null
    }
}
