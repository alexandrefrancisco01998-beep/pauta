package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.ui.text.input.KeyboardType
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
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.acao_fechar))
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

enum class TipoPrivacidade {
    PARTICULAR,
    COMPARTILHADO;

    val privado: Boolean get() = this == PARTICULAR

    companion object {
        fun fromPrivado(privado: Boolean): TipoPrivacidade =
            if (privado) PARTICULAR else COMPARTILHADO
    }
}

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

/** Único modelo de formulário: voltar, título, Salvar no canto superior direito e campos padrão. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormBottomSheet(
    titulo: String,
    onDismiss: () -> Unit,
    onSalvar: (() -> Unit)?,
    podeSalvar: Boolean = true,
    salvando: Boolean = false,
    erro: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.acao_fechar))
                }
                Text(titulo, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                if (onSalvar != null) {
                    Button(onClick = onSalvar, enabled = podeSalvar && !salvando) {
                        if (salvando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text(stringResource(R.string.acao_salvar))
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                content()
            }
        }
    }
}

@Composable
fun Campo(valor: String, rotulo: String, numero: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onChange,
        label = { Text(rotulo) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (numero) KeyboardType.Number else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth()
    )
}
