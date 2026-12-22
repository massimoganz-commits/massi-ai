package com.massi.agente

import android.content.Context
import android.util.Log
import java.io.File
import java.time.LocalTime

/** Il registro dell'agente: oltre che nel log di sistema (che il vivo a volte butta via) resta in un file dell'app, letto solo dalla prova col cavo. */
object Diario {
    private var file: File? = null
    fun init(c: Context) { if (file == null) try { file = c.getExternalFilesDir(null)?.let { File(it, "diario.txt") } } catch (_: Exception) {} }
    @Synchronized private fun segna(t: String) { val f = file ?: return
        try { if (f.length() > 200_000) f.writeText(f.readText().takeLast(60_000)); f.appendText("${LocalTime.now().toString().take(8)} Guida: $t\n") } catch (_: Exception) {} }
    fun i(tag: String, t: String): Int { segna(t); return Log.i(tag, t) }
    fun w(tag: String, t: String): Int { segna(t); return Log.w(tag, t) }
    fun w(tag: String, t: String, e: Throwable): Int { segna(t); return Log.w(tag, t, e) }
}
