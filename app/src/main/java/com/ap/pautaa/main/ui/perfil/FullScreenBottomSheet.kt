package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.SecureFlagPolicy
import com.ap.pautaa.R

// ─────────────────────────────────────────────────────────────────────────────
//  PADRÃO VISUAL COMPARTILHADO DOS BOTTOM SHEETS DO MÓDULO PERFIL
//
//  Estes componentes existem para que Certificados, Escalão, Especialidade,
//  ZIP, Tempo de Serviço e Última Avaliação usem exatamente a mesma
//  tipografia, espaçamento e comportamento — em vez de cada sheet
//  reimplementar sua própria versão de "header", "linha de lista" ou
//  "estado vazio" com pequenas (e visíveis) diferenças entre si.
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Header padrão para sheets que usam ModalBottomSheet nativo (não o
 * [FullScreenBottomSheet]): título em negrito à esquerda, botão de fechar
 * antes dele, e uma ação opcional à direita (ex: "+" para adicionar, ou
 * "Salvar"). Sempre seguido de [HorizontalDivider] para separar do corpo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetTopBar(
    titulo: String,
    onFechar: () -> Unit,
    acao: @Composable (RowScope.() -> Unit)? = null
) {
    TopAppBar(
        title = {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        navigationIcon = {
            IconButton(onClick = onFechar) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.acao_fechar)
                )
            }
        },
        actions = { acao?.invoke(this) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
    HorizontalDivider()
}

/**
 * Botão de ação "Salvar" para o [SheetTopBar], com o mesmo estado de
 * carregamento (spinner) em todos os sheets que salvam a partir do header.
 */
@Composable
fun SheetTopBarSalvarAction(
    salvando: Boolean,
    habilitado: Boolean,
    onSalvar: () -> Unit,
    texto: String = stringResource(R.string.acao_salvar)
) {
    if (salvando) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(24.dp)
                .padding(end = 12.dp),
            strokeWidth = 2.dp
        )
    } else {
        TextButton(onClick = onSalvar, enabled = habilitado) {
            Text(text = texto, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Botão "+" de ação principal para o [SheetTopBar] (ex: "Novo certificado",
 * "Registar mudança"), sempre na cor primary.
 */
@Composable
fun SheetTopBarAddAction(onClick: () -> Unit, contentDescription: String) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Linha padrão de item de lista dentro de um sheet: ícone à esquerda,
 * título em negrito + até duas linhas de subtítulo, e um menu de opções
 * opcional à direita. Usada por Certificados, ZIP, Escalão e Avaliações
 * para que todas as listas do módulo Perfil tenham a mesma cara.
 */
@Composable
fun SheetListItemRow(
    icon: ImageVector,
    titulo: String,
    subtitulo: String,
    onClick: (() -> Unit)? = null,
    subtituloSecundario: String? = null,
    menu: @Composable (() -> Unit)? = null,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f)
        ) {
            Text(text = titulo, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                text = subtitulo,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
            subtituloSecundario?.let {
                Text(
                    text = it,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        menu?.invoke()
    }
}

/**
 * Estado vazio padrão: ícone grande e discreto + mensagem, sempre
 * centralizado com o mesmo padding — em vez de um texto solto sem
 * nenhum peso visual, como acontecia antes em cada sheet.
 */
@Composable
fun SheetEstadoVazio(icon: ImageVector, mensagem: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = mensagem,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

/**
 * Estado de carregamento padrão: spinner centralizado com padding
 * generoso, igual em todos os sheets.
 */
@Composable
fun SheetCarregando() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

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