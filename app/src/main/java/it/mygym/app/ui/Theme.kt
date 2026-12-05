@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package it.mygym.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import it.mygym.app.R

/** Tema scelto nel Profilo. */
enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Chiaro"), DARK("Scuro") }

/** Colori del brand oltre allo schema Material: lime per azioni e serie fatte, arancione per il recupero. */
@Immutable
data class BrandColors(
    val dark: Boolean,
    /** Riempimento dei pulsanti principali e delle serie completate. */
    val accent: Color,
    val onAccent: Color,
    /** Testo e icone in colore accento, leggibili sullo sfondo. */
    val accentText: Color,
    val accentSoft: Color,
    val rest: Color,
    val onRest: Color,
    val restSoft: Color,
    val restText: Color,
    val info: Color,
    val infoSoft: Color,
    val infoText: Color,
    val card: Color,
    val cardHigh: Color,
    val field: Color,
    val outline: Color,
    val muted: Color,
    val danger: Color,
)

private val DarkBrand = BrandColors(
    dark = true,
    accent = Color(0xFFD4FF3A), onAccent = Color(0xFF0E0F12), accentText = Color(0xFFD4FF3A), accentSoft = Color(0x24D4FF3A),
    rest = Color(0xFFFF9F5A), onRest = Color(0xFF1A0F06), restSoft = Color(0x29FF9F5A), restText = Color(0xFFFFB27D),
    info = Color(0xFF8AB4FF), infoSoft = Color(0x298AB4FF), infoText = Color(0xFFA9C7FF),
    card = Color(0xFF181A1F), cardHigh = Color(0xFF22252B), field = Color(0xFF0E0F12), outline = Color(0xFF2A2D34),
    muted = Color(0xFF9BA1AC), danger = Color(0xFFFF8A80),
)

private val LightBrand = BrandColors(
    dark = false,
    accent = Color(0xFFC8F23A), onAccent = Color(0xFF111309), accentText = Color(0xFF4A6300), accentSoft = Color(0x33A5CC1F),
    rest = Color(0xFFFF9F5A), onRest = Color(0xFF1A0F06), restSoft = Color(0x33FF9F5A), restText = Color(0xFFA64B0C),
    info = Color(0xFF3B6FD8), infoSoft = Color(0x223B6FD8), infoText = Color(0xFF2C5BBF),
    card = Color(0xFFFFFFFF), cardHigh = Color(0xFFEEF0EA), field = Color(0xFFF4F5F1), outline = Color(0xFFE1E4DC),
    muted = Color(0xFF5B616B), danger = Color(0xFFC62828),
)

val LocalBrand = staticCompositionLocalOf { DarkBrand }

/** Accesso breve ai colori del brand: `Brand.colors.accent`. */
object Brand {
    val colors: BrandColors @Composable get() = LocalBrand.current
}

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFD4FF3A), onPrimary = Color(0xFF0E0F12),
    primaryContainer = Color(0xFF2B3311), onPrimaryContainer = Color(0xFFD4FF3A),
    secondary = Color(0xFFFF9F5A), onSecondary = Color(0xFF1A0F06),
    secondaryContainer = Color(0xFF22252B), onSecondaryContainer = Color(0xFFF2F3F5),
    tertiary = Color(0xFF8AB4FF),
    background = Color(0xFF0E0F12), onBackground = Color(0xFFF2F3F5),
    surface = Color(0xFF0E0F12), onSurface = Color(0xFFF2F3F5),
    surfaceVariant = Color(0xFF22252B), onSurfaceVariant = Color(0xFF9BA1AC),
    surfaceContainerLowest = Color(0xFF0B0C0E), surfaceContainerLow = Color(0xFF15171B),
    surfaceContainer = Color(0xFF181A1F), surfaceContainerHigh = Color(0xFF1D2025), surfaceContainerHighest = Color(0xFF22252B),
    outline = Color(0xFF4A4F59), outlineVariant = Color(0xFF2A2D34),
    error = Color(0xFFFF8A80), onError = Color(0xFF2B0A08),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF4A6300), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDF5A0), onPrimaryContainer = Color(0xFF1B2600),
    secondary = Color(0xFFA64B0C), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEF0EA), onSecondaryContainer = Color(0xFF121316),
    tertiary = Color(0xFF3B6FD8),
    background = Color(0xFFF6F7F3), onBackground = Color(0xFF121316),
    surface = Color(0xFFF6F7F3), onSurface = Color(0xFF121316),
    surfaceVariant = Color(0xFFEEF0EA), onSurfaceVariant = Color(0xFF5B616B),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBFBF9),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFF1F2EE), surfaceContainerHighest = Color(0xFFEEF0EA),
    outline = Color(0xFFB9BDB3), outlineVariant = Color(0xFFE1E4DC),
    error = Color(0xFFC62828),
)

private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private fun grotesk(w: Int) = Font(R.font.space_grotesk, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))
val Grotesk = FontFamily(grotesk(500), grotesk(600), grotesk(700))

private val AppTypography = Typography().let { t ->
    fun TextStyle.body() = copy(fontFamily = Inter)
    fun TextStyle.display() = copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
    t.copy(
        displayLarge = t.displayLarge.display(), displayMedium = t.displayMedium.display(), displaySmall = t.displaySmall.display(),
        headlineLarge = t.headlineLarge.display(), headlineMedium = t.headlineMedium.display(), headlineSmall = t.headlineSmall.display(),
        titleLarge = t.titleLarge.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.body(), bodyMedium = t.bodyMedium.body(), bodySmall = t.bodySmall.body(),
        labelLarge = t.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        labelSmall = t.labelSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
    )
}

/** true se l'app sta usando il tema scuro (anche quando è forzato dal Profilo). */
val LocalDarkTheme = staticCompositionLocalOf { true }

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MyGymTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = mode.isDark()
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalBrand provides if (dark) DarkBrand else LightBrand) {
        val scheme = if (dark) DarkScheme else LightScheme
        MaterialTheme(colorScheme = scheme, typography = AppTypography) {
            // Colore di testo predefinito = quello del tema (senza Surface sarebbe nero anche in modalità scura).
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
