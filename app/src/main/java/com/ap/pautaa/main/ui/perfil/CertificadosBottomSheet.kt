package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
 * Bottom sheet "Certificados", ao estilo "Salvos" do Google Maps: sobe só
 * até onde o conteúdo precisa (não chega ao topo/status bar), com drag
 * handle visível e o utilizador pode arrastar para expandir mais.
 * Lista os certificados cadastrados (Curso, Nota, Ano) com botão
 * "Novo certificado" e menu de 3 pontinhos por item para editar/apagar.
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
        Column(modifier = Modifier.fillMaxWidth()) {

            // Cabeçalho — título à esquerda, sem ocupar a status bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.perfil_card_certificados),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            // Conteúdo com altura limitada — não chega até ao topo do ecrã
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                if (ehDono) {
                    FilledTonalButton(
                        onClick = { mostrarNovoCertificado = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.certificado_novo_titulo))
                    }
                }

                when {
                    carregando -> {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    lista.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.lista_vazia_certificados),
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
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(certificado.documentUrl)))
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
            .padding(vertical = 8.dp),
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