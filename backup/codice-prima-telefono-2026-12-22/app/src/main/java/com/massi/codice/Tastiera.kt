package com.massi.codice

import android.text.InputType
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Campi per codice e comandi: dice alla tastiera di mandare i tasti così come sono (le varianti password su Vivo bloccano gli screenshot).
 * Così SwiftKey & co. non mettono maiuscole, spazi dopo il punto o correzioni,
 * e gli screenshot restano permessi.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SenzaSuggerimenti(contenuto: @Composable () -> Unit) {
    InterceptPlatformTextInput(interceptor = { richiesta, prossimo ->
        prossimo.startInputMethod(PlatformTextInputMethodRequest { info ->
            richiesta.createInputConnection(info).also {
                // come Termux: tastiera "grezza", manda solo i tasti premuti (URI + NO_SUGGESTIONS non bastava: "ls -la" diventava "ls - la")
                info.inputType = InputType.TYPE_NULL
            }
        })
    }) { contenuto() }
}
