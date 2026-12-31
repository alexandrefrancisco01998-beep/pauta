package com.ap.pautaa.main.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ap.pautaa.main.ui.perfil.CoresTemaPerfil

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

private val lightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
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

private fun gerarCorSecundaria(accent: Color, darkTheme: Boolean): Color {
    return if (darkTheme) misturar(accent, Color(0xFF38BDF8), 0.35f) else misturar(accent, Color(0xFF0284C7), 0.35f)
}

private fun gerarCorTerciaria(accent: Color, darkTheme: Boolean): Color {
    return if (darkTheme) misturar(accent, Color(0xFFF43F5E), 0.35f) else misturar(accent, Color(0xFFE11D48), 0.35f)
}

/**
 * Aplica a cor escolhida pelo utilizador ao esquema base (claro ou escuro),
 * gerando variedades ricas e com personalidade própria para primary, secondary e
 * tertiary (com os respetivos containers) a partir da cor de destaque do perfil,
 * garantindo que nenhum papel de cor sobrescreve o outro.
 */
/**
 * Organização Harmônica da Regra de 3 Cores (60-30-10):
 *
 * 1. 60% - Fundo Neutro Base (background): Canvas amplo, limpo e descansado.
 * 2. 30% - Estrutura Neutra Secundária (surface, surfaceContainer, outline):
 *    Cartões, barras, divisórias e bottom sheets com hierarquia de elevação clara.
 * 3. 10% - Destaque de Ação Primário (primary, primaryContainer):
 *    Cor selecionada no Perfil aplicada estrategicamente em botões, ícones ativos,
 *    seleções e indicadores de progresso.
 */
private fun aplicarCorDeTema(base: ColorScheme, accentColor: Color, darkTheme: Boolean): ColorScheme {
    val rgb = accentColor.toArgb() and 0xFFFFFF
    val ehCor2 = rgb == 0x8F4A50
    val ehCor7 = rgb == 0x1CB0F6
    val ehCor8 = rgb == 0x1DAA61

    if (ehCor7) {
        if (darkTheme) {
            val bg = Color(0xFF131F22)
            val borders = Color(0xFF37464F)
            val buttonColor = accentColor

            return base.copy(
                primary = buttonColor,
                onPrimary = Color.White,
                primaryContainer = buttonColor,
                onPrimaryContainer = Color.White,
                secondary = buttonColor,
                onSecondary = Color.White,
                tertiary = buttonColor,
                onTertiary = Color.White,
                background = bg,
                onBackground = Color(0xFFF0F4F8),
                surface = bg,
                onSurface = Color(0xFFF0F4F8),
                surfaceVariant = bg,
                onSurfaceVariant = Color(0xFF94A3B8),
                surfaceContainerLowest = bg,
                surfaceContainerLow = bg,
                surfaceContainer = bg,
                surfaceContainerHigh = bg,
                surfaceContainerHighest = bg,
                outline = borders,
                outlineVariant = borders
            )
        } else {
            val bg = Color(0xFFFFFFFD)
            val borders = Color(0xFFE5E5E5)
            val buttonColor = accentColor

            return base.copy(
                primary = buttonColor,
                onPrimary = Color.White,
                primaryContainer = buttonColor,
                onPrimaryContainer = Color.White,
                secondary = buttonColor,
                onSecondary = Color.White,
                tertiary = buttonColor,
                onTertiary = Color.White,
                background = bg,
                onBackground = Color(0xFF0F172A),
                surface = bg,
                onSurface = Color(0xFF0F172A),
                surfaceVariant = bg,
                onSurfaceVariant = Color(0xFF475569),
                surfaceContainerLowest = bg,
                surfaceContainerLow = bg,
                surfaceContainer = bg,
                surfaceContainerHigh = bg,
                surfaceContainerHighest = bg,
                outline = borders,
                outlineVariant = borders
            )
        }
    }

    if (ehCor8) {
        if (darkTheme) {
            val bg = Color(0xFF0A1014)
            val borders = Color(0xFF37464F)
            val buttonColor = accentColor

            return base.copy(
                primary = buttonColor,
                onPrimary = Color.White,
                primaryContainer = buttonColor,
                onPrimaryContainer = Color.White,
                secondary = buttonColor,
                onSecondary = Color.White,
                tertiary = buttonColor,
                onTertiary = Color.White,
                background = bg,
                onBackground = Color(0xFFF0F4F8),
                surface = bg,
                onSurface = Color(0xFFF0F4F8),
                surfaceVariant = bg,
                onSurfaceVariant = Color(0xFF94A3B8),
                surfaceContainerLowest = bg,
                surfaceContainerLow = bg,
                surfaceContainer = bg,
                surfaceContainerHigh = bg,
                surfaceContainerHighest = bg,
                outline = borders,
                outlineVariant = borders
            )
        } else {
            val bg = Color(0xFFFFFFFF)
            val borders = Color(0xFFCFD1D3)
            val buttonColor = accentColor

            return base.copy(
                primary = buttonColor,
                onPrimary = Color.White,
                primaryContainer = buttonColor,
                onPrimaryContainer = Color.White,
                secondary = buttonColor,
                onSecondary = Color.White,
                tertiary = buttonColor,
                onTertiary = Color.White,
                background = bg,
                onBackground = Color(0xFF0F172A),
                surface = bg,
                onSurface = Color(0xFF0F172A),
                surfaceVariant = bg,
                onSurfaceVariant = Color(0xFF475569),
                surfaceContainerLowest = bg,
                surfaceContainerLow = bg,
                surfaceContainer = bg,
                surfaceContainerHigh = bg,
                surfaceContainerHighest = bg,
                outline = borders,
                outlineVariant = borders
            )
        }
    }

    if (ehCor2) {
        if (darkTheme) {
            val bg = Color(0xFF1C1011)
            val cards = Color(0xFF291C1D)
            val topBarGroup = Color(0xFF241819)
            val borders = Color(0xFF38383A)
            val tabsSwitch = Color(0xFF4497F7)

            return base.copy(
                primary = accentColor,
                onPrimary = Color.White,
                primaryContainer = Color(0xFF3D2325),
                onPrimaryContainer = Color(0xFFFFDADA),
                secondary = tabsSwitch,
                onSecondary = Color.White,
                tertiary = tabsSwitch,
                onTertiary = Color.White,
                background = bg,
                onBackground = Color(0xFFF0DEDE),
                surface = bg,
                onSurface = Color(0xFFF0DEDE),
                surfaceVariant = topBarGroup,
                onSurfaceVariant = Color(0xFFD7C1C2),
                surfaceContainerLowest = Color(0xFF140C0C),
                surfaceContainerLow = cards,
                surfaceContainer = cards,
                surfaceContainerHigh = cards,
                surfaceContainerHighest = topBarGroup,
                outline = borders,
                outlineVariant = borders
            )
        } else {
            val bg = Color(0xFFFFF8F7)
            val cards = Color(0xFFFFE9E9)
            val topBarGroup = Color(0xFFFAE3E4)
            val borders = Color(0xFFC7C7C7)
            val tabsSwitch = Color(0xFF4497F7)

            return base.copy(
                primary = accentColor,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDADA),
                onPrimaryContainer = Color(0xFF723338),
                secondary = tabsSwitch,
                onSecondary = Color.White,
                tertiary = tabsSwitch,
                onTertiary = Color.White,
                background = bg,
                onBackground = Color(0xFF22191A),
                surface = bg,
                onSurface = Color(0xFF22191A),
                surfaceVariant = topBarGroup,
                onSurfaceVariant = Color(0xFF524343),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = cards,
                surfaceContainer = cards,
                surfaceContainerHigh = cards,
                surfaceContainerHighest = topBarGroup,
                outline = borders,
                outlineVariant = borders
            )
        }
    }

    // Paleta Geral (Cores 1, 3, 4, 5, 6, etc.)
    if (darkTheme) {
        val bg = Color(0xFF1C1C1E)
        val cards = Color(0xFF111111)
        val borders = Color(0xFF38383A)
        val tabsSwitch = Color(0xFF4497F7)
        val buttonsYellow = Color(0xFFFDE047)

        val primaryCont = misturar(accentColor, Color.Black, 0.60f)
        val onPrimaryCont = misturar(accentColor, Color.White, 0.90f)

        return base.copy(
            primary = accentColor,
            onPrimary = corDeConteudoSobre(accentColor),
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondary = tabsSwitch,
            onSecondary = Color.White,
            tertiary = buttonsYellow,
            onTertiary = Color.Black,
            background = bg,
            onBackground = Color(0xFFE6E6E8),
            surface = bg,
            onSurface = Color(0xFFE6E6E8),
            surfaceVariant = cards,
            onSurfaceVariant = Color(0xFFA1A1AA),
            surfaceContainerLowest = Color(0xFF0A0A0B),
            surfaceContainerLow = cards,
            surfaceContainer = cards,
            surfaceContainerHigh = cards,
            surfaceContainerHighest = cards,
            outline = borders,
            outlineVariant = borders
        )
    } else {
        val bg = Color(0xFFF3F4F6)
        val cards = Color(0xFFFFFFFF)
        val borders = Color(0xFFC7C7C7)
        val tabsSwitch = Color(0xFF4497F7)
        val buttonsYellow = Color(0xFFFDE047)

        val primaryCont = misturar(accentColor, Color.White, 0.85f)
        val onPrimaryCont = misturar(accentColor, Color.Black, 0.70f)

        return base.copy(
            primary = accentColor,
            onPrimary = corDeConteudoSobre(accentColor),
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondary = tabsSwitch,
            onSecondary = Color.White,
            tertiary = buttonsYellow,
            onTertiary = Color.Black,
            background = bg,
            onBackground = Color(0xFF18181B),
            surface = cards,
            onSurface = Color(0xFF18181B),
            surfaceVariant = bg,
            onSurfaceVariant = Color(0xFF52525B),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = cards,
            surfaceContainer = cards,
            surfaceContainerHigh = cards,
            surfaceContainerHighest = cards,
            outline = borders,
            outlineVariant = borders
        )
    }
}

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    // Cor escolhida na pílula do Perfil (main/ui/perfil/PerfilScreen.kt).
    // Quando não nula, sobrepõe-se ao esquema base/dinâmico abaixo.
    accentColor: Color? = null,
    content: @Composable () -> Unit
) {
    var colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> darkScheme
        else -> lightScheme
    }

    val corEfetiva = accentColor ?: CoresTemaPerfil[1]
    colorScheme = aplicarCorDeTema(colorScheme, corEfetiva, darkTheme)

    // Controle dinâmico das barras do sistema
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                // Se NÃO for tema escuro, os ícones devem ser PRETOS (!darkTheme = true)
                // Se FOR tema escuro, os ícones devem ser BRANCOS (!darkTheme = false)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
                window.navigationBarColor = colorScheme.surfaceContainerHigh.toArgb()
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}