package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.Certificado

/**
 * Bottom sheet "Certificados" — usa [ListBottomSheet], o mesmo componente
 * partilhado por Escalão e Última Avaliação, para que header (título e
 * "X"), divider e padding sejam idênticos nos três. O botão de adicionar
 * fica dentro do conteúdo, via [SecaoComAcao], igual ao "+ Nova lista" do
 * Google Maps (que fica junto ao subtítulo "Suas listas", não no header).
 */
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

    ListBottomSheet(
        titulo = stringResource(R.string.perfil_card_certificados),
        onDismiss = onDismiss
    ) {
        if (ehDono) {
            SecaoComAcao(
                subtitulo = stringResource(R.string.perfil_card_certificados),
                acaoTexto = stringResource(R.string.certificado_novo_titulo),
                onAcaoClick = { mostrarNovoCertificado = true }
            )
        }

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
