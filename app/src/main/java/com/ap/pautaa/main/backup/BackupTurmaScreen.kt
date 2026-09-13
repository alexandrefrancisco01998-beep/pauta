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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase

/**
 * BackupTurmaHost — APP DO PROFESSOR.
 *
 * Equivalente ao RestaurarBackupHost, mas para guardar UMA turma na
 * nuvem. Observa o [BackupTurmaViewModel] e desenha o diálogo certo
 * para cada estado. Usa o AppTheme do app — nenhuma cor ou formato é
 * definida na mão aqui.
 *
 * Uso típico, a partir de onde hoje se chama
 * backupManager.fazerBackupTurma(turma, ...) no HomeScreen:
 *
 *     val backupTurmaViewModel: BackupTurmaViewModel = viewModel(
 *         factory = BackupTurmaViewModel.Factory(context, appDatabase, alunoHelper)
 *     )
 *     // no card da turma:
 *     onBackup = { backupTurmaViewModel.pedirConfirmacao(turma) }
 *     // em algum ponto fixo da árvore Compose:
 *     BackupTurmaHost(viewModel = backupTurmaViewModel)
 */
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
                nomeTurma = atual.turma.nome ?: "Turma",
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
        title = { Text("Guardar \"$nomeTurma\" na nuvem?") },
        text = {
            Text(
                "Vamos guardar a turma com suas disciplinas, alunos e notas, " +
                    "para você poder trazê-la de volta em outro momento."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirmar) { Text("Sim, guardar") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Agora não") }
        }
    )
}

@Composable
private fun DialogoProgressoBackup(mensagem: String) {
    AlertDialog(
        onDismissRequest = { /* não pode ser fechado durante o progresso */ },
        confirmButton = { },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Indeterminado de propósito: não há percentual real,
                // só a etapa atual (texto abaixo).
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(40.dp)
                        .semantics {
                            contentDescription = "Carregando: $mensagem"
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
        title = { Text("Turma guardada!") },
        text = {
            Column {
                Text("Já está tudo salvo na nuvem, com tudo dentro.")
                Spacer(modifier = Modifier.height(16.dp))
                LinhaResumoBackup(rotulo = "Código da turma", valor = estado.codigoTurma)
                LinhaResumoBackup(rotulo = "Disciplinas", valor = estado.totalDisciplinas.toString())
                LinhaResumoBackup(rotulo = "Alunos", valor = estado.totalAlunos.toString())
                LinhaResumoBackup(rotulo = "Notas", valor = estado.totalNotas.toString())
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("Show") }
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
            TextButton(onClick = onFechar) { Text("Entendi") }
        }
    )
}
