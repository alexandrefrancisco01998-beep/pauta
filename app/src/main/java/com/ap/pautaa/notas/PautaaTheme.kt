package com.ap.pautaa.notas

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.ap.pautaa.R
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

@Composable
fun PautaaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val uiMode = LocalConfiguration.current.uiMode
    val colorScheme = remember(context, uiMode) { colorSchemeFromXmlTheme(context) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        val modoEscuro = (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = ContextCompat.getColor(context, R.color.statusbar)
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !modoEscuro
        }
    }

    MaterialTheme(colorScheme = colorScheme, typography = MaterialTheme.typography, content = content)
}

private fun colorSchemeFromXmlTheme(context: Context): ColorScheme {
    val modoEscuro = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val base = if (modoEscuro) darkColorScheme() else lightColorScheme()

    fun attr(attrRes: Int, fallback: Color): Color = try {
        Color(MaterialColors.getColor(context, attrRes, "PautaaTheme"))
    } catch (e: Exception) {
        fallback
    }

    return base.copy(
        primary = attr(androidx.appcompat.R.attr.colorPrimary, base.primary),
        onPrimary = attr(MaterialR.attr.colorOnPrimary, base.onPrimary),
        primaryContainer = attr(MaterialR.attr.colorPrimaryContainer, base.primaryContainer),
        onPrimaryContainer = attr(MaterialR.attr.colorOnPrimaryContainer, base.onPrimaryContainer),
        secondary = attr(MaterialR.attr.colorSecondaryContainer, base.secondary),
        onSecondary = attr(MaterialR.attr.colorOnSecondary, base.onSecondary),
        secondaryContainer = attr(MaterialR.attr.colorSecondaryContainer, base.secondaryContainer),
        onSecondaryContainer = attr(MaterialR.attr.colorOnSecondaryContainer, base.onSecondaryContainer),
        tertiary = attr(MaterialR.attr.colorTertiary, base.tertiary),
        onTertiary = attr(MaterialR.attr.colorOnTertiary, base.onTertiary),
        tertiaryContainer = attr(MaterialR.attr.colorTertiaryContainer, base.tertiaryContainer),
        onTertiaryContainer = attr(MaterialR.attr.colorOnTertiaryContainer, base.onTertiaryContainer),
        error = attr(androidx.appcompat.R.attr.colorError, base.error),
        onError = attr(MaterialR.attr.colorOnError, base.onError),
        errorContainer = attr(MaterialR.attr.colorErrorContainer, base.errorContainer),
        onErrorContainer = attr(MaterialR.attr.colorOnErrorContainer, base.onErrorContainer),
        background = attr(android.R.attr.colorBackground, base.background),
        onBackground = attr(MaterialR.attr.colorOnBackground, base.onBackground),
        surface = attr(MaterialR.attr.colorSurface, base.surface),
        onSurface = attr(MaterialR.attr.colorOnSurface, base.onSurface),
        outline = attr(MaterialR.attr.colorOutline, base.outline),
        outlineVariant = attr(MaterialR.attr.colorOutlineVariant, base.outlineVariant)
    )
}
