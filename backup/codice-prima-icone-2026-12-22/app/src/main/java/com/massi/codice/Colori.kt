package com.massi.codice

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

val C_COMMENTO = Color(0xFF6A7A8C)
val C_STRINGA = Color(0xFFA5D6A7)
val C_PAROLA = Color(0xFFC792EA)
val C_NUMERO = Color(0xFFF78C6C)
val C_TIPO = Color(0xFFFFCB6B)
val C_FUNZIONE = Color(0xFF82AAFF)
val C_TAG = Color(0xFFFF7A90)
val C_ATTR = Color(0xFFFFCB6B)

/** Una regola: una regex con gruppi, e il colore di ogni gruppo (in ordine). */
private class Lingua(val re: Regex, val colori: List<Color>)

private fun parole(vararg p: String) = p.joinToString("|")
private const val STR = "\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'"
private const val NUM = "\\b\\d+(?:\\.\\d+)?\\b"

private val C_LIKE = listOf(C_COMMENTO, C_STRINGA, C_PAROLA, C_NUMERO, C_TIPO, C_FUNZIONE)
private fun cLike(kw: String, commento: String = "//[^\\n]*|/\\*[\\s\\S]*?\\*/", str: String = "$STR|`(?:\\\\.|[^`\\\\])*`") =
    Lingua(Regex("($commento)|($str)|\\b($kw)\\b|($NUM)|(\\b[A-Z][A-Za-z0-9_]*\\b)|(\\b[a-zA-Z_]\\w*(?=\\s*\\())"), C_LIKE)

private val JS = cLike(parole("var", "let", "const", "function", "return", "if", "else", "for", "while", "do", "switch", "case", "break", "continue", "new", "class", "extends", "import", "export", "from", "default", "async", "await", "try", "catch", "finally", "throw", "typeof", "instanceof", "of", "in", "this", "null", "undefined", "true", "false", "interface", "type"))
private val KT = cLike(parole("fun", "val", "var", "class", "object", "interface", "return", "if", "else", "when", "for", "while", "do", "import", "package", "private", "public", "internal", "override", "data", "sealed", "enum", "companion", "null", "true", "false", "this", "is", "as", "in", "try", "catch", "finally", "throw", "suspend", "lateinit", "static", "void", "int", "boolean", "new", "extends", "implements", "final", "lazy", "by"))
private val C = cLike(parole("int", "char", "float", "double", "void", "long", "short", "unsigned", "struct", "return", "if", "else", "for", "while", "do", "switch", "case", "break", "continue", "include", "define", "const", "static", "class", "public", "private", "new", "delete", "true", "false", "nullptr", "NULL"))
private val PY = cLike(parole("def", "class", "return", "if", "elif", "else", "for", "while", "in", "not", "and", "or", "import", "from", "as", "try", "except", "finally", "raise", "with", "lambda", "None", "True", "False", "pass", "break", "continue", "yield", "self", "print", "is", "global"), commento = "#[^\\n]*", str = "\"\"\"[\\s\\S]*?\"\"\"|$STR")
private val SH = cLike(parole("if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case", "esac", "function", "return", "echo", "export", "local", "in", "cd", "exit"), commento = "#[^\\n]*", str = STR)
private val HTML = Lingua(Regex("(<!--[\\s\\S]*?-->)|(\"[^\"]*\"|'[^']*')|(</?[a-zA-Z][\\w-]*|/?>|<!DOCTYPE[^>]*>)|([\\w-]+(?==))"), listOf(C_COMMENTO, C_STRINGA, C_TAG, C_ATTR))
private val CSS = Lingua(Regex("(/\\*[\\s\\S]*?\\*/)|($STR)|(@[\\w-]+|[.#]?[\\w-]+(?=[^{};]*\\{))|([\\w-]+(?=\\s*:[^{]*;))|(#[0-9a-fA-F]{3,8}\\b|-?\\b\\d+(?:\\.\\d+)?(?:px|em|rem|%|s|ms|vh|vw|deg)?)"), listOf(C_COMMENTO, C_STRINGA, C_TAG, C_FUNZIONE, C_NUMERO))
private val JSON = Lingua(Regex("(\"(?:\\\\.|[^\"\\\\])*\"(?=\\s*:))|(\"(?:\\\\.|[^\"\\\\])*\")|\\b(true|false|null)\\b|(-?$NUM)"), listOf(C_FUNZIONE, C_STRINGA, C_PAROLA, C_NUMERO))
private val MD = Lingua(Regex("(^#+ .*$)|(`[^`\\n]*`)|(\\*\\*[^*\\n]+\\*\\*)|(^\\s*[-*] )", RegexOption.MULTILINE), listOf(C_FUNZIONE, C_STRINGA, C_TIPO, C_TAG))

private fun lingua(ext: String) = when (ext.lowercase()) {
    "js", "mjs", "ts", "jsx", "tsx" -> JS
    "kt", "kts", "java", "gradle", "dart", "swift", "go", "rs" -> KT
    "c", "cpp", "h", "hpp", "cs" -> C
    "py" -> PY
    "sh", "bash", "yml", "yaml", "toml", "ini" -> SH
    "html", "htm", "xml", "svg", "vue" -> HTML
    "css", "scss" -> CSS
    "json" -> JSON
    "md" -> MD
    else -> null
}

fun colora(t: String, ext: String): AnnotatedString {
    val l = lingua(ext) ?: return AnnotatedString(t)
    // file enormi: niente colori, altrimenti si scrive a scatti
    if (t.length > 60_000) return AnnotatedString(t)
    val b = AnnotatedString.Builder(t)
    for (m in l.re.findAll(t)) {
        val g = (1..l.colori.size).firstOrNull { m.groups[it] != null } ?: continue
        val r = m.groups[g]!!.range
        b.addStyle(SpanStyle(color = l.colori[g - 1], fontStyle = if (l.colori[g - 1] == C_COMMENTO) FontStyle.Italic else null), r.first, r.last + 1)
    }
    return b.toAnnotatedString()
}

/** Colora il testo mentre si scrive; ricorda l'ultimo risultato per non rifare il lavoro a ogni ridisegno. */
class Evidenzia(private val ext: String) : VisualTransformation {
    private var ultimo: String? = null
    private var res: AnnotatedString = AnnotatedString("")
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.text != ultimo) { ultimo = text.text; res = colora(text.text, ext) }
        return TransformedText(res, OffsetMapping.Identity)
    }
}
