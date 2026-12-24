package com.massi.testamolla

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.nio.ByteBuffer

/* Il video registrato dalla pagina: rimesso in un mp4 normale (durata giusta, si apre ovunque) e salvato in Galleria */
object Filmato {
    @Synchronized fun pronto(d: File, nome: String): File {
        val f = File(d, nome); if (f.length() > 0) return f
        val g = File(d, "grezzo")
        if (nome.endsWith(".mp4")) try { rifai(g, f); if (f.length() > 0) return f } catch (e: Exception) { Log.w("Testa", "mp4 lasciato com'era: $e") }
        g.copyTo(f, true); return f
    }
    private fun rifai(da: File, a: File) {
        val e = MediaExtractor(); var m: MediaMuxer? = null; var ok = false
        try {
            e.setDataSource(da.path)
            m = MediaMuxer(a.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val dove = HashMap<Int, Int>(); var max = 2 shl 20
            for (i in 0 until e.trackCount) { val t = e.getTrackFormat(i); if (t.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) max = maxOf(max, t.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)); dove[i] = m.addTrack(t); e.selectTrack(i) }
            require(dove.isNotEmpty()) { "vuoto" }
            m.start(); val b = ByteBuffer.allocateDirect(max); val q = MediaCodec.BufferInfo()
            while (true) {
                val n = e.readSampleData(b, 0); if (n < 0) break
                q.set(0, n, e.sampleTime, if (e.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                m.writeSampleData(dove.getValue(e.sampleTrackIndex), b, q); e.advance()
            }
            m.stop(); ok = true
        } finally { e.release(); try { m?.release() } catch (_: Exception) {}; if (!ok) a.delete() }
    }
    fun inGalleria(c: Context, f: File) {
        val r = c.contentResolver
        val v = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, f.name); put(MediaStore.Video.Media.MIME_TYPE, if (f.extension == "mp4") "video/mp4" else "video/webm")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Testa a molla"); put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val u = r.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v) ?: error("galleria")
        try {
            (r.openOutputStream(u) ?: error("galleria")).use { o -> f.inputStream().use { it.copyTo(o) } }
            r.update(u, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) { r.delete(u, null, null); throw e }
    }
}
