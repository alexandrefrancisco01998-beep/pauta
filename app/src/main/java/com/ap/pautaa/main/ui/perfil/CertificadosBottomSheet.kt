package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.Certificado

/**
 * Bottom sheet "Certificados" com ModalBottomSheet nativo e skipPartiallyExpanded = false.
 * Inclui TopAppBar fixa com botão de fechar à esquerda e acção de "Novo" no Header.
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

            // --- HEADER FIXO NO TOPO ---
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.perfil_card_certificados),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.acao_fechar)
                        )
                    }
                },
                actions = {
                    if (ehDono) {
                        IconButton(onClick = { mostrarNovoCertificado = true }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.certificado_novo_titulo),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider()

            // --- CONTEÚDO ROLÁVEL ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                when {
                    carregando -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    lista.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.lista_vazia_certificados),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.padding(bottom = 16.dp)) {
                            lista.forEach { certificado ->
                                CertificadoItemRow(
                                    certificado = certificado,
                                    ehDono = ehDono,
                                    onClick = {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(certificado.documentUrl))
                                        )
                                    },
                                    onApagar = { certificadoParaApagar = certificado }
                                )
                                HorizontalDivider()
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

@Composable
private fun CertificadoItemRow(
    certificado: Certificado,
    ehDono: Boolean,
    onClick: () -> Unit,
    onApagar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.School,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Column(
            modifier = Modifier
                .padding(start = 16.dp)
                .weight(1f)
        ) {
            Text(text = certificado.curso, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${stringResource(R.string.campo_nota)}: ${certificado.nota} · ${certificado.ano}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (ehDono) {
            ItemMenuMaisOpcoes(onApagar = onApagar)
        }
    }
}
