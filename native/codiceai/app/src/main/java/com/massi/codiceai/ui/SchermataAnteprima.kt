package com.massi.codiceai.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.massi.codiceai.Scheda
import com.massi.codiceai.StatoApp
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SchermataAnteprima(stato: StatoApp) {
    val progetto = stato.progettoCorrente
    val indexHtml = progetto?.let { File(it, "index.html") }
    var ricariche by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Anteprima web", style = MaterialTheme.typography.headlineMedium)
                Text(
                    when {
                        progetto == null -> "Nessun progetto aperto"
                        indexHtml?.exists() == true -> "${progetto.name} / index.html"
                        else -> "«${progetto.name}» non ha un index.html"
                    },
                    color = Colori.TestoDebole,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (indexHtml?.exists() == true) {
                OutlinedButton(onClick = {
                    val vista = webView
                    if (vista != null && vista.canGoBack()) vista.goBack()
                    else stato.mostraMessaggio("Nessuna pagina precedente.")
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Indietro")
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { ricariche++ }) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Ricarica")
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        when {
            progetto == null -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Colori.Superficie),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        StatoVuoto(
                            titolo = "Nessun progetto aperto",
                            descrizione = "Apri un progetto web nella scheda Progetti per vederne l'anteprima qui.",
                            testoAzione = "Vai ai progetti",
                            onAzione = { stato.scheda = Scheda.PROGETTI }
                        )
                    }
                }
            }
            indexHtml == null || !indexHtml.exists() -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Colori.Superficie),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        StatoVuoto(
                            titolo = "Niente da mostrare in anteprima",
                            descrizione = "Questo progetto non contiene index.html " +
                                "(è normale per un progetto Android: per provarlo serve l'APK, " +
                                "vedi il pulsante «Compila APK» nella scheda Progetti). " +
                                "Se crei un file index.html nella radice del progetto, " +
                                "l'anteprima lo caricherà da qui."
                        )
                    }
                }
            }
            else -> {
                AndroidView(
                    modifier = Modifier.fillMaxSize().padding(bottom = 12.dp),
                    factory = { contesto ->
                        WebView(contesto).apply {
                            webViewClient = WebViewClient()
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            webView = this
                            loadUrl("file://" + indexHtml.absolutePath)
                        }
                    },
                    update = { vista ->
                        webView = vista
                        // Ricarica solo quando l'utente preme Ricarica o cambia progetto
                        val urlAtteso = "file://" + indexHtml.absolutePath
                        val chiave = "$urlAtteso#$ricariche"
                        if (vista.tag != chiave) {
                            vista.tag = chiave
                            vista.loadUrl(urlAtteso)
                        }
                    }
                )
            }
        }
    }
}
