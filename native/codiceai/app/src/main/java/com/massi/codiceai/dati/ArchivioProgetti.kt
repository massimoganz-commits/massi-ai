package com.massi.codiceai.dati

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Tipo di progetto creabile dai template inclusi nell'app. */
enum class TipoProgetto(val etichetta: String, val cartellaAsset: String) {
    WEB("App web (HTML, CSS, JavaScript)", "template-web"),
    ANDROID("App Android (Kotlin + Compose)", "template-android")
}

/**
 * Gestione dei progetti e dei file salvati nella memoria interna dell'app
 * (filesDir/progetti). Nessun file lascia il telefono senza un'azione esplicita.
 */
class ArchivioProgetti(private val contesto: Context) {

    val cartellaProgetti: File
        get() = File(contesto.filesDir, "progetti").apply { mkdirs() }

    fun elencoProgetti(): List<File> =
        cartellaProgetti.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

    /** Crea un progetto dal template scelto. Restituisce la cartella o null se il nome è già usato. */
    fun creaProgetto(nome: String, tipo: TipoProgetto): File? {
        val nomePulito = nome.trim()
        if (nomePulito.isEmpty()) return null
        val destinazione = File(cartellaProgetti, nomePulito)
        if (destinazione.exists()) return null
        destinazione.mkdirs()
        copiaDaAsset(tipo.cartellaAsset, destinazione)
        return destinazione
    }

    /**
     * Copia ricorsivamente una cartella dagli asset.
     * Alcuni nomi vengono rinominati perché Android ignora i file nascosti negli asset:
     * "github" diventa ".github" e "gitignore.txt" diventa ".gitignore".
     */
    private fun copiaDaAsset(percorsoAsset: String, destinazione: File) {
        val elementi = contesto.assets.list(percorsoAsset) ?: return
        if (elementi.isEmpty()) {
            // È un file
            contesto.assets.open(percorsoAsset).use { ingresso ->
                FileOutputStream(destinazione).use { uscita -> ingresso.copyTo(uscita) }
            }
            return
        }
        destinazione.mkdirs()
        for (nome in elementi) {
            val nomeFinale = when (nome) {
                "github" -> ".github"
                "gitignore.txt" -> ".gitignore"
                else -> nome
            }
            copiaDaAsset("$percorsoAsset/$nome", File(destinazione, nomeFinale))
        }
    }

    fun rinomina(elemento: File, nuovoNome: String): File? {
        val nomePulito = nuovoNome.trim()
        if (nomePulito.isEmpty() || nomePulito.contains('/') || nomePulito.contains('\\')) return null
        val destinazione = File(elemento.parentFile, nomePulito)
        if (destinazione.exists()) return null
        return if (elemento.renameTo(destinazione)) destinazione else null
    }

    fun elimina(elemento: File): Boolean =
        if (elemento.isDirectory) elemento.deleteRecursively() else elemento.delete()

    fun duplicaProgetto(progetto: File): File? {
        var destinazione = File(cartellaProgetti, progetto.name + " copia")
        var numero = 2
        while (destinazione.exists()) {
            destinazione = File(cartellaProgetti, progetto.name + " copia $numero")
            numero++
        }
        return try {
            progetto.copyRecursively(destinazione, overwrite = false)
            destinazione
        } catch (e: Exception) {
            null
        }
    }

    /** Crea un file vuoto (o con contenuto iniziale) dentro [cartella]. */
    fun creaFile(cartella: File, nome: String): File? {
        val nomePulito = nome.trim().trimStart('/')
        if (nomePulito.isEmpty()) return null
        val file = File(cartella, nomePulito)
        if (file.exists()) return null
        file.parentFile?.mkdirs()
        return try {
            file.writeText(contenutoIniziale(file.name))
            file
        } catch (e: Exception) {
            null
        }
    }

    fun creaCartella(cartella: File, nome: String): File? {
        val nomePulito = nome.trim().trimStart('/')
        if (nomePulito.isEmpty()) return null
        val nuova = File(cartella, nomePulito)
        if (nuova.exists()) return null
        return if (nuova.mkdirs()) nuova else null
    }

    private fun contenutoIniziale(nomeFile: String): String = when {
        nomeFile.endsWith(".html") ->
            "<!DOCTYPE html>\n<html lang=\"it\">\n<head>\n  <meta charset=\"UTF-8\">\n" +
                "  <title>Nuova pagina</title>\n</head>\n<body>\n  <h1>Ciao!</h1>\n</body>\n</html>\n"
        nomeFile.endsWith(".kt") -> "// Nuovo file Kotlin\n"
        nomeFile.endsWith(".js") -> "// Nuovo file JavaScript\n"
        nomeFile.endsWith(".css") -> "/* Nuovo foglio di stile */\n"
        nomeFile.endsWith(".md") -> "# Titolo\n\nTesto.\n"
        else -> ""
    }

    /**
     * Crea uno ZIP completo del progetto nella cache (cartella "condivisi"),
     * pronto da condividere o caricare su GitHub per compilare l'APK.
     */
    fun creaZipProgetto(progetto: File): File? {
        return try {
            val cartellaCondivisi = File(contesto.cacheDir, "condivisi").apply { mkdirs() }
            val zip = File(cartellaCondivisi, progetto.name.replace(' ', '-') + ".zip")
            ZipOutputStream(FileOutputStream(zip)).use { uscita ->
                progetto.walkTopDown()
                    .filter { it.isFile }
                    .filter { !it.path.contains("/build/") && !it.path.contains("/.gradle/") }
                    .forEach { file ->
                        val percorsoRelativo =
                            progetto.name + "/" + file.relativeTo(progetto).path
                        uscita.putNextEntry(ZipEntry(percorsoRelativo))
                        file.inputStream().use { it.copyTo(uscita) }
                        uscita.closeEntry()
                    }
            }
            zip
        } catch (e: Exception) {
            null
        }
    }
}
