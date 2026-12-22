package com.massi.codice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.android.apksig.ApkSigner
import java.io.File
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.text.Normalizer
import javax.security.auth.x500.X500Principal
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Crea un APK vero, sul telefono: prende il "guscio" (app WebView già compilata),
 * ci mette dentro i file del progetto in assets/www e lo firma con apksig.
 * Ogni app ha il suo nome sotto l'icona e il suo pacchetto (com.massi.<nome>), scritti nel manifest binario:
 * e la sua icona (Icona.kt), al posto dell'unica immagine del guscio:
 * app con nomi diversi convivono, la stessa app ricreata si aggiorna.
 */
object Apk {
    private const val PACCHETTO_GUSCIO = "com.massi.codice.miaapp"
    private const val NOME_GUSCIO = "La mia app"
    // nomi delle app native di Massi: un'app creata non deve scontrarsi con loro
    private val RISERVATI = setOf("codice", "agente", "amiche", "casteggio", "erika", "etichetta", "ganz", "giro", "melodia", "miao", "nav", "ricette", "scadenze", "scatto", "soraya", "tavola", "turni")

    /** "Calcolatrice" → com.massi.calcolatrice ("Città è bella" → com.massi.cittaebella). */
    fun pacchetto(nome: String): String {
        var s = Normalizer.normalize(nome, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().replace(Regex("[^a-z0-9]"), "")
        if (s.isEmpty()) s = "app"
        if (s[0].isDigit()) s = "app$s"
        s = s.take(40)
        if (s in RISERVATI) s += "mia"
        return "com.massi.$s"
    }

    /** Chiave per firmare le app create: nasce nel portachiavi protetto del telefono e non ne esce mai (niente chiavi nel codice). */
    private fun chiave(): Pair<PrivateKey, X509Certificate> {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!ks.containsAlias("firma-app")) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder("firma-app", KeyProperties.PURPOSE_SIGN)
                    .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .setCertificateSubject(X500Principal("CN=Le mie app, O=Codice Massi")).build())
            }.generateKeyPair()
        }
        return (ks.getKey("firma-app", null) as PrivateKey) to (ks.getCertificate("firma-app") as X509Certificate)
    }

    fun crea(c: Context, p: File, nome: String): File {
        val dir = File(c.cacheDir, "apk").apply { mkdirs() }
        val grezzo = File(dir, "grezzo.apk")
        val icona = Icona.png(p, nome); var icone = 0
        ZipOutputStream(grezzo.outputStream()).use { zo ->
            ZipInputStream(c.assets.open("guscio.apk")).use { zi ->
                while (true) {
                    val e = zi.nextEntry ?: break
                    if (e.name.startsWith("META-INF/")) continue   // vecchia firma: si rifà
                    var dati = zi.readBytes()
                    if (e.name == "AndroidManifest.xml") {
                        dati = Manifesto.sostituisci(dati, mapOf(PACCHETTO_GUSCIO to pacchetto(nome), NOME_GUSCIO to nome.trim()) + Permessi.cambi(Permessi.leggi(p)))
                        check(Manifesto.stringhe(dati).contains(pacchetto(nome))) { "manifest non aggiornato" }
                    }
                    if (e.name.startsWith("res/") && e.name.endsWith(".png")) { dati = icona; icone++ }
                    val n = ZipEntry(e.name)
                    if (e.method == ZipEntry.STORED) {   // resources.arsc deve restare non compresso
                        n.method = ZipEntry.STORED; n.size = dati.size.toLong(); n.compressedSize = dati.size.toLong()
                        n.crc = CRC32().apply { update(dati) }.value
                    }
                    zo.putNextEntry(n); zo.write(dati); zo.closeEntry()
                }
            }
            check(icone == 1) { "icona non inserita ($icone)" }
            p.walkTopDown().filter { it.isFile && !it.name.startsWith(".") }.forEach { f ->
                zo.putNextEntry(ZipEntry("assets/www/" + f.relativeTo(p).path.replace('\\', '/')))
                f.inputStream().use { it.copyTo(zo) }; zo.closeEntry()
            }
            zo.putNextEntry(ZipEntry("assets/www/nome.txt")); zo.write(nome.toByteArray()); zo.closeEntry()
        }
        val (chiave, cert) = chiave()
        val out = File(dir, S.nomeSicuro(nome).replace(' ', '_').ifBlank { "app" } + ".apk")
        out.delete()
        ApkSigner.Builder(listOf(ApkSigner.SignerConfig.Builder("app", chiave, listOf(cert)).build()))
            .setInputApk(grezzo).setOutputApk(out).setMinSdkVersion(26)
            .setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(false)
            .build().sign()
        grezzo.delete()
        return out
    }

    fun uri(c: Context, f: File): Uri = FileProvider.getUriForFile(c, "com.massi.codice.file", f)

    /** false = prima serve il permesso "Installa app sconosciute" (apro le impostazioni). */
    fun installa(c: Context, f: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !c.packageManager.canRequestPackageInstalls()) {
            c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri(c, f), "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    fun condividi(c: Context, f: File, mime: String) {
        c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri(c, f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Condividi ${f.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
