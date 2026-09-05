package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ZipRegisto

/**
 * Bottom sheet "Minha ZIP" (Zona de Influência Pedagógica).
 *
 * Mostra a ZIP atual e a escola atual em destaque, seguido do histórico
 * de todas as ZIPs cadastradas (cada uma com ano e duração), usando o
 * mesmo [SheetListItemRow] e [SheetEstadoVazio] dos demais sheets do
 * módulo Perfil. Botão "Nova ZIP" abre o formulário pré-preenchido para
 * adicionar um novo registo; cada item da lista tem menu de 3 pontinhos
 * para editar/apagar.
 */
@Composable
fun MinhaZipBottomSheet(
    userId: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var mostrarNovaZip by remember { mutableStateOf(false) }
    var registoParaEditar by remember { mutableStateOf<ZipRegisto?>(null) }
    var registoParaApagar by remember { mutableStateOf<ZipRegisto?>(null) }

    LaunchedEffect(userId) { viewModel.carregarZipRegistos(userId) }

    val lista by viewModel.ziRegistos
    val carregando by viewModel.carregando
    val atual = lista.firstOrNull()

    FullScreenBottomSheet(
        titulo = stringResource(R.string.perfil_card_minha_zip),
        onDismiss = onDismiss
    ) {
        Text(
            text = atual?.nomeZip?.ifBlank { null } ?: stringResource(R.string.perfil_resumo_placeholder),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 20.dp, bottom = 2.dp)
        )
        Text(
            text = atual?.nomeEscola?.ifBlank { null } ?: stringResource(R.string.perfil_resumo_placeholder),
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.zip_historico_titulo),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            if (ehDono) {
                TextButton(onClick = { mostrarNovaZip = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.zip_nova_titulo))
                }
            }
        }

        when {
            carregando -> SheetCarregando()
            lista.isEmpty() -> SheetEstadoVazio(
                icon = Icons.Default.Groups,
                mensagem = stringResource(R.string.zip_lista_vazia)
            )
            else -> {
                Column(modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)) {
                    lista.forEachIndexed { index, registo ->
                        SheetListItemRow(
                            icon = Icons.Default.Groups,
                            titulo = registo.nomeZip,
                            subtitulo = registo.nomeEscola,
                            subtituloSecundario = "${registo.ano} · ${registo.duracao}",
                            menu = if (ehDono) {
                                {
                                    ItemMenuMaisOpcoes(
                                        onEditar = { registoParaEditar = registo },
                                        onApagar = { registoParaApagar = registo }
                                    )
                                }
                            } else null
                        )
                        if (index < lista.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
    }

    if (mostrarNovaZip) {
        NovaZipBottomSheet(
            userId = userId,
            onDismiss = { mostrarNovaZip = false },
            onSalvo = { mostrarNovaZip = false }
        )
    }

    registoParaEditar?.let { registo ->
        NovaZipBottomSheet(
            userId = userId,
            registoParaEditar = registo,
            onDismiss = { registoParaEditar = null },
            onSalvo = { registoParaEditar = null }
        )
    }

    registoParaApagar?.let { registo ->
        ConfirmarApagarDialog(
            onConfirmar = {
                viewModel.apagarZipRegisto(userId, registo.id) {}
                registoParaApagar = null
            },
            onCancelar = { registoParaApagar = null }
        )
    }
}
