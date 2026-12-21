package com.massi.codiceai.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Palette scura moderna di Codice AI. */
object Colori {
    val Sfondo = Color(0xFF0B0F17)
    val Superficie = Color(0xFF111827)
    val SuperficieAlta = Color(0xFF1B2436)
    val Bordo = Color(0xFF26314A)
    val Testo = Color(0xFFE5EDF7)
    val TestoDebole = Color(0xFF94A3B8)
    val Primario = Color(0xFF38BDF8)      // azzurro
    val Secondario = Color(0xFFA78BFA)    // viola
    val Accento = Color(0xFF34D399)       // verde
    val Errore = Color(0xFFF87171)
    val EditorSfondo = Color(0xFF0D1420)
}

private val SchemaScuro = darkColorScheme(
    primary = Colori.Primario,
    onPrimary = Color(0xFF06202E),
    secondary = Colori.Secondario,
    onSecondary = Color(0xFF1E1433),
    tertiary = Colori.Accento,
    onTertiary = Color(0xFF052E1F),
    background = Colori.Sfondo,
    onBackground = Colori.Testo,
    surface = Colori.Superficie,
    onSurface = Colori.Testo,
    surfaceVariant = Colori.SuperficieAlta,
    onSurfaceVariant = Colori.TestoDebole,
    outline = Colori.Bordo,
    error = Colori.Errore,
    onError = Color(0xFF330A0A)
)

private val Tipografia = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    )
)

/**
 * Tema dell'app: sempre scuro, come richiesto, indipendente dal tema di sistema.
 */
@Composable
fun TemaCodiceAI(contenuto: @Composable () -> Unit) {
    // isSystemInDarkTheme viene letto solo per coerenza futura: il tema resta scuro.
    @Suppress("UNUSED_EXPRESSION")
    isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = SchemaScuro,
        typography = Tipografia,
        content = contenuto
    )
}
