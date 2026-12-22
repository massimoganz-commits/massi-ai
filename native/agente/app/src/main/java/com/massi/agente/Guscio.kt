/*
 * Lo schermo nascosto è fatto come in Mika (https://github.com/wangzan101/Mika, Copyright 2026 wangzan101, Apache License 2.0)
 * e scrcpy (https://github.com/Genymobile/scrcpy, Copyright 2018-2024 Genymobile e Romain Vimont, Apache License 2.0):
 * idee, valori dei flag e contesto "shell" vengono da lì, riscritti e accorciati per Agente Massi.
 */
package com.massi.agente

import android.annotation.SuppressLint
import android.app.Application
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Build
import android.os.Looper
import android.util.Log
import android.view.Surface
import java.util.concurrent.ConcurrentHashMap
import kotlin.system.exitProcess

/** Gira dentro Shizuku, con i permessi del cavo USB: crea lo schermo nascosto e ci apre le app. */
class Guscio : IGuscio.Stub {
    constructor() : super() { preparati() }
    constructor(c: Context) : super() { preparati() }
    private val schermi = ConcurrentHashMap<Int, VirtualDisplay>()
    private fun preparati() { if (Looper.getMainLooper() == null) @Suppress("DEPRECATION") Looper.prepareMainLooper() }
    private class Shell(b: Context) : ContextWrapper(b) {
        override fun getPackageName() = "com.android.shell"
        override fun getOpPackageName() = "com.android.shell"
        override fun getApplicationContext(): Context = this
        override fun getAttributionSource(): AttributionSource = AttributionSource.Builder(2000).setPackageName("com.android.shell").build()
    }
    private val contesto: Context by lazy { val at = Class.forName("android.app.ActivityThread"); val t = at.getMethod("currentActivityThread").invoke(null) ?: at.getMethod("systemMain").invoke(null)
        val c = Shell(at.getDeclaredMethod("getSystemContext").apply { isAccessible = true }.invoke(t) as Context)
        runCatching { val f = at.getDeclaredField("mInitialApplication").apply { isAccessible = true }; if (f.get(t) == null) f.set(t, android.app.Instrumentation.newApplication(Application::class.java, c)) }; c }

    override fun crea(s: Surface, w: Int, h: Int, dpi: Int): Int {
        val dm = DisplayManager::class.java.getDeclaredConstructor(Context::class.java).apply { isAccessible = true }.newInstance(contesto)
        // pubblico, solo roba sua, col tocco, gira con l'app, si svuota quando si chiude
        var base = 1 or (1 shl 3) or (1 shl 6) or (1 shl 7) or (1 shl 8); if (Build.VERSION.SDK_INT >= 33) base = base or (1 shl 13)
        // fidato, gruppo suo, mai bloccato; e non ruba la tastiera allo schermo vero
        var pieno = base; if (Build.VERSION.SDK_INT >= 33) pieno = pieno or (1 shl 10) or (1 shl 11) or (1 shl 12); if (Build.VERSION.SDK_INT >= 34) pieno = pieno or (1 shl 14) or (1 shl 16)
        var errore = ""
        for (f in listOf(pieno, base).distinct()) { val v = try { dm.createVirtualDisplay("agente-massi", w, h, dpi, s, f) } catch (e: Throwable) { errore = "$e"; null } ?: continue
            val id = v.display.displayId; schermi[id] = v; politica(id); return id }
        Log.w("Guscio", "schermo non creato: $errore"); return -1
    }
    @SuppressLint("PrivateApi") private fun politica(id: Int) { runCatching { val wm = Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null)!!; val i = Int::class.java
        runCatching { wm.javaClass.getMethod("setWindowingMode", i, i).invoke(wm, id, 1) }; runCatching { wm.javaClass.getMethod("setDisplayImePolicy", i, i).invoke(wm, id, 2) } } }
    override fun chiudi(id: Int) { schermi.remove(id)?.release() }
    override fun comando(c: Array<String>): String = try {
        val p = ProcessBuilder(*c).redirectErrorStream(true).start()
        val sb = StringBuilder()
        val lettore = Thread { try { p.inputStream.bufferedReader().forEachLine { if (sb.length < 60000) sb.append(it).append('\n') } } catch (_: Exception) {} }
        lettore.start()
        if (!p.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); lettore.join(1000); "errore: comando troppo lento" }
        else { lettore.join(2000); sb.toString().take(60000) }
    } catch (e: Exception) { "errore: $e" }
    override fun destroy() { schermi.values.forEach { it.release() }; exitProcess(0) }
}
