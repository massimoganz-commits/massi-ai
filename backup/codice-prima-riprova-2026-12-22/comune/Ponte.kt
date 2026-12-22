package com.massi.codice.ponte

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import java.io.File
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Il ponte tra le pagine web e il telefono: fotocamera, microfono, posizione, scelta e salvataggio dei file.
 * Lo stesso file sta nel guscio (le app create) e in Codice (l'anteprima): quello che funziona in anteprima funziona nell'APK.
 * Solo Android puro, niente librerie: il guscio resta piccolo. I permessi si chiedono quando la pagina li usa, mai all'avvio,
 * e solo alle pagine dell'app (file://): un sito aperto da un link non riceve niente.
 */
class Ponte(private val a: Activity, private val w: WebView) {
    @Volatile private var locale = true
    private var scelta: ValueCallback<Array<Uri>>? = null

    init {
        w.settings.mediaPlaybackRequiresUserGesture = false
        w.settings.setGeolocationEnabled(true)
        w.addJavascriptInterface(Salvataggio(), "PonteTelefono")
        w.setDownloadListener { url, _, disposizione, mime, _ ->
            if (url.startsWith("blob:") || url.startsWith("data:")) {
                w.evaluateJavascript("window.__salva&&__salva(${org.json.JSONObject.quote(url)},'')", null)
            } else if (url.startsWith("http")) apriFuori(Uri.parse(url))
            else Log.w(TAG, "scaricamento non gestito: $url $disposizione $mime")
        }
    }

    // ---------- pagina ----------
    /** Da chiamare in onPageStarted e onPageFinished. */
    fun pagina(url: String?) {
        locale = url == null || url.startsWith("file:///")
        if (locale) w.evaluateJavascript(SCRIPT, null)
    }

    /** Telefono, mappe, mail, WhatsApp…: li apre l'app giusta. Le pagine normali restano dentro. */
    fun link(u: Uri): Boolean {
        val s = u.scheme?.lowercase() ?: return false
        if (s in setOf("http", "https", "file", "about", "blob", "data", "javascript")) return false
        if (s == "intent") {
            // un link non deve poter aprire schermate interne: solo app che accettano link
            val i = runCatching { Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return true
            i.addCategory(Intent.CATEGORY_BROWSABLE); i.component = null; i.selector = null
            avvia(i, "Non c'è un'app per aprire questo link")
        } else apriFuori(u)
        return true
    }
    private fun apriFuori(u: Uri) { avvia(Intent(Intent.ACTION_VIEW, u), "Non c'è un'app per aprire questo link") }
    private fun avvia(i: Intent, seManca: String): Boolean = try { a.startActivity(i); true } catch (e: Exception) { Log.w(TAG, "link: $e"); dici(seManca); false }

    // ---------- fotocamera e microfono dal vivo (getUserMedia) ----------
    fun permesso(r: PermissionRequest) {
        if (r.origin?.scheme != "file") { r.deny(); return }
        val servono = r.resources.mapNotNull { x -> PER_RISORSA[x]?.let { x to it } }
        if (servono.isEmpty()) { r.deny(); return }
        chiedi(servono.map { it.second }) {
            val ok = servono.filter { ha(it.second) }.map { it.first }
            // se la pagina è cambiata mentre si rispondeva, la richiesta non vale più
            runCatching { if (ok.size == servono.size) r.grant(ok.toTypedArray()) else r.deny() }.onFailure { Log.w(TAG, "richiesta scaduta: $it") }
        }
    }

    // ---------- posizione ----------
    fun posizione(origine: String, cb: GeolocationPermissions.Callback) {
        if (!origine.startsWith("file:")) { cb.invoke(origine, false, false); return }
        chiedi(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) {
            val ok = ha(Manifest.permission.ACCESS_FINE_LOCATION) || ha(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (ok && Build.VERSION.SDK_INT >= 28 && a.getSystemService(LocationManager::class.java)?.isLocationEnabled == false)
                dici("Accendi la Posizione del telefono (tendina in alto) e riprova")
            cb.invoke(origine, ok, false)
        }
    }

    // ---------- scelta dei file (<input type="file">) ----------
    fun scegli(cb: ValueCallback<Array<Uri>>, p: WebChromeClient.FileChooserParams): Boolean {
        scelta?.onReceiveValue(null); scelta = cb
        val tipi = tipi(p.acceptTypes)
        val foto = tipi.any { it.startsWith("image/") }; val video = tipi.any { it.startsWith("video/") }; val audio = tipi.any { it.startsWith("audio/") }
        if (p.isCaptureEnabled && (foto || video)) scatta(!foto)
        else if (p.isCaptureEnabled && audio) apri(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION), null) { galleria(tipi, false) }
        else galleria(tipi, p.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE)
        return true
    }

    private fun rispondi(u: Array<Uri>?) { scelta?.onReceiveValue(u); scelta = null }

    private fun galleria(tipi: List<String>, tanti: Boolean) {
        val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(tipi.singleOrNull() ?: "*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, tanti)
        if (tipi.size > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, tipi.toTypedArray())
        apri(i, null) { dici("Non trovo un'app per scegliere i file"); rispondi(null) }
    }

    /** Apre l'app Fotocamera e aspetta la foto (o il video). */
    private fun scatta(video: Boolean) {
        val via = {
            val dove = nuovoScatto(video)
            val i = Intent(if (video) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.ACTION_IMAGE_CAPTURE)
            if (dove != null) i.putExtra(MediaStore.EXTRA_OUTPUT, dove).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            apri(i, dove) { dici("Non trovo l'app Fotocamera"); rispondi(null) }
        }
        // Android: se l'app dichiara la fotocamera, serve il permesso anche per usare l'app Fotocamera
        if (dichiarato(Manifest.permission.CAMERA)) chiedi(listOf(Manifest.permission.CAMERA)) { if (ha(Manifest.permission.CAMERA)) via() else rispondi(null) } else via()
    }

    private fun nuovoScatto(video: Boolean): Uri? = if (Build.VERSION.SDK_INT < 29) null else runCatching {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${if (video) "video" else "foto"}-${System.currentTimeMillis()}.${if (video) "mp4" else "jpg"}")
            put(MediaStore.MediaColumns.MIME_TYPE, if (video) "video/mp4" else "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/" + nomeApp())
        }
        a.contentResolver.insert(if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
    }.getOrNull()

    private fun apri(i: Intent, scatto: Uri?, seManca: () -> Unit) {
        val n = numero.incrementAndGet()
        risultati[n] = { esito, dati ->
            val pieno = scatto != null && runCatching { a.contentResolver.openInputStream(scatto)?.use { it.read() >= 0 } }.getOrNull() == true
            val piu = dati?.clipData?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } }.orEmpty()
            val u = when {
                esito != Activity.RESULT_OK -> emptyList()
                pieno -> listOf(scatto!!)
                piu.isNotEmpty() -> piu
                dati?.data != null -> listOf(dati.data!!)
                else -> miniatura(dati)
            }
            if (scatto != null && scatto !in u) runCatching { a.contentResolver.delete(scatto, null, null) }   // niente foto vuote in Galleria
            rispondi(u.takeIf { it.isNotEmpty() }?.toTypedArray())
        }
        try { @Suppress("DEPRECATION") a.startActivityForResult(i, n) }
        catch (e: Exception) {
            Log.w(TAG, "apri: $e"); risultati.remove(n)
            if (scatto != null) runCatching { a.contentResolver.delete(scatto, null, null) }
            seManca()
        }
    }

    /** Telefoni vecchi (Android 8 e 9): la fotocamera restituisce solo una foto piccola. */
    private fun miniatura(d: Intent?): List<Uri> {
        @Suppress("DEPRECATION") val b = d?.extras?.get("data") as? Bitmap ?: return emptyList()
        val f = File(a.cacheDir, "foto-${System.currentTimeMillis()}.jpg")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return listOf(Uri.fromFile(f))
    }

    // ---------- salvataggio dei file (<a download>) ----------
    private class InCorso(val nome: String, val dove: String, val uri: Uri?, val file: File?, val out: OutputStream)
    private val inCorso = ConcurrentHashMap<Int, InCorso>()

    inner class Salvataggio {
        /** Numero del salvataggio, oppure -1 se non è riuscito. */
        @JavascriptInterface fun inizia(nome: String?, mime: String?): Int {
            if (!locale) return -1
            return try {
                val m = (mime ?: "").substringBefore(';').trim().lowercase()
                val n = nomeFile(nome, m)
                val s = crea(n, m)
                val id = numero.incrementAndGet(); inCorso[id] = s; id
            } catch (e: Exception) { Log.w(TAG, "salva: $e"); -1 }
        }
        @JavascriptInterface fun pezzo(id: Int, b64: String): Boolean = try { inCorso[id]!!.out.write(Base64.decode(b64, Base64.DEFAULT)); true } catch (e: Exception) { Log.w(TAG, "pezzo: $e"); false }
        @JavascriptInterface fun fine(id: Int, bene: Boolean) {
            val s = inCorso.remove(id)
            val ok = s != null && runCatching { s.out.close() }.isSuccess && bene
            if (ok && s!!.uri != null && Build.VERSION.SDK_INT >= 29) a.contentResolver.update(s.uri!!, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            if (!ok && s != null) { s.uri?.let { runCatching { a.contentResolver.delete(it, null, null) } }; s.file?.delete() }
            Log.i(TAG, if (ok) "salvato ${s!!.nome} in ${s.dove}" else "salvataggio non riuscito")
            a.runOnUiThread { dici(if (ok) "Salvato in ${s!!.dove}: ${s.nome}" else "Non sono riuscito a salvare il file") }
        }
    }

    private fun nomeFile(nome: String?, mime: String): String {
        var n = (nome ?: "").replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').takeLast(80)
        if (n.isBlank()) n = "file-${System.currentTimeMillis()}"
        if ('.' !in n) MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.let { n += ".$it" }
        return n
    }

    private fun crea(nome: String, mime: String): InCorso {
        if (Build.VERSION.SDK_INT < 29) {
            val f = File(a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), nome)
            return InCorso(nome, f.parent ?: "", null, f, f.outputStream())
        }
        // il tipo deve andare d'accordo con l'estensione, altrimenti Android ne aggiunge una seconda (voce.webm.weba)
        val vero = MimeTypeMap.getSingleton().getMimeTypeFromExtension(nome.substringAfterLast('.', "").lowercase()) ?: mime.ifBlank { "application/octet-stream" }
        val (dove, base, cartella) = when {
            vero.startsWith("image/") -> Triple("Galleria", MediaStore.Images.Media.EXTERNAL_CONTENT_URI, Environment.DIRECTORY_PICTURES)
            vero.startsWith("video/") && !mime.startsWith("audio/") -> Triple("Galleria", MediaStore.Video.Media.EXTERNAL_CONTENT_URI, Environment.DIRECTORY_MOVIES)
            else -> Triple("Download", MediaStore.Downloads.EXTERNAL_CONTENT_URI, Environment.DIRECTORY_DOWNLOADS)
        }
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, nome); put(MediaStore.MediaColumns.MIME_TYPE, vero)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$cartella/${nomeApp()}"); put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val u = a.contentResolver.insert(base, v) ?: error("Android non crea il file")
        return InCorso(nome, dove, u, null, a.contentResolver.openOutputStream(u) ?: error("Android non apre il file"))
    }

    private fun nomeApp() = a.applicationInfo.loadLabel(a.packageManager).toString().replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifBlank { "App" }

    // ---------- permessi ----------
    private fun ha(p: String) = a.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    @Suppress("DEPRECATION")
    private fun dichiarato(p: String) = runCatching { a.packageManager.getPackageInfo(a.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions?.contains(p) }.getOrNull() == true

    private fun chiedi(permessi: List<String>, poi: () -> Unit) {
        val mancano = permessi.filter { !ha(it) }
        if (mancano.isEmpty()) { poi(); return }
        val spenti = mancano.filter { !dichiarato(it) }
        if (spenti.isNotEmpty()) {
            dici("Questa app non può usare: ${nomi(spenti)}. Ricreala con Codice accendendolo in Crea APK."); poi(); return
        }
        coda.addLast(Domanda(a, mancano) { no ->
            if (no.isNotEmpty() && no.size == mancano.size)
                dici(if (no.any { a.shouldShowRequestPermissionRationale(it) }) "Permesso non dato: ${nomi(no)}" else "Permesso spento: ${nomi(no)}. Lo accendi in Impostazioni › App › ${nomeApp()} › Autorizzazioni")
            poi()
        })
        prossima()
    }
    private fun nomi(p: List<String>) = p.map { when (it) { Manifest.permission.CAMERA -> "fotocamera"; Manifest.permission.RECORD_AUDIO -> "microfono"; else -> "posizione" } }.distinct().joinToString(" e ")

    private fun dici(t: String) = Toast.makeText(a, t, Toast.LENGTH_LONG).show()

    fun chiudi() { rispondi(null); inCorso.keys.toList().forEach { k -> inCorso.remove(k)?.let { runCatching { it.out.close() } } } }

    private class Domanda(val a: Activity, val permessi: List<String>, val poi: (List<String>) -> Unit)

    companion object {
        private const val TAG = "Ponte"
        private val numero = AtomicInteger(4100)
        private val risultati = mutableMapOf<Int, (Int, Intent?) -> Unit>()
        private val coda = ArrayDeque<Domanda>()        // Android mostra una domanda alla volta
        private var aperta: Pair<Int, Domanda>? = null
        private val PER_RISORSA = mapOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE to Manifest.permission.CAMERA, PermissionRequest.RESOURCE_AUDIO_CAPTURE to Manifest.permission.RECORD_AUDIO)

        private fun prossima() {
            if (aperta != null) return
            val d = coda.removeFirstOrNull() ?: return
            val n = numero.incrementAndGet(); aperta = n to d
            d.a.requestPermissions(d.permessi.toTypedArray(), n)
        }
        /** Da onRequestPermissionsResult: true se la risposta era per il ponte. */
        fun suPermessi(n: Int): Boolean {
            val (k, d) = aperta ?: return false
            if (k != n) return false
            aperta = null
            d.poi(d.permessi.filter { d.a.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }); prossima()
            return true
        }
        /** Da onActivityResult: true se il risultato era per il ponte. */
        fun suRisultato(n: Int, esito: Int, dati: Intent?): Boolean { (risultati.remove(n) ?: return false)(esito, dati); return true }
        /** La schermata si chiude: le domande in sospeso non arriveranno più. */
        fun dimentica(a: Activity) { coda.removeAll { it.a === a }; if (aperta?.second?.a === a) aperta = null }

        /** Tipi MIME da accept=".pdf,image/…" (lista vuota = tutti i file). */
        fun tipi(accept: Array<String>?): List<String> = (accept ?: emptyArray()).flatMap { it.split(',') }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            .map { if (it.startsWith(".")) MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.drop(1)) ?: "*/*" else it }.filter { '/' in it }.distinct()
            .let { if ("*/*" in it) emptyList() else it }

        /** I tasti "Scarica" delle pagine (<a download> con blob: o data:) nel WebView non fanno niente: qui i dati passano al telefono a pezzi. */
        private val SCRIPT = """(function(){if(window.__salva||!window.PonteTelefono)return;
var ricordi=new Map(),crea=URL.createObjectURL;
URL.createObjectURL=function(b){var u=crea.call(URL,b);if(b instanceof Blob){ricordi.set(u,b);if(ricordi.size>12)ricordi.delete(ricordi.keys().next().value)}return u};
function leggi(b){return new Promise(function(s,n){var r=new FileReader();r.onload=function(){s(String(r.result).split(',')[1]||'')};r.onerror=function(){n(r.error)};r.readAsDataURL(b)})}
window.__salva=async function(u,nome){var id=-1,ok=false;try{
var b=ricordi.get(u)||await (await fetch(u)).blob();
id=PonteTelefono.inizia(nome||'',b.type||'');if(id<0){PonteTelefono.fine(-1,false);return}
ok=true;for(var i=0;i<b.size&&ok;i+=786432)ok=PonteTelefono.pezzo(id,await leggi(b.slice(i,i+786432)));
}catch(e){ok=false;console.warn('salvataggio: '+e)}PonteTelefono.fine(id,ok)};
function serve(a){return a&&a.hasAttribute('download')&&/^(blob|data):/.test(a.href)}
window.addEventListener('click',function(e){var a=e.target&&e.target.closest&&e.target.closest('a[download]');if(serve(a)&&!e.defaultPrevented){e.preventDefault();__salva(a.href,a.download)}});
var clic=HTMLElement.prototype.click;
HTMLAnchorElement.prototype.click=function(){if(serve(this)&&!this.isConnected)__salva(this.href,this.download);else clic.call(this)};
})()"""
    }
}

/** Il WebChromeClient con tutto collegato (alert e confirm compresi). */
open class PonteChrome(private val p: Ponte) : WebChromeClient() {
    // senza questo un <video> spento mostra un grosso simbolo grigio
    override fun getDefaultVideoPoster(): Bitmap? = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    override fun onPermissionRequest(r: PermissionRequest) = p.permesso(r)
    override fun onGeolocationPermissionsShowPrompt(origine: String, cb: GeolocationPermissions.Callback) = p.posizione(origine, cb)
    override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams) = p.scegli(cb, params)
}
