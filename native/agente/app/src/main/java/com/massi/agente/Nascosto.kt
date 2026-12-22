package com.massi.agente

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/** Lo schermo nascosto: l'agente lavora lì e Massi intanto usa il telefono. Serve Shizuku acceso; se manca, si lavora sullo schermo vero come sempre. */
object Nascosto {
    const val SHIZUKU = "moe.shizuku.privileged.api"
    /** numero dello schermo su cui sta lavorando l'agente: 0 è quello vero */
    @Volatile var id = 0; private set
    /** 0 Shizuku non c'è, 1 è spento, 2 manca il permesso, 3 pronto */
    val stato = mutableIntStateOf(0)
    /** quello che si vede sullo schermo nascosto, in piccolo */
    val vista = mutableStateOf<Bitmap?>(null)
    private var guscio: IGuscio? = null; private var lettore: ImageReader? = null; private var ultima: Bitmap? = null; private var quando = 0L
    private val mano by lazy { Handler(android.os.HandlerThread("vista").apply { start() }.looper) }

    fun guarda(c: Context): Int { stato.intValue = try {
        val ce = try { c.packageManager.getPackageInfo(SHIZUKU, 0); true } catch (_: Exception) { false }
        if (Build.VERSION.SDK_INT < 30 || !ce && !Shizuku.pingBinder()) 0 else if (!Shizuku.pingBinder()) 1 else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) 2 else 3 } catch (e: Throwable) { 1 }; return stato.intValue }
    fun chiediPermesso() { try { Shizuku.requestPermission(77) } catch (e: Throwable) { Log.w("Guida", "shizuku: $e") } }
    private fun pref(c: Context) = c.getSharedPreferences("nascosto", 0)
    fun voluto(c: Context) = pref(c).getBoolean("on", true)
    fun voglio(c: Context, si: Boolean) { pref(c).edit().putBoolean("on", si).apply(); Store.ver.intValue++ }

    private fun args(c: Context) = Shizuku.UserServiceArgs(ComponentName(c.packageName, Guscio::class.java.name)).daemon(false).processNameSuffix("schermo").version(1).tag("agente")
    private var filo: ServiceConnection? = null
    private suspend fun collega(c: Context): IGuscio? { guscio?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        val r = CompletableDeferred<IGuscio?>(); val f = object : ServiceConnection { override fun onServiceConnected(n: ComponentName?, b: IBinder?) { r.complete(b?.takeIf { it.pingBinder() }?.let { IGuscio.Stub.asInterface(it) }) }; override fun onServiceDisconnected(n: ComponentName?) { guscio = null } }
        filo = f; Shizuku.bindUserService(args(c), f); return withTimeoutOrNull(12000) { r.await() }.also { guscio = it } }

    /** Crea lo schermo. Falso = si lavora su quello vero. */
    suspend fun accendi(c: Context): Boolean { spegni(); if (cieco || !voluto(c) || guarda(c) != 3) return false
        return try { val g = collega(c) ?: return false; val wm = c.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(0); val m = android.util.DisplayMetrics(); @Suppress("DEPRECATION") wm.getRealMetrics(m)
            val l = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 3); l.setOnImageAvailableListener({ x -> try { x.acquireLatestImage()?.use { i -> val ora = System.currentTimeMillis(); if (ora - quando > 350) { quando = ora; val p = i.planes[0]; val largo = p.rowStride / p.pixelStride; val b = Bitmap.createBitmap(largo, i.height, Bitmap.Config.ARGB_8888); b.copyPixelsFromBuffer(p.buffer); val t = if (largo == i.width) b else Bitmap.createBitmap(b, 0, 0, i.width, i.height); ultima = Bitmap.createScaledBitmap(t, 720, t.height * 720 / t.width, true); vista.value = ultima } } } catch (e: Exception) { Log.w("Guida", "vista: $e") } }, mano)
            lettore = l; val n = withContext(Dispatchers.IO) { g.crea(l.surface, m.widthPixels, m.heightPixels, m.densityDpi) }
            if (n <= 0) { l.close(); lettore = null; false } else { id = n; Log.i("Guida", "NASCOSTO acceso: schermo $n"); true } } catch (e: Throwable) { Log.w("Guida", "nascosto: $e"); spegni(); false } }
    private suspend fun sh(vararg c: String): String = withContext(Dispatchers.IO) { try { guscio?.comando(arrayOf(*c)) ?: "" } catch (e: Exception) { "errore: $e" } }
    suspend fun apri(pkg: String, comp: ComponentName, daCapo: Boolean): Boolean { val r = sh("am", "start", "--display", "$id", "-f", if (daCapo) "0x10008000" else "0x10000000", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", comp.flattenToShortString()); Log.i("Guida", "   nascosto: apro $pkg ${r.take(420).replace("\n", " ")}"); return "Error" !in r && "errore" !in r }
    suspend fun indietro(): Boolean { sh("input", "-d", "$id", "keyevent", "4"); return true }
    /** Porta sullo schermo vero l'app che stava usando di nascosto. */
    suspend fun mostra(): Boolean { if (id == 0) return false; val r = sh("am", "stack", "list"); var preso: String? = null
        for (x in Regex("RootTask id=(\\d+)[^\\n]*displayId=(\\d+)").findAll(r)) if (x.groupValues[2] == "$id") { preso = x.groupValues[1]; break }
        if (preso == null) { Log.i("Guida", "nascosto: niente da mostrare"); return false }; val e = sh("am", "display", "move-stack", preso, "0"); Log.i("Guida", "NASCOSTO portato davanti: $preso $e"); return "rror" !in e }
    /** Vero quando su questo telefono lo schermo nascosto si accende ma le app lì dentro non si riescono a leggere (visto sul vivo il 22/12): fino alla prossima apertura dell'app si lavora sullo schermo vero. */
    @Volatile var cieco = false
    /** L'app era già aperta sullo schermo vero? Allora la sposta su quello nascosto. */
    suspend fun sposta(pkg: String): Boolean { val r = sh("am", "stack", "list"); var task = ""; var dove = ""; val pezzi = ArrayList<String>()
        for (x in r.lines()) { Regex("RootTask id=(\\d+).*displayId=(\\d+)").find(x)?.let { task = it.groupValues[1]; dove = it.groupValues[2] }; if ("$pkg/" in x) pezzi += "$task schermo $dove" }
        Log.i("Guida", "nascosto: $pkg si trova in $pezzi (io lavoro sul $id)"); val t = pezzi.firstOrNull { !it.endsWith(" $id") } ?: return false
        val e = sh("am", "display", "move-stack", t.substringBefore(' '), "$id"); Log.i("Guida", "nascosto: spostata $e"); return "rror" !in e && "xception" !in e }
    fun foto(): Bitmap? = ultima
    fun spegni() { val n = id; id = 0; if (n != 0) { try { guscio?.chiudi(n) } catch (_: Exception) {}; Log.i("Guida", "NASCOSTO spento: $n") }; try { lettore?.close() } catch (_: Exception) {}; lettore = null; vista.value = null; ultima = null }
}
