package com.ap.pautaa.perfil.bottomsheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.SecureFlagPolicy
import com.ap.pautaa.R

/**
 * Bottom sheet que ocupa SEMPRE o ecrã inteiro, ao estilo do "Nova lista" do
 * Google Maps: título fixo no topo com "X" para fechar, conteúdo com scroll
 * no meio, e (opcionalmente) um botão de ação principal fixo no rodapé.
 *
 * Todos os bottom sheets do módulo Perfil devem usar este componente em vez
 * de instanciar ModalBottomSheet diretamente, para manter o comportamento
 * consistente (skipPartiallyExpanded + fillMaxHeight + sem dragHandle).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenBottomSheet(
    titulo: String,
    onDismiss: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        modifier = Modifier.fillMaxHeight(),
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.acao_fechar))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                content = content
            )

            footer?.let {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    content = it
                )
            }
        }
    }
}

/**
 * Menu de "3 pontinhos" (⋮) para um item de lista, com opções Editar e
 * Apagar — igual ao padrão usado nas listas "Salvos" do Google Maps.
 */
@Composable
fun ItemMenuMaisOpcoes(
    onEditar: (() -> Unit)? = null,
    onApagar: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.acao_mais_opcoes))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onEditar != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.acao_editar)) },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = { expanded = false; onEditar() }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.acao_apagar)) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                onClick = { expanded = false; onApagar() }
            )
        }
    }
}

/**
 * Diálogo de confirmação simples antes de apagar um item.
 */
@Composable
fun ConfirmarApagarDialog(
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(stringResource(R.string.dialogo_apagar_titulo)) },
        text = { Text(stringResource(R.string.dialogo_apagar_mensagem)) },
        confirmButton = {
            TextButton(onClick = onConfirmar) { Text(stringResource(R.string.acao_apagar)) }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.acao_cancelar)) }
        }
    )
}

/**
 * Se um registo é visível apenas para o dono (PARTICULAR) ou visível a
 * quem visita o perfil (COMPARTILHADO). Persistido como um Boolean
 * "privado" no Firebase (true = PARTICULAR).
 */
enum class TipoPrivacidade {
    PARTICULAR,
    COMPARTILHADO;

    val privado: Boolean get() = this == PARTICULAR

    companion object {
        fun fromPrivado(privado: Boolean): TipoPrivacidade =
            if (privado) PARTICULAR else COMPARTILHADO
    }
}

/**
 * Seletor "Tipo de dado" (Particular / Compartilhada), igual ao bloco
 * "Tipo de lista" do formulário "Nova lista" do Google Maps. Deve
 * aparecer em todos os formulários de criação/edição do módulo Perfil,
 * para que o utilizador escolha se aquele registo fica visível apenas
 * para si (Particular) ou também para quem visita o perfil (Compartilhado).
 */
@Composable
fun SeletorPrivacidade(
    tipo: TipoPrivacidade,
    onTipoChange: (TipoPrivacidade) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.privacidade_titulo),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        OpcaoPrivacidade(
            titulo = stringResource(R.string.privacidade_particular_titulo),
            descricao = stringResource(R.string.privacidade_particular_descricao),
            selecionado = tipo == TipoPrivacidade.PARTICULAR,
            onClick = { onTipoChange(TipoPrivacidade.PARTICULAR) }
        )
        OpcaoPrivacidade(
            titulo = stringResource(R.string.privacidade_compartilhado_titulo),
            descricao = stringResource(R.string.privacidade_compartilhado_descricao),
            selecionado = tipo == TipoPrivacidade.COMPARTILHADO,
            onClick = { onTipoChange(TipoPrivacidade.COMPARTILHADO) }
        )
    }
}

@Composable
private fun OpcaoPrivacidade(
    titulo: String,
    descricao: String,
    selecionado: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(descricao, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected = selecionado, onClick = onClick)
    }
}