package com.ap.pautaa.main.theme
import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// ─────────────────────────────────────────────────────────
//  SHAPE SCALE — os 5 tokens oficiais do Material Design 3
//  (m3.material.io/styles/shape/corner-radius-scale): extraSmall 4dp,
//  small 8dp, medium 12dp, large 16dp, extraLarge 28dp. São os mesmos
//  valores que o M3 já usa por default: declará-los aqui não muda o
//  visual, mas dá um único ponto central para ajustar a "arredondez"
//  da marca no futuro, e documenta que os cantos usados em toda a app
//  (OutlinedTextField, Button, Card, etc.) devem vir de
//  MaterialTheme.shapes.*, nunca de RoundedCornerShape(Ndp) solto.
// ─────────────────────────────────────────────────────────
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

// Cores fixas do modo claro:
// primary       = #4497F7 (azul)
// surface/cards = #FFFFFF (branco — TopBar, StatusBar, BottomNav, Cards)
// background    = #F3F4F6 (cinza claro — container principal)
private val lightScheme = lightColorScheme(
    primary = Color(0xFF4497F7),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E8FF),
    onPrimaryContainer = Color(0xFF003566),
    secondary = Color(0xFF4497F7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E8FF),
    onSecondaryContainer = Color(0xFF003566),
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = Color(0xFFF3F4F6),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFE8EAED),
    onSurfaceVariant = Color(0xFF444749),
    outline = outlineLight,
    outlineVariant = Color(0xFFD0D3D8),
    scrim = scrimLight,
    inverseSurface = Color(0xFF2E3133),
    inverseOnSurface = Color(0xFFF3F4F6),
    inversePrimary = Color(0xFF9DC8FB),
    surfaceDim = Color(0xFFD8D9DC),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFFFFF),
)

// Cores fixas do modo escuro:
// primary       = #4497F7 (azul — igual ao claro)
// surface/cards = #111111 (quase preto — TopBar, StatusBar, BottomNav, Cards)
// background    = #1C1C1E (cinza escuro — container principal)
private val darkScheme = darkColorScheme(
    primary = Color(0xFF4497F7),
    onPrimary = Color(0xFF003566),
    primaryContainer = Color(0xFF004A8F),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFF4497F7),
    onSecondary = Color(0xFF003566),
    secondaryContainer = Color(0xFF004A8F),
    onSecondaryContainer = Color(0xFFD6E8FF),
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = Color(0xFF1C1C1E),
    onBackground = Color(0xFFE5E5E7),
    surface = Color(0xFF111111),
    onSurface = Color(0xFFE5E5E7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAAAAAC),
    outline = outlineDark,
    outlineVariant = Color(0xFF3A3A3C),
    scrim = scrimDark,
    inverseSurface = Color(0xFFE5E5E7),
    inverseOnSurface = Color(0xFF1C1C1E),
    inversePrimary = Color(0xFF4497F7),
    surfaceDim = Color(0xFF111111),
    surfaceBright = Color(0xFF2C2C2E),
    surfaceContainerLowest = Color(0xFF111111),
    surfaceContainerLow = Color(0xFF111111),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF111111),
    surfaceContainerHighest = Color(0xFF111111),
)

private val mediumContrastLightColorScheme = lightColorScheme(
    primary = primaryLightMediumContrast,
    onPrimary = onPrimaryLightMediumContrast,
    primaryContainer = primaryContainerLightMediumContrast,
    onPrimaryContainer = onPrimaryContainerLightMediumContrast,
    secondary = secondaryLightMediumContrast,
    onSecondary = onSecondaryLightMediumContrast,
    secondaryContainer = secondaryContainerLightMediumContrast,
    onSecondaryContainer = onSecondaryContainerLightMediumContrast,
    tertiary = tertiaryLightMediumContrast,
    onTertiary = onTertiaryLightMediumContrast,
    tertiaryContainer = tertiaryContainerLightMediumContrast,
    onTertiaryContainer = onTertiaryContainerLightMediumContrast,
    error = errorLightMediumContrast,
    onError = onErrorLightMediumContrast,
    errorContainer = errorContainerLightMediumContrast,
    onErrorContainer = onErrorContainerLightMediumContrast,
    background = backgroundLightMediumContrast,
    onBackground = onBackgroundLightMediumContrast,
    surface = surfaceLightMediumContrast,
    onSurface = onSurfaceLightMediumContrast,
    surfaceVariant = surfaceVariantLightMediumContrast,
    onSurfaceVariant = onSurfaceVariantLightMediumContrast,
    outline = outlineLightMediumContrast,
    outlineVariant = outlineVariantLightMediumContrast,
    scrim = scrimLightMediumContrast,
    inverseSurface = inverseSurfaceLightMediumContrast,
    inverseOnSurface = inverseOnSurfaceLightMediumContrast,
    inversePrimary = inversePrimaryLightMediumContrast,
    surfaceDim = surfaceDimLightMediumContrast,
    surfaceBright = surfaceBrightLightMediumContrast,
    surfaceContainerLowest = surfaceContainerLowestLightMediumContrast,
    surfaceContainerLow = surfaceContainerLowLightMediumContrast,
    surfaceContainer = surfaceContainerLightMediumContrast,
    surfaceContainerHigh = surfaceContainerHighLightMediumContrast,
    surfaceContainerHighest = surfaceContainerHighestLightMediumContrast,
)

private val highContrastLightColorScheme = lightColorScheme(
    primary = primaryLightHighContrast,
    onPrimary = onPrimaryLightHighContrast,
    primaryContainer = primaryContainerLightHighContrast,
    onPrimaryContainer = onPrimaryContainerLightHighContrast,
    secondary = secondaryLightHighContrast,
    onSecondary = onSecondaryLightHighContrast,
    secondaryContainer = secondaryContainerLightHighContrast,
    onSecondaryContainer = onSecondaryContainerLightHighContrast,
    tertiary = tertiaryLightHighContrast,
    onTertiary = onTertiaryLightHighContrast,
    tertiaryContainer = tertiaryContainerLightHighContrast,
    onTertiaryContainer = onTertiaryContainerLightHighContrast,
    error = errorLightHighContrast,
    onError = onErrorLightHighContrast,
    errorContainer = errorContainerLightHighContrast,
    onErrorContainer = onErrorContainerLightHighContrast,
    background = backgroundLightHighContrast,
    onBackground = onBackgroundLightHighContrast,
    surface = surfaceLightHighContrast,
    onSurface = onSurfaceLightHighContrast,
    surfaceVariant = surfaceVariantLightHighContrast,
    onSurfaceVariant = onSurfaceVariantLightHighContrast,
    outline = outlineLightHighContrast,
    outlineVariant = outlineVariantLightHighContrast,
    scrim = scrimLightHighContrast,
    inverseSurface = inverseSurfaceLightHighContrast,
    inverseOnSurface = inverseOnSurfaceLightHighContrast,
    inversePrimary = inversePrimaryLightHighContrast,
    surfaceDim = surfaceDimLightHighContrast,
    surfaceBright = surfaceBrightLightHighContrast,
    surfaceContainerLowest = surfaceContainerLowestLightHighContrast,
    surfaceContainerLow = surfaceContainerLowLightHighContrast,
    surfaceContainer = surfaceContainerLightHighContrast,
    surfaceContainerHigh = surfaceContainerHighLightHighContrast,
    surfaceContainerHighest = surfaceContainerHighestLightHighContrast,
)

private val mediumContrastDarkColorScheme = darkColorScheme(
    primary = primaryDarkMediumContrast,
    onPrimary = onPrimaryDarkMediumContrast,
    primaryContainer = primaryContainerDarkMediumContrast,
    onPrimaryContainer = onPrimaryContainerDarkMediumContrast,
    secondary = secondaryDarkMediumContrast,
    onSecondary = onSecondaryDarkMediumContrast,
    secondaryContainer = secondaryContainerDarkMediumContrast,
    onSecondaryContainer = onSecondaryContainerDarkMediumContrast,
    tertiary = tertiaryDarkMediumContrast,
    onTertiary = onTertiaryDarkMediumContrast,
    tertiaryContainer = tertiaryContainerDarkMediumContrast,
    onTertiaryContainer = onTertiaryContainerDarkMediumContrast,
    error = errorDarkMediumContrast,
    onError = onErrorDarkMediumContrast,
    errorContainer = errorContainerDarkMediumContrast,
    onErrorContainer = onErrorContainerDarkMediumContrast,
    background = backgroundDarkMediumContrast,
    onBackground = onBackgroundDarkMediumContrast,
    surface = surfaceDarkMediumContrast,
    onSurface = onSurfaceDarkMediumContrast,
    surfaceVariant = surfaceVariantDarkMediumContrast,
    onSurfaceVariant = onSurfaceVariantDarkMediumContrast,
    outline = outlineDarkMediumContrast,
    outlineVariant = outlineVariantDarkMediumContrast,
    scrim = scrimDarkMediumContrast,
    inverseSurface = inverseSurfaceDarkMediumContrast,
    inverseOnSurface = inverseOnSurfaceDarkMediumContrast,
    inversePrimary = inversePrimaryDarkMediumContrast,
    surfaceDim = surfaceDimDarkMediumContrast,
    surfaceBright = surfaceBrightDarkMediumContrast,
    surfaceContainerLowest = surfaceContainerLowestDarkMediumContrast,
    surfaceContainerLow = surfaceContainerLowDarkMediumContrast,
    surfaceContainer = surfaceContainerDarkMediumContrast,
    surfaceContainerHigh = surfaceContainerHighDarkMediumContrast,
    surfaceContainerHighest = surfaceContainerHighestDarkMediumContrast,
)

private val highContrastDarkColorScheme = darkColorScheme(
    primary = primaryDarkHighContrast,
    onPrimary = onPrimaryDarkHighContrast,
    primaryContainer = primaryContainerDarkHighContrast,
    onPrimaryContainer = onPrimaryContainerDarkHighContrast,
    secondary = secondaryDarkHighContrast,
    onSecondary = onSecondaryDarkHighContrast,
    secondaryContainer = secondaryContainerDarkHighContrast,
    onSecondaryContainer = onSecondaryContainerDarkHighContrast,
    tertiary = tertiaryDarkHighContrast,
    onTertiary = onTertiaryDarkHighContrast,
    tertiaryContainer = tertiaryContainerDarkHighContrast,
    onTertiaryContainer = onTertiaryContainerDarkHighContrast,
    error = errorDarkHighContrast,
    onError = onErrorDarkHighContrast,
    errorContainer = errorContainerDarkHighContrast,
    onErrorContainer = onErrorContainerDarkHighContrast,
    background = backgroundDarkHighContrast,
    onBackground = onBackgroundDarkHighContrast,
    surface = surfaceDarkHighContrast,
    onSurface = onSurfaceDarkHighContrast,
    surfaceVariant = surfaceVariantDarkHighContrast,
    onSurfaceVariant = onSurfaceVariantDarkHighContrast,
    outline = outlineDarkHighContrast,
    outlineVariant = outlineVariantDarkHighContrast,
    scrim = scrimDarkHighContrast,
    inverseSurface = inverseSurfaceDarkHighContrast,
    inverseOnSurface = inverseOnSurfaceDarkHighContrast,
    inversePrimary = inversePrimaryDarkHighContrast,
    surfaceDim = surfaceDimDarkHighContrast,
    surfaceBright = surfaceBrightDarkHighContrast,
    surfaceContainerLowest = surfaceContainerLowestDarkHighContrast,
    surfaceContainerLow = surfaceContainerLowDarkHighContrast,
    surfaceContainer = surfaceContainerDarkHighContrast,
    surfaceContainerHigh = surfaceContainerHighDarkHighContrast,
    surfaceContainerHighest = surfaceContainerHighestDarkHighContrast,
)

@Immutable
data class ColorFamily(
    val color: Color,
    val onColor: Color,
    val colorContainer: Color,
    val onColorContainer: Color
)

val unspecified_scheme = ColorFamily(
    Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.Unspecified
)

// ─────────────────────────────────────────────────────────
//  COR DE TEMA DINÂMICA — deriva primary/secondary (+containers)
//  a partir da cor escolhida na pílula do Perfil, sem precisar de
//  gerar uma paleta tonal completa (Material Color Utilities).
// ─────────────────────────────────────────────────────────

/** Mistura linear entre duas cores; fator 0 = origem, 1 = destino. */
private fun misturar(origem: Color, destino: Color, fator: Float): Color {
    val f = fator.coerceIn(0f, 1f)
    return Color(
        red = origem.red + (destino.red - origem.red) * f,
        green = origem.green + (destino.green - origem.green) * f,
        blue = origem.blue + (destino.blue - origem.blue) * f,
        alpha = 1f
    )
}

/** Preto ou branco — o que der melhor contraste sobre a cor recebida. */
private fun corDeConteudoSobre(cor: Color): Color {
    val luminancia = 0.299f * cor.red + 0.587f * cor.green + 0.114f * cor.blue
    return if (luminancia > 0.55f) Color(0xFF1A1111) else Color.White
}

/**
 * Aplica a cor escolhida pelo utilizador ao esquema base (claro ou escuro),
 * substituindo primary/secondary e os respetivos "on"/container, e ainda
 * tingindo levemente as superfícies (background, surface, surfaceContainer*)
 * — é isto que faz a pílula do Perfil trocar o tema da app inteira (fundo
 * das telas, cards, barras, botões, tabs, indicadores selecionados, etc.),
 * em vez de só pintar a própria pílula.
 *
 * As superfícies usam um fator de mistura bem baixo (tingimento sutil, no
 * espírito do Material You) para não comprometer o contraste do texto que
 * fica por cima — só primary/secondary usam a cor "pura".
 */
private fun aplicarCorDeTema(base: ColorScheme, accentColor: Color, darkTheme: Boolean): ColorScheme {
    val onAccent = corDeConteudoSobre(accentColor)
    val container = if (darkTheme) misturar(accentColor, Color.Black, 0.55f) else misturar(accentColor, Color.White, 0.78f)
    val onContainer = if (darkTheme) misturar(accentColor, Color.White, 0.85f) else misturar(accentColor, Color.Black, 0.45f)
    val inverso = if (darkTheme) misturar(accentColor, Color.Black, 0.25f) else misturar(accentColor, Color.White, 0.25f)

    // Tingimento sutil das superfícies: cada nível fica ligeiramente mais
    // saturado que o anterior, preservando a hierarquia visual existente
    // (background < surface < surfaceContainerLow < ... < surfaceContainerHighest).
    fun tingir(cor: Color, fator: Float): Color =
        if (darkTheme) misturar(cor, accentColor, fator * 0.6f) else misturar(cor, accentColor, fator)

    return base.copy(
        primary = accentColor,
        onPrimary = onAccent,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = accentColor,
        onSecondary = onAccent,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        inversePrimary = inverso,
        background = tingir(base.background, 0.035f),
        surface = tingir(base.surface, 0.035f),
        surfaceContainerLowest = tingir(base.surfaceContainerLowest, 0.03f),
        surfaceContainerLow = tingir(base.surfaceContainerLow, 0.05f),
        surfaceContainer = tingir(base.surfaceContainer, 0.06f),
        surfaceContainerHigh = tingir(base.surfaceContainerHigh, 0.07f),
        surfaceContainerHighest = tingir(base.surfaceContainerHighest, 0.09f)
    )
}

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    // Cor escolhida na pílula do Perfil (main/ui/perfil/PerfilScreen.kt).
    // Quando não nula, sobrepõe-se ao esquema base/dinâmico abaixo.
    accentColor: Color? = null,
    content: @Composable() () -> Unit
) {
    var colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> darkScheme
        else -> lightScheme
    }

    if (accentColor != null) {
        colorScheme = aplicarCorDeTema(colorScheme, accentColor, darkTheme)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}