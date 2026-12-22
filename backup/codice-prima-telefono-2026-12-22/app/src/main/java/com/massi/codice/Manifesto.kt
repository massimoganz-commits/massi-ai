package com.massi.codice

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Cambia testi dentro un AndroidManifest.xml compilato (formato binario AXML):
 * riscrive la tabella delle stringhe e lascia il resto com'è (gli indici delle stringhe non cambiano).
 * Serve per dare a ogni app creata il suo nome sotto l'icona e il suo pacchetto.
 */
object Manifesto {
    private const val XML = 0x0003
    private const val POOL = 0x0001
    private const val UTF8 = 0x100

    private fun le(d: ByteArray) = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN)

    fun stringhe(d: ByteArray): List<String> {
        val b = le(d)
        require(b.getShort(0).toInt() == XML && b.getShort(8).toInt() == POOL) { "manifest non riconosciuto" }
        val n = b.getInt(16); val utf8 = b.getInt(24) and UTF8 != 0; val inizio = 8 + b.getInt(28)
        return (0 until n).map { leggi(d, inizio + b.getInt(8 + 28 + it * 4), utf8) }
    }

    fun sostituisci(d: ByteArray, cambi: Map<String, String>): ByteArray {
        val b = le(d)
        require(b.getShort(0).toInt() == XML && b.getShort(8).toInt() == POOL) { "manifest non riconosciuto" }
        val vecchia = b.getInt(12); val n = b.getInt(16); val flags = b.getInt(24)
        require(b.getInt(20) == 0) { "manifest con stili: non gestito" }
        val utf8 = flags and UTF8 != 0
        val testi = stringhe(d).map { cambi[it] ?: it }
        val dati = ByteArrayOutputStream(); val pos = IntArray(n)
        testi.forEachIndexed { i, s -> pos[i] = dati.size(); dati.write(codifica(s, utf8)) }
        while (dati.size() % 4 != 0) dati.write(0)
        val testa = 28 + n * 4
        val pool = le(ByteArray(testa + dati.size()))
        pool.putShort(POOL.toShort()).putShort(28).putInt(testa + dati.size()).putInt(n).putInt(0).putInt(flags).putInt(testa).putInt(0)
        pos.forEach { pool.putInt(it) }; pool.put(dati.toByteArray())
        val resto = d.copyOfRange(8 + vecchia, d.size)
        val out = le(ByteArray(8 + pool.capacity() + resto.size))
        out.put(d, 0, 4).putInt(out.capacity()).put(pool.array()).put(resto)
        return out.array()
    }

    private fun u16(d: ByteArray, p: Int) = (d[p].toInt() and 0xff) or ((d[p + 1].toInt() and 0xff) shl 8)

    private fun leggi(d: ByteArray, p0: Int, utf8: Boolean): String {
        var p = p0
        if (utf8) {
            p += if (d[p].toInt() and 0x80 != 0) 2 else 1                      // lunghezza in caratteri
            var nb = d[p].toInt() and 0xff
            if (nb and 0x80 != 0) { nb = ((nb and 0x7f) shl 8) or (d[p + 1].toInt() and 0xff); p += 2 } else p += 1
            return String(d, p, nb, Charsets.UTF_8)
        }
        var n = u16(d, p)
        if (n and 0x8000 != 0) { n = ((n and 0x7fff) shl 16) or u16(d, p + 2); p += 4 } else p += 2
        return String(d, p, n * 2, Charsets.UTF_16LE)
    }

    private fun codifica(s: String, utf8: Boolean): ByteArray {
        val o = ByteArrayOutputStream()
        fun len8(x: Int) { if (x > 0x7f) { o.write((x shr 8) or 0x80); o.write(x and 0xff) } else o.write(x) }
        if (utf8) {
            val by = s.toByteArray(Charsets.UTF_8)
            len8(s.length); len8(by.size); o.write(by); o.write(0)
        } else {
            val n = s.length
            if (n > 0x7fff) { val a = (n shr 16) or 0x8000; o.write(a and 0xff); o.write(a shr 8) }
            o.write(n and 0xff); o.write((n shr 8) and 0xff)
            o.write(s.toByteArray(Charsets.UTF_16LE)); o.write(0); o.write(0)
        }
        return o.toByteArray()
    }
}
