package com.ap.pautaa.main.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R

@Composable
fun BackupTurmaHost(
    appDatabase: AppDatabase? = null,
    alunoHelper: AlunoHelper? = null,
    viewModel: BackupTurmaViewModel = viewModel(
        factory = BackupTurmaViewModel.Factory(
            context = LocalContext.current,
            appDatabase = appDatabase
                ?: error("Informe appDatabase ou passe um viewModel já pronto."),
            alunoHelper = alunoHelper
                ?: error("Informe alunoHelper ou passe um viewModel já pronto.")
        )
    )
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    when (val atual = estado) {
        is EstadoBackupTurma.Ocioso -> {
            // Nada na tela.
        }

        is EstadoBackupTurma.ConfirmarBackup -> {
            DialogoConfirmarBackup(
                nomeTurma = atual.turma.nome ?: stringResource(R.string.online_turma_sem_nome),
                totalPendentes = atual.totalPendentes,
                onConfirmar = { viewModel.confirmarBackup(atual.turma) },
                onCancelar = viewModel::cancelar
            )
        }

        is EstadoBackupTurma.EmProgresso -> {
            DialogoProgressoBackup(mensagem = atual.mensagem)
        }

        is EstadoBackupTurma.Concluido -> {
            DialogoBackupConcluido(estado = atual, onFechar = viewModel::fechar)
        }

        is EstadoBackupTurma.Erro -> {
            DialogoBackupErro(
                titulo = atual.titulo,
                mensagem = atual.mensagem,
                onFechar = viewModel::fechar
            )
        }
    }
}

@Composable
private fun DialogoConfirmarBackup(
    nomeTurma: String,
    totalPendentes: Int,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        icon = {
            Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.backup_ui_confirmar_guardar_titulo, nomeTurma)) },
        text = {
            Column {
                Text(stringResource(R.string.backup_ui_confirmar_guardar_msg))
                if (totalPendentes > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Existem $totalPendentes alteração(ões) de notas pendentes que serão sincronizadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmar) {
                Text(if (totalPendentes > 0) "Sincronizar Tudo & Guardar" else stringResource(R.string.backup_ui_btn_sim_guardar))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.backup_ui_btn_agora_nao)) }
        }
    )
}

@Composable
private fun DialogoProgressoBackup(mensagem: String) {
    val semanticsLabel = stringResource(R.string.backup_ui_carregando_semantics, mensagem)
    AlertDialog(
        onDismissRequest = { },
        confirmButton = { },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(40.dp)
                        .semantics {
                            contentDescription = semanticsLabel
                        },
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = mensagem,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    )
}

@Composable
private fun DialogoBackupConcluido(
    estado: EstadoBackupTurma.Concluido,
    onFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFechar,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.backup_ui_guardada_titulo)) },
        text = {
            Column {
                Text(stringResource(R.string.backup_ui_guardada_msg))
                Spacer(modifier = Modifier.height(16.dp))
                LinhaResumoBackup(rotulo = stringResource(R.string.backup_ui_rotulo_codigo_turma), valor = estado.codigoTurma)
                LinhaResumoBackup(rotulo = stringResource(R.string.backup_ui_rotulo_disciplinas), valor = estado.totalDisciplinas.toString())
                LinhaResumoBackup(rotulo = stringResource(R.string.backup_ui_rotulo_alunos), valor = estado.totalAlunos.toString())
                LinhaResumoBackup(rotulo = stringResource(R.string.backup_ui_rotulo_notas), valor = estado.totalNotas.toString())
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text(stringResource(R.string.backup_ui_btn_show)) }
        }
    )
}

@Composable
private fun LinhaResumoBackup(rotulo: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = rotulo, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = valor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DialogoBackupErro(
    titulo: String,
    mensagem: String,
    onFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFechar,
        icon = {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(titulo) },
        text = { Text(mensagem) },
        confirmButton = {
            TextButton(onClick = onFechar) { Text(stringResource(R.string.backup_ui_btn_entendi)) }
        }
    )
}
