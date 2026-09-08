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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

@Composable
fun RestaurarBackupHost(
    appDatabase: com.ap.pautaa.AppDatabase? = null,
    alunoHelper: com.ap.pautaa.AlunoHelper? = null,
    onConcluido: (() -> Unit)? = null,
    viewModel: RestaurarBackupViewModel = viewModel(
        factory = RestaurarBackupViewModelFactory(
            context = LocalContext.current,
            appDatabase = appDatabase
                ?: error("Informe appDatabase ou passe um viewModel já pronto."),
            alunoHelper = alunoHelper
                ?: error("Informe alunoHelper ou passe um viewModel já pronto.")
        )
    )
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    // Dispara a recarga da UI instantaneamente assim que a restauração é finalizada no SQLite
    LaunchedEffect(estado) {
        if (estado is EstadoRestaurar.Concluido) {
            onConcluido?.invoke()
        }
    }

    RestaurarBackupDialogs(
        estado = estado,
        onConfirmar = viewModel::confirmarRestauracao,
        onCancelar = viewModel::cancelar,
        onFechar = viewModel::fechar
    )
}

@Composable
private fun RestaurarBackupDialogs(
    estado: EstadoRestaurar,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    onFechar: () -> Unit,
) {
    when (estado) {
        is EstadoRestaurar.Ocioso -> Unit
        is EstadoRestaurar.ConfirmarRestauracao -> {
            DialogoConfirmarRestauracao(
                onConfirmar = onConfirmar,
                onCancelar = onCancelar
            )
        }
        is EstadoRestaurar.EmProgresso -> {
            DialogoProgresso(mensagem = estado.mensagem)
        }
        is EstadoRestaurar.Concluido -> {
            DialogoConcluido(estado = estado, onFechar = onFechar)
        }
        is EstadoRestaurar.Erro -> {
            DialogoErro(
                titulo = estado.titulo,
                mensagem = estado.mensagem,
                onFechar = onFechar
            )
        }
    }
}

@Composable
private fun DialogoConfirmarRestauracao(
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        icon = {
            Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Trazer suas turmas de volta?") },
        text = {
            Text(
                "Vamos recriar neste aparelho todas as turmas que você já " +
                        "guardou na nuvem, com seus alunos e notas."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirmar) { Text("Sim, trazer de volta") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Agora não") }
        }
    )
}

@Composable
private fun DialogoProgresso(mensagem: String) {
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
                        .semantics { contentDescription = "Carregando: $mensagem" },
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
private fun DialogoConcluido(
    estado: EstadoRestaurar.Concluido,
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
        title = { Text("Prontinho!") },
        text = {
            Column {
                Text(
                    if (estado.totalTurmas == 1)
                        "Sua turma está de volta, com tudo dentro."
                    else
                        "Suas turmas estão de volta, com tudo dentro."
                )
                Spacer(modifier = Modifier.height(16.dp))
                LinhaResumo(rotulo = "Turmas", valor = estado.totalTurmas)
                LinhaResumo(rotulo = "Disciplinas", valor = estado.totalDisciplinas)
                LinhaResumo(rotulo = "Alunos", valor = estado.totalAlunos)
                LinhaResumo(rotulo = "Notas", valor = estado.totalNotas)
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("Show") }
        }
    )
}

@Composable
private fun LinhaResumo(rotulo: String, valor: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = rotulo, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = valor.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DialogoErro(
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