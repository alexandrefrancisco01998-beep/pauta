package com.ap.pautaa.configuracoes

import androidx.appcompat.app.AppCompatDelegate

/**
 * Aplica o tema (system/light/dark) via AppCompatDelegate.setDefaultNightMode.
 *
 * Isto já reconfigura toda a app (Activities e ComposeViews) sem precisar de
 * requireActivity().recreate() — é essa chamada de recreate() no
 * ConfiguracoesFragment original que causava o "piscar" ao trocar de tema:
 * ela destrói e reconstrói a Activity inteira, incluindo o ecrã de
 * Configurações que o utilizador está a ver.
 *
 * Com Compose, isSystemInDarkTheme() e os recursos @color/@drawable
 * (values-night) já recompõem automaticamente quando o modo nocturno muda —
 * não há necessidade de recriar nada manualmente.
 */
object ThemeController {
    fun applyTheme(mode: String) {
        val nightMode = when (mode) {
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }
}
