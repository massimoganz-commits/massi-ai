package com.massi.stati

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import android.util.Log
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class Pezzo(val uri: Uri, val nome: String, val video: Boolean, val t: Long, val mime: String)

object Dati {
    private const val DOVE = "Stati salvati"
    /** null = manca ancora il permesso sulla cartella */
    val stati = mutableStateOf<Map<Fonte, List<Pezzo>?>>(emptyMap())
    val salvati = mutableStateOf<List<Pezzo>>(emptyList())
    val nomiSalvati = mutableStateOf<Set<String>>(emptySet())
    val pronto = mutableStateOf(false)
    private val uno = Mutex()
    private fun pref(c: Context) = c.getSharedPreferences("stati", 0)
    fun daSolo(c: Context) = pref(c).getBoolean("daSolo", false)
    fun daSolo(c: Context, si: Boolean) = pref(c).edit().putBoolean("daSolo", si).apply()

    private fun albero(c: Context, f: Fonte): Uri? {
        val u = pref(c).getString("albero_${f.name}", null)?.let(Uri::parse) ?: return null
        return u.takeIf { c.contentResolver.persistedUriPermissions.any { p -> p.uri == u && p.isReadPermission } }
    }
    /** false se non è la cartella di WhatsApp */
    fun scelta(c: Context, f: Fonte, u: Uri): Boolean {
        if (!Cartelle.giusta(DocumentsContract.getTreeDocumentId(u), f)) return false
        c.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        pref(c).edit().putString("albero_${f.name}", u.toString()).apply(); return true
    }

    private fun figli(c: Context, albero: Uri, id: String, fai: (String, String, String, Long, Long) -> Unit) {
        try {
            c.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(albero, id),
                arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_SIZE), null, null, null)?.use { q ->
                while (q.moveToNext()) fai(q.getString(0) ?: continue, q.getString(1) ?: "", q.getString(2) ?: "", q.getLong(3), q.getLong(4)) }
        } catch (e: Exception) { Log.w("Stati", "cartella: ${e.javaClass.simpleName}") }   // una delle strade possibili può non esserci
    }
    private fun leggi(c: Context, f: Fonte): List<Pezzo>? {
        val a = albero(c, f) ?: return null; val radice = DocumentsContract.getTreeDocumentId(a)
        val strade = Cartelle.strade(radice, f).toMutableList()
        Cartelle.conti(radice, f)?.let { figli(c, a, it) { id, _, mime, _, _ -> if (mime == Document.MIME_TYPE_DIR) strade += Cartelle.delConto(id) } }
        val l = ArrayList<Pezzo>()
        for (s in strade.distinct()) figli(c, a, s) { id, nome, mime, t, dim ->
            val v = Cartelle.video(mime, nome)
            if (dim > 0 && (v || Cartelle.foto(mime, nome))) l += Pezzo(DocumentsContract.buildDocumentUriUsingTree(a, id), nome, v, t, mime.ifBlank { if (v) "video/mp4" else "image/jpeg" })
        }
        return l.distinctBy { it.nome }.sortedByDescending { it.t }
    }
    private fun leggiSalvati(c: Context): List<Pezzo> {
        val l = ArrayList<Pezzo>()
        for ((base, v) in listOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false, MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true)) try {
            c.contentResolver.query(base, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.MIME_TYPE),
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf("%/$DOVE/%"), null)?.use { q ->
                while (q.moveToNext()) l += Pezzo(ContentUris.withAppendedId(base, q.getLong(0)), q.getString(1) ?: "", v, q.getLong(2) * 1000, q.getString(3) ?: if (v) "video/mp4" else "image/jpeg") }
        } catch (e: Exception) { Log.w("Stati", "salvati: $e") }
        return l.sortedByDescending { it.t }
    }
    /** ritorna quanti ne ha salvati da solo */
    suspend fun aggiorna(c: Context): Int = uno.withLock {
        val s = withContext(Dispatchers.IO) { Fonte.entries.associateWith { leggi(c, it) } }
        var gia = withContext(Dispatchers.IO) { leggiSalvati(c) }; var n = 0
        if (daSolo(c)) { val nomi = gia.map { it.nome }.toSet(); val nuovi = s.values.filterNotNull().flatten().filter { Cartelle.nomeSalvato(it.nome) !in nomi }
            if (nuovi.isNotEmpty()) { n = withContext(Dispatchers.IO) { nuovi.count { copia(c, it) } }; gia = withContext(Dispatchers.IO) { leggiSalvati(c) } } }
        stati.value = s; salvati.value = gia; nomiSalvati.value = gia.map { it.nome }.toSet(); pronto.value = true
        Log.i("Stati", "stati ${s.values.sumOf { it?.size ?: 0 }}, salvati ${gia.size}"); n
    }
    fun giaSalvato(p: Pezzo) = Cartelle.nomeSalvato(p.nome) in nomiSalvati.value

    private fun copia(c: Context, p: Pezzo): Boolean {
        val r = c.contentResolver; var u: Uri? = null
        return try {
            u = r.insert(if (p.video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, Cartelle.nomeSalvato(p.nome)); put(MediaStore.MediaColumns.MIME_TYPE, p.mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, (if (p.video) "Movies/" else "Pictures/") + DOVE); put(MediaStore.MediaColumns.IS_PENDING, 1) }) ?: return false
            val n = r.openInputStream(p.uri)!!.use { i -> r.openOutputStream(u)!!.use { o -> i.copyTo(o) } }
            check(n > 0); r.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null); true
        } catch (e: Exception) { Log.w("Stati", "copia: $e"); u?.let { try { r.delete(it, null, null) } catch (_: Exception) {} }; false }   // niente file a metà in galleria
    }
    /** ritorna salvati e non riusciti; quelli già salvati non si raddoppiano */
    suspend fun salva(c: Context, l: List<Pezzo>): Pair<Int, Int> {
        val r = uno.withLock { val da = l.filter { !giaSalvato(it) }; val n = withContext(Dispatchers.IO) { da.count { copia(c, it) } }; n to da.size - n }
        aggiorna(c); return r
    }
    suspend fun elimina(c: Context, l: List<Pezzo>): Int {
        val n = uno.withLock { withContext(Dispatchers.IO) { l.count { try { c.contentResolver.delete(it.uri, null, null) > 0 } catch (e: Exception) { Log.w("Stati", "elimina: $e"); false } } } }
        aggiorna(c); return n
    }

    private val piccole = object : LruCache<String, Bitmap>(48 * 1024) { override fun sizeOf(k: String, b: Bitmap) = b.byteCount / 1024 }
    fun piccolaPronta(p: Pezzo): Bitmap? = piccole.get(p.uri.toString())
    suspend fun piccola(c: Context, p: Pezzo): Bitmap? = piccolaPronta(p) ?: withContext(Dispatchers.IO) {
        (try { c.contentResolver.loadThumbnail(p.uri, Size(512, 512), null) } catch (_: Exception) { null } ?: if (p.video) fotogramma(c, p) else grande(c, p, 512))?.also { piccole.put(p.uri.toString(), it) }
    }
    private fun fotogramma(c: Context, p: Pezzo): Bitmap? { val m = MediaMetadataRetriever()
        return try { m.setDataSource(c, p.uri); m.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 512, 512) } catch (_: Exception) { null } finally { try { m.release() } catch (_: Exception) {} } }
    fun grande(c: Context, p: Pezzo, lato: Int): Bitmap? = try {
        android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.contentResolver, p.uri)) { d, i, _ ->
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE; val m = maxOf(i.size.width, i.size.height); if (m > lato) d.setTargetSize(maxOf(1, i.size.width * lato / m), maxOf(1, i.size.height * lato / m)) }
    } catch (e: Exception) { Log.w("Stati", "foto: $e"); null }
}
