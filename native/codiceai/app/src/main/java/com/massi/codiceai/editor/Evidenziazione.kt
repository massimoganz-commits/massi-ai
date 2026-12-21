package com.massi.codiceai.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle

/**
 * Evidenziazione della sintassi per l'editor: parole chiave, stringhe,
 * commenti e numeri, con colori coerenti col tema scuro.
 * Funziona per Kotlin, Java, JavaScript, HTML, CSS, XML, JSON e simili.
 */
class EvidenziazioneSintassi : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(evidenzia(text.text), OffsetMapping.Identity)
    }

    private fun evidenzia(codice: String): AnnotatedString {
        return buildAnnotatedString {
            var i = 0
            val n = codice.length
            while (i < n) {
                val resto = codice.substring(i)
                val corrispondenza = REGEX.find(resto)
                if (corrispondenza == null) {
                    append(resto)
                    break
                }
                // Testo normale prima del token riconosciuto
                if (corrispondenza.range.first > 0) {
                    append(resto.substring(0, corrispondenza.range.first))
                }
                val token = corrispondenza.value
                val stile = when {
                    corrispondenza.groups[1] != null -> STILE_COMMENTO
                    corrispondenza.groups[2] != null -> STILE_STRINGA
                    corrispondenza.groups[3] != null -> STILE_NUMERO
                    corrispondenza.groups[4] != null -> STILE_PAROLA_CHIAVE
                    corrispondenza.groups[5] != null -> STILE_TAG
                    else -> STILE_NORMALE
                }
                withStyle(stile) { append(token) }
                i += corrispondenza.range.last + 1
            }
        }
    }

    companion object {
        private val STILE_NORMALE = SpanStyle(color = Color(0xFFE5EDF7))
        private val STILE_COMMENTO = SpanStyle(
            color = Color(0xFF64748B),
            fontStyle = FontStyle.Italic
        )
        private val STILE_STRINGA = SpanStyle(color = Color(0xFF86EFAC))
        private val STILE_NUMERO = SpanStyle(color = Color(0xFFFBBF24))
        private val STILE_PAROLA_CHIAVE = SpanStyle(color = Color(0xFFC4B5FD))
        private val STILE_TAG = SpanStyle(color = Color(0xFF38BDF8))

        private const val PAROLE_CHIAVE =
            "fun|val|var|class|object|interface|package|import|return|if|else|when|for|while|do|" +
                "break|continue|try|catch|finally|throw|throws|new|this|super|null|true|false|" +
                "public|private|protected|internal|open|final|abstract|override|suspend|async|await|" +
                "const|let|function|typeof|instanceof|void|int|long|double|float|boolean|char|byte|" +
                "short|static|extends|implements|enum|data|sealed|companion|init|constructor|by|" +
                "in|is|as|out|get|set|it|def|print|echo|include|require|from|export|default|switch|" +
                "case|delete|yield|lambda|pass|None|True|False|self|vararg|lateinit|inline|reified"

        // Gruppi: 1 commento, 2 stringa, 3 numero, 4 parola chiave, 5 tag/attributo HTML-XML
        private val REGEX = Regex(
            "(//[^\\n]*|/\\*[\\s\\S]*?\\*/|<!--[\\s\\S]*?-->)" +
                "|(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`)" +
                "|(\\b\\d[\\d_]*(?:\\.\\d+)?[fFlL]?\\b)" +
                "|(\\b(?:$PAROLE_CHIAVE)\\b)" +
                "|(</?[A-Za-z][\\w-]*|\\b[A-Za-z-]+(?=\\s*=))"
        )
    }
}
