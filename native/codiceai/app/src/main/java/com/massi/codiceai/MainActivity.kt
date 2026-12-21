package com.massi.codiceai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.massi.codiceai.ui.Colori
import com.massi.codiceai.ui.DialogoImpostazioniAI
import com.massi.codiceai.ui.SchermataAgente
import com.massi.codiceai.ui.SchermataAnteprima
import com.massi.codiceai.ui.SchermataEditor
import com.massi.codiceai.ui.SchermataProgetti
import com.massi.codiceai.ui.SchermataTerminale
import com.massi.codiceai.ui.TemaCodiceAI

/**
 * Codice AI — programma dal telefono con un agente AI.
 * Progetti, editor con evidenziazione della sintassi, chat con l'agente,
 * terminale, anteprima web ed esportazione per la compilazione APK.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TemaCodiceAI {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AppCodiceAI()
                }
            }
        }
    }
}

private fun iconaScheda(scheda: Scheda): ImageVector = when (scheda) {
    Scheda.PROGETTI -> Icons.Filled.Folder
    Scheda.EDITOR -> Icons.Filled.Code
    Scheda.AGENTE -> Icons.Filled.SmartToy
    Scheda.TERMINALE -> Icons.Filled.Terminal
    Scheda.ANTEPRIMA -> Icons.Filled.Preview
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCodiceAI() {
    val contesto = LocalContext.current
    val stato = remember { StatoApp(contesto) }
    val snackbar = remember { SnackbarHostState() }
    var mostraImpostazioni by remember { mutableStateOf(false) }

    LaunchedEffect(stato.messaggioBreve) {
        val messaggio = stato.messaggioBreve
        if (messaggio != null) {
            snackbar.showSnackbar(messaggio)
            stato.messaggioBreve = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (stato.progettoCorrente != null) {
                            "Codice AI · ${stato.progettoCorrente?.name}"
                        } else {
                            "Codice AI"
                        }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Colori.Sfondo,
                    titleContentColor = Colori.Testo
                ),
                actions = {
                    IconButton(onClick = { mostraImpostazioni = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "Impostazioni agente AI"
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Colori.Superficie) {
                Scheda.entries.forEach { scheda ->
                    NavigationBarItem(
                        selected = stato.scheda == scheda,
                        onClick = { stato.scheda = scheda },
                        icon = {
                            Icon(iconaScheda(scheda), contentDescription = scheda.etichetta)
                        },
                        label = { Text(scheda.etichetta) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Colori.Sfondo,
                            selectedTextColor = Colori.Primario,
                            indicatorColor = Colori.Primario,
                            unselectedIconColor = Colori.TestoDebole,
                            unselectedTextColor = Colori.TestoDebole
                        )
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Colori.Sfondo
    ) { margini ->
        Box(modifier = Modifier.padding(margini)) {
            when (stato.scheda) {
                Scheda.PROGETTI -> SchermataProgetti(stato)
                Scheda.EDITOR -> SchermataEditor(stato)
                Scheda.AGENTE -> SchermataAgente(stato)
                Scheda.TERMINALE -> SchermataTerminale(stato)
                Scheda.ANTEPRIMA -> SchermataAnteprima(stato)
            }
        }
    }

    if (mostraImpostazioni) {
        DialogoImpostazioniAI(stato = stato, onChiudi = { mostraImpostazioni = false })
    }
}
