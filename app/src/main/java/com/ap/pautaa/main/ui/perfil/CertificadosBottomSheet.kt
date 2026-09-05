package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.Certificado

/**
 * Bottom sheet "Certificados": ModalBottomSheet nativo com [SheetTopBar]
 * padrão (título + fechar + "+" para adicionar), corpo rolável com lista
 * de [SheetListItemRow], mesmo padrão visual de Escalão e Especialidade.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificadosBottomSheet(
    userId: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    val context = LocalContext.current
    var mostrarNovoCertificado by remember { mutableStateOf(false) }
    var certificadoParaApagar by remember { mutableStateOf<Certificado?>(null) }

    LaunchedEffect(userId) { viewModel.carregarCertificados(userId) }

    val lista by viewModel.certificados
    val carregando by viewModel.carregando

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val descNovoCertificado = stringResource(R.string.certificado_novo_titulo)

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
            SheetTopBar(
                titulo = stringResource(R.string.perfil_card_certificados),
                onFechar = onDismiss,
                acao = if (ehDono) {
                    { SheetTopBarAddAction(onClick = { mostrarNovoCertificado = true }, contentDescription = descNovoCertificado) }
                } else null
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                when {
                    carregando -> SheetCarregando()
                    lista.isEmpty() -> SheetEstadoVazio(
                        icon = Icons.Default.School,
                        mensagem = stringResource(R.string.lista_vazia_certificados)
                    )
                    else -> {
                        Column(modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)) {
                            lista.forEachIndexed { index, certificado ->
                                SheetListItemRow(
                                    icon = Icons.Default.School,
                                    titulo = certificado.curso,
                                    subtitulo = "${stringResource(R.string.campo_nota)}: ${certificado.nota} · ${certificado.ano}",
                                    onClick = {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(certificado.documentUrl))
                                        )
                                    },
                                    menu = if (ehDono) {
                                        { ItemMenuMaisOpcoes(onApagar = { certificadoParaApagar = certificado }) }
                                    } else null
                                )
                                if (index < lista.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    if (mostrarNovoCertificado) {
        NovoCertificadoBottomSheet(
            userId = userId,
            onDismiss = { mostrarNovoCertificado = false },
            onSalvo = { mostrarNovoCertificado = false }
        )
    }

    certificadoParaApagar?.let { certificado ->
        ConfirmarApagarDialog(
            onConfirmar = {
                viewModel.apagarCertificado(userId, certificado.id) {}
                certificadoParaApagar = null
            },
            onCancelar = { certificadoParaApagar = null }
        )
    }
}
