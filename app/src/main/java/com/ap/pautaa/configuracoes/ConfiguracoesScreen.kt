package com.ap.pautaa.configuracoes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ripple
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R

/**
 * Ecrã de Configurações em Compose.
 *
 * Mesma lógica e mesmos recursos (@string, @drawable de ícone, @color) do
 * fragment_configuracoes.xml original.
 *
 * IMPORTANTE sobre os backgrounds dos cards: bg_card_dark_clickable.xml é um
 * <ripple> envolvendo um <shape> (retângulo com stroke e corners), e
 * bg_toggle_selected.xml é um <shape> simples. Nenhum dos dois é suportado
 * por painterResource() — essa API só carrega VectorDrawable e imagens
 * rasterizadas (PNG/JPG/WEBP); drawables <shape>/<ripple>/<selector> causam
 * IllegalArgumentException em runtime. Por isso são recriados aqui com
 * Modifier.clip + background + border (o shape) e clickable com
 * ripple() (o ripple), replicando exatamente os mesmos valores dos
 * XMLs originais: cantos de 12dp, stroke de 1dp em color_divider, ripple
 * tingido de color_primary.
 *
 * Ver ConfiguracoesFragment.kt para a config do ComposeView que evita
 * o "piscar" ao abrir o ecrã.
 */
@Composable
fun ConfiguracoesScreen(
    onBack: () -> Unit,
    onOpenPublicProfile: () -> Unit,
    onOpenContactInfo: () -> Unit,
    onOpenPersonalData: () -> Unit,
    onOpenSchoolWork: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    val context = LocalContext.current

    var currentLang by remember { mutableStateOf(AppSettings.getLanguage(context)) }
    var currentTheme by remember { mutableStateOf(AppSettings.getThemeMode(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.color_background))
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Header(onBack = onBack)

        LanguageToggleCard(
            currentLang = currentLang,
            onLangSelected = { lang ->
                if (lang != currentLang) {
                    AppSettings.saveLanguage(context, lang)
                    currentLang = lang
                }
            }
        )

        ThemeToggleCard(
            currentTheme = currentTheme,
            onThemeSelected = { mode ->
                if (mode != currentTheme) {
                    AppSettings.saveThemeMode(context, mode)
                    currentTheme = mode
                    ThemeController.applyTheme(mode)
                }
            }
        )

        MenuItemCard(R.string.public_profile, R.string.public_profile_subtitle, onOpenPublicProfile)
        MenuItemCard(R.string.contact_information, R.string.contact_information_subtitle, onOpenContactInfo)
        MenuItemCard(R.string.personal_data, R.string.personal_data_subtitle, onOpenPersonalData)
        MenuItemCard(R.string.school_work, R.string.school_work_subtitle, onOpenSchoolWork)
        MenuItemCard(R.string.account, R.string.account_subtitle, onOpenAccount)
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(colorResource(R.color.color_surface))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.back),
                tint = colorResource(R.color.color_text)
            )
        }

        Text(
            text = stringResource(R.string.settings),
            color = colorResource(R.color.color_text),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Recria bg_card_dark_clickable.xml: shape de cantos 12dp, fundo
 * color_surface, stroke 1dp color_divider.
 */
@Composable
private fun cardBackgroundModifier(): Modifier = Modifier
    .clip(RoundedCornerShape(12.dp))
    .background(colorResource(R.color.color_surface))
    .border(1.dp, colorResource(R.color.color_divider), RoundedCornerShape(12.dp))

/** Card com o mesmo background/padding usados nos toggles de idioma/tema. */
@Composable
private fun SettingsCardBackground(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 10.dp, end = 10.dp)
            .then(cardBackgroundModifier())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun LanguageToggleCard(currentLang: String, onLangSelected: (String) -> Unit) {
    SettingsCardBackground {
        Text(
            text = stringResource(R.string.language),
            color = colorResource(R.color.color_text),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        SegmentedToggle(
            options = listOf("pt" to "PT", "en" to "EN", "fr" to "FR"),
            selected = currentLang,
            onSelected = onLangSelected
        )
    }
}

@Composable
private fun ThemeToggleCard(currentTheme: String, onThemeSelected: (String) -> Unit) {
    SettingsCardBackground {
        Text(
            text = stringResource(R.string.dark_mode),
            color = colorResource(R.color.color_text),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        SegmentedToggle(
            options = listOf(
                "system" to stringResource(R.string.theme_system),
                "light" to stringResource(R.string.light),
                "dark" to stringResource(R.string.dark)
            ),
            selected = currentTheme,
            onSelected = onThemeSelected
        )
    }
}

@Composable
private fun SegmentedToggle(
    options: List<Pair<String, String>>,
    selected: String,
    onSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .then(cardBackgroundModifier())
            .padding(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .then(
                        if (isSelected) {
                            // Recria bg_toggle_selected.xml: shape cantos 12dp, fundo color_accent
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colorResource(R.color.color_accent))
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(
                            bounded = true,
                            color = colorResource(R.color.color_primary)
                        ),
                        onClick = { onSelected(value) }
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(
                        if (isSelected) R.color.color_text else R.color.color_text_secondary
                    )
                )
            }
        }
    }
}

@Composable
private fun MenuItemCard(titleRes: Int, subtitleRes: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 10.dp, end = 10.dp)
            .then(cardBackgroundModifier())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = colorResource(R.color.color_primary)),
                onClick = onClick
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(titleRes),
                color = colorResource(R.color.color_text),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(subtitleRes),
                color = colorResource(R.color.color_text_secondary),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colorResource(R.color.color_text_secondary),
            modifier = Modifier.size(20.dp)
        )
    }
}