package com.ap.pautaa.main.ui.configuracoes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.ap.pautaa.main.theme.AppSettings
import com.ap.pautaa.main.theme.AppTheme

/**
 * Ecrã de Configurações — 100% Compose.
 * Orquestra os componentes definidos em ConfiguracoesComponents.kt.
 */
@Composable
fun ConfiguracoesScreen(
    onBack: () -> Unit = {},
    onOpenPublicProfile: () -> Unit = {},
    onOpenContactInfo: () -> Unit = {},
    onOpenPersonalData: () -> Unit = {},
    onOpenSchoolWork: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
) {
    val context = LocalContext.current
    var currentLang by remember { mutableStateOf(AppSettings.idiomaAtual()) }
    val currentTheme = AppSettings.temaModo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        LanguageToggleCard(
            currentLang = currentLang,
            onLangSelected = { lang ->
                if (lang != currentLang) {
                    currentLang = lang
                    // Apenas atualiza via AppCompatDelegate sem recriar manualmente a Activity
                    AppSettings.definirIdioma(lang)
                }
            }
        )

        ThemeToggleCard(
            currentTheme = currentTheme,
            onThemeSelected = { modo -> AppSettings.definirTema(context, modo) }
        )

        MenuItemCard(
            title = stringResource(R.string.public_profile),
            subtitle = stringResource(R.string.public_profile_subtitle),
            onClick = onOpenPublicProfile
        )
        MenuItemCard(
            title = stringResource(R.string.contact_information),
            subtitle = stringResource(R.string.contact_information_subtitle),
            onClick = onOpenContactInfo
        )
        MenuItemCard(
            title = stringResource(R.string.personal_data),
            subtitle = stringResource(R.string.personal_data_subtitle),
            onClick = onOpenPersonalData
        )
        MenuItemCard(
            title = stringResource(R.string.school_work),
            subtitle = stringResource(R.string.school_work_subtitle),
            onClick = onOpenSchoolWork
        )
        MenuItemCard(
            title = stringResource(R.string.account),
            subtitle = stringResource(R.string.account_subtitle),
            onClick = onOpenAccount
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ConfiguracoesScreenPreview() {
    AppTheme {
        ConfiguracoesScreen()
    }
}