package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.SecureFlagPolicy
import com.ap.pautaa.R

/**
 * Header padrão de TODOS os bottom sheets do módulo Perfil: botão de
 * fechar "X" à ESQUERDA (papel de "navigation icon" do M3, igual à seta
 * de voltar de uma TopAppBar comum) + título 20sp/Bold ao lado. Só isto —
 * igual ao header "Salvos" do Google Maps, que tem apenas o título (lá,
 * o sino de notificações; aqui, o "X" no lugar da seta de voltar).
 *
 * O botão-pílula "+ Texto" de adicionar NÃO faz parte deste header — no
 * Google Maps, "+ Nova lista" fica junto ao subtítulo "Suas listas" *dentro*
 * do conteúdo rolável, não fixo no topo. Usa [SecaoComAcao] para isso.
 *
 * Termina num [HorizontalDivider] fino que separa o header do conteúdo
 * rolável.
 *
 * Usado tanto pelo [FullScreenBottomSheet] como pelos sheets de
 * "lista + novo item" que sobem parcialmente (skipPartiallyExpanded =
 * false), para que o cabeçalho seja sempre visualmente idêntico
 * independentemente da altura do sheet.
 */
@Composable
fun BottomSheetHeader(
    titulo: String,
    onFechar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onFechar) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.acao_fechar))
            }
            Text(
                text = titulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
            )
        }
        HorizontalDivider()
    }
}

/**
 * Linha de "subtítulo de seção + botão-pílula de adicionar", para colocar
 * no TOPO do conteúdo rolável de um [ListBottomSheet] — exatamente como
 * "Suas listas" + "+ Nova lista" no Google Maps (subtítulo à esquerda,
 * pílula tonal à direita, ambos DENTRO do conteúdo, não no header fixo).
 *
 * @param subtitulo texto à esquerda (ex.: "Certificados cadastrados").
 *   Passe null para mostrar só a pílula alinhada à direita.
 */
@Composable
fun SecaoComAcao(
    subtitulo: String?,
    acaoTexto: String,
    onAcaoClick: () -> Unit,
    acaoCarregando: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (subtitulo != null) {
            Text(
                text = subtitulo,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        if (acaoCarregando) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp
            )
        } else {
            // Botão-pílula "+ Texto", igual ao "+ Nova lista" do Google
            // Maps: fundo tonal (primary a 12% de opacidade), cantos
            // totalmente arredondados (shapes.extraLarge).
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .clickable(onClick = onAcaoClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = acaoTexto,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Bottom sheet que ocupa SEMPRE o ecrã inteiro, ao estilo do "Nova lista" do
 * Google Maps: título fixo no topo com "X" para fechar, conteúdo com scroll
 * no meio, e (opcionalmente) um botão de ação principal fixo no rodapé.
 *
 * Respeita a status bar: o sheet nunca a cobre nem se sobrepõe a ela — para
 * abaixo dela (mesmo comportamento do "Nova lista" do Google Maps) e, ao
 * fechar, volta exatamente ao ecrã de origem por trás, sem "saltos".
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
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 2.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        MaterialTheme.shapes.extraSmall
                    )
            )
        },
        // fillMaxHeight() por si só chegaria até ao topo absoluto do ecrã;
        // contentWindowInsets reserva também o espaço da status bar (por
        // padrão o ModalBottomSheet só reserva o inset de baixo), para que
        // o sheet nunca a cubra — apenas para logo abaixo dela.
        modifier = Modifier.fillMaxHeight(),
        contentWindowInsets = { WindowInsets.statusBars },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            BottomSheetHeader(titulo = titulo, onFechar = onDismiss)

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
 * Bottom sheet de "lista + novo item" (Certificados, Última Avaliação,
 * Escalão) — sobe parcialmente (skipPartiallyExpanded = false, com drag
 * handle padrão M3) em vez de ocupar sempre o ecrã inteiro, mas usa o
 * MESMO [BottomSheetHeader] do [FullScreenBottomSheet] para que título e
 * botão de fechar fiquem sempre no mesmo sítio em toda a app. O botão de
 * adicionar (se o sheet tiver um) entra no `content`, via [SecaoComAcao],
 * junto ao subtítulo da lista — não faz parte deste header fixo.
 *
 * Use este componente (em vez de ModalBottomSheet + TopAppBar avulsos)
 * sempre que o sheet mostrar uma lista.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListBottomSheet(
    titulo: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BottomSheetHeader(titulo = titulo, onFechar = onDismiss)

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                content = content
            )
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