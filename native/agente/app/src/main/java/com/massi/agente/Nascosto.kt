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

    private fun args(c: Context) = Shizuku.UserServiceArgs(ComponentName(c.packageName, Guscio::class.java.name)).daemon(false).processNameSuffix("schermo").version(2).tag("agente")
    private var filo: ServiceConnection? = null
    private suspend fun collega(c: Context): IGuscio? { guscio?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        val r = CompletableDeferred<IGuscio?>()
        val f = object : ServiceConnection {
            override fun onServiceConnected(n: ComponentName?, b: IBinder?) { val g = b?.takeIf { it.pingBinder() }?.let { IGuscio.Stub.asInterface(it) }; guscio = g; r.complete(g) }
            override fun onServiceDisconnected(n: ComponentName?) { guscio = null; r.complete(null) }
        }
        filo = f; Shizuku.bindUserService(args(c), f)
        val g = withTimeoutOrNull(12000) { r.await() }
        if (g == null) { try { Shizuku.unbindUserService(args(c), f, true) } catch (e: Throwable) { Log.w("Guida", "shizuku scollega: $e") }; if (filo === f) filo = null }
        return g }

    private val riattacco = kotlinx.coroutines.sync.Mutex()
    /**
     * Dopo un aggiornamento il vivo lascia l'accessibilità accesa nelle impostazioni ma non ricollega il servizio (visto il 22/12). Spengo e riaccendo
     * solo la voce di quest'app, con Shizuku, e solo se Massi l'aveva già accesa. Gli altri servizi restano come sono.
     */
    suspend fun ricollega(c: Context): Boolean { riattacco.lock(); try {
        if (Mani.istanza != null) return true
        val chiave = android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        val tutti = (android.provider.Settings.Secure.getString(c.contentResolver, chiave) ?: "").split(':').filter { it.isNotBlank() }; val mia = tutti.filter { it.startsWith("${c.packageName}/") }
        if (mia.isEmpty() || guarda(c) != 3 || collega(c) == null) return false
        val senza = tutti - mia.toSet()
        try { if (senza.isEmpty()) sh("settings", "delete", "secure", chiave) else sh("settings", "put", "secure", chiave, senza.joinToString(":")); kotlinx.coroutines.delay(900) }
        finally { withContext(kotlinx.coroutines.NonCancellable) { sh("settings", "put", "secure", chiave, tutti.joinToString(":")); sh("settings", "put", "secure", "accessibility_enabled", "1") } }
        val ok = withTimeoutOrNull(6000) { while (Mani.istanza == null) kotlinx.coroutines.delay(200); true } ?: false
        Log.i("Guida", "accessibilità ricollegata da sola: $ok"); return ok
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { Log.w("Guida", "ricollega: $e"); return false } finally { riattacco.unlock() } }

    /** Crea lo schermo. Falso = si lavora su quello vero. */
    suspend fun accendi(c: Context): Boolean { spegni(); if (cieco || !voluto(c) || guarda(c) != 3) return false
        return try { val g = collega(c) ?: return false; val wm = c.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(0); val m = android.util.DisplayMetrics(); @Suppress("DEPRECATION") wm.getRealMetrics(m)
            val l = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 3); l.setOnImageAvailableListener({ x -> try { x.acquireLatestImage()?.use { i -> val ora = System.currentTimeMillis(); if (ora - quando > 350) { quando = ora; val p = i.planes[0]; val largo = p.rowStride / p.pixelStride; val b = Bitmap.createBitmap(largo, i.height, Bitmap.Config.ARGB_8888); b.copyPixelsFromBuffer(p.buffer); val t = if (largo == i.width) b else Bitmap.createBitmap(b, 0, 0, i.width, i.height); val piccola = Bitmap.createScaledBitmap(t, 720, t.height * 720 / t.width, true); if (t !== b) b.recycle(); if (piccola !== t) t.recycle(); ultima = piccola; vista.value = ultima } } } catch (e: Exception) { Log.w("Guida", "vista: $e") } }, mano)
            lettore = l; val n = withContext(Dispatchers.IO) { g.crea(l.surface, m.widthPixels, m.heightPixels, m.densityDpi) }
            if (n <= 0) { l.close(); lettore = null; false } else { id = n; Log.i("Guida", "NASCOSTO acceso: schermo $n"); true } } catch (e: Throwable) { Log.w("Guida", "nascosto: $e"); spegni(); false } }
    private suspend fun sh(vararg c: String): String = withContext(Dispatchers.IO) { try { guscio?.comando(arrayOf(*c)) ?: "" } catch (e: Exception) { "errore: $e" } }
    suspend fun apri(pkg: String, comp: ComponentName?, daCapo: Boolean): Boolean {
        val base = arrayOf("am", "start", "--display", "$id", "-f", if (daCapo) "0x10008000" else "0x10000000", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER")
        val r = if (comp != null) sh(*(base + arrayOf("-n", comp.flattenToShortString()))) else sh(*(base + arrayOf("-p", pkg)))
        Log.i("Guida", "   nascosto: apro $pkg ${r.take(420).replace("\n", " ")}")
        return !Regex("error|errore|exception|does not exist|not found", RegexOption.IGNORE_CASE).containsMatchIn(r)
    }
    suspend fun indietro(): Boolean { val r = sh("input", "-d", "$id", "keyevent", "4"); return !r.contains("errore", true) && !r.contains("error", true) }
    /** Porta sullo schermo vero l'app che stava usando di nascosto. */
    suspend fun mostra(): Boolean { if (id == 0) return false; val r = sh("am", "stack", "list"); var preso: String? = null
        for (x in Regex("(?:RootTask|Task) id=(\\d+)[^\\n]*displayId=(\\d+)").findAll(r)) if (x.groupValues[2] == "$id") { preso = x.groupValues[1]; break }
        if (preso == null) { Log.i("Guida", "nascosto: niente da mostrare"); return false }
        var e = sh("am", "display", "move-stack", preso, "0")
        if (Regex("error|errore|exception", RegexOption.IGNORE_CASE).containsMatchIn(e)) e = sh("am", "task", "move-task", preso, "0")
        Log.i("Guida", "NASCOSTO portato davanti: $preso $e")
        return !Regex("error|errore|exception", RegexOption.IGNORE_CASE).containsMatchIn(e) }
    /** Vero quando su questo telefono lo schermo nascosto si accende ma le app lì dentro non si riescono a leggere (visto sul vivo il 22/12): fino alla prossima apertura dell'app si lavora sullo schermo vero. */
    @Volatile var cieco = false
    /** L'app era già aperta sullo schermo vero? Allora la sposta su quello nascosto. */
    suspend fun sposta(pkg: String): Boolean { val r = sh("am", "stack", "list"); var task = ""; var dove = ""; val pezzi = ArrayList<String>()
        for (x in r.lines()) { Regex("RootTask id=(\\d+).*displayId=(\\d+)").find(x)?.let { task = it.groupValues[1]; dove = it.groupValues[2] }; if ("$pkg/" in x) pezzi += "$task schermo $dove" }
        Log.i("Guida", "nascosto: $pkg si trova in $pezzi (io lavoro sul $id)"); val t = pezzi.firstOrNull { !it.endsWith(" $id") } ?: return false
        val e = sh("am", "display", "move-stack", t.substringBefore(' '), "$id"); Log.i("Guida", "nascosto: spostata $e"); return "rror" !in e && "xception" !in e }
    /** Un tocco dato da Shizuku: arriva anche dove quello dell'accessibilità non passa. */
    suspend fun tappa(x: Int, y: Int) { sh("input", "-d", "$id", "tap", "$x", "$y") }
    /** Il pezzo di schermo (il display della calcolatrice) è cambiato rispetto a prima? Nullo se non si può sapere. */
    fun diversa(prima: Bitmap?, zone: List<android.graphics.Rect>, largo: Int): Boolean? { val ora = ultima ?: return null
        if (id == 0 || prima == null || zone.isEmpty()) return null
        if (prima === ora) return false          // nessuna immagine nuova: non si è mosso niente
        if (prima.isRecycled || prima.width != ora.width || prima.height != ora.height) return null
        return try { val k = ora.width.toFloat() / largo; var diversi = 0
            for (z in zone) for (y in (z.top * k).toInt() until minOf((z.bottom * k).toInt(), ora.height) step 2) for (x in (z.left * k).toInt() until minOf((z.right * k).toInt(), ora.width) step 2) {
                val a = prima.getPixel(x, y); val b = ora.getPixel(x, y); if (kotlin.math.abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) > 60) diversi++ }
            diversi > 90 } catch (e: Exception) { Log.w("Guida", "confronto: $e"); null } }
    fun foto(): Bitmap? = ultima
    fun spegni() { val n = id; id = 0; if (n != 0) { try { guscio?.chiudi(n) } catch (_: Exception) {}; Log.i("Guida", "NASCOSTO spento: $n") }; try { lettore?.close() } catch (_: Exception) {}; lettore = null; vista.value = null; ultima = null }
}
