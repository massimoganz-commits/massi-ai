package com.massi.nav

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/* Voce del telefono in italiano per le indicazioni (funziona anche senza internet). */
object Voce {
    private var tts: TextToSpeech? = null
    private var pronta = false

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val t = tts ?: return@TextToSpeech
                val r = t.setLanguage(Locale.ITALIAN)
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) t.setLanguage(Locale.getDefault())
                // mai una voce da scaricare: resta muta
                try {
                    val v = t.voice
                    if (v != null && v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true) {
                        t.voices?.firstOrNull { it.locale.language == "it" && it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true }?.let { t.voice = it }
                    }
                } catch (_: Exception) {}
                t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                // la radio si abbassa mentre parlo e torna su quando ho finito
                t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(id: String?) { Radio.voce(true) }
                    override fun onDone(id: String?) { Radio.voce(false) }
                    @Deprecated("vecchie versioni") override fun onError(id: String?) { Radio.voce(false) }
                    override fun onStop(id: String?, interrupted: Boolean) { Radio.voce(false) }
                })
                pronta = true
            } else Log.w("Nav", "voce non disponibile: $st")
        }
    }

    fun di(testo: String) {
        Log.w("Nav", "voce: $testo")
        if (!Store.d.voce || !pronta) return
        try { tts?.speak(testo, TextToSpeech.QUEUE_FLUSH, Bundle(), "nav" + System.nanoTime()) } catch (_: Exception) {}
    }

    fun zitto() { try { tts?.stop() } catch (_: Exception) {} }
}
