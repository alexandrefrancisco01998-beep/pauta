package com.ap.pautaa.main.ui.horario

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R

private const val TOTAL_LINHAS_MIN = 8

@Composable
fun HorarioScreen(
    turmaId: Long,
    viewModel: HorarioViewModel = viewModel()
) {
    val celulas by viewModel.celulas.collectAsState()

    LaunchedEffect(turmaId) {
        viewModel.carregarHorario(turmaId)
    }

    var linhaEditandoHora by remember { mutableStateOf<Int?>(null) }
    var celulaEditandoDisciplina by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            GradeHorario(
                celulas = celulas,
                onEditarHora = { linha -> linhaEditandoHora = linha },
                onEditarDisciplina = { linha, dia -> celulaEditandoDisciplina = Pair(linha, dia) }
            )
        }
    }

    // Dialog amigável com seletor de relógio (TimePicker) para evitar falhas de digitação
    linhaEditandoHora?.let { linha ->
        val celulaAtual = celulas.find { it.linha == linha && it.dia == 0 }
        SeletorHoraEntradaSaida(
            horaEntradaInicial = celulaAtual?.horaEntrada?.takeIf { it.isNotBlank() } ?: "07:30",
            horaSaidaInicial = celulaAtual?.horaSaida?.takeIf { it.isNotBlank() } ?: "08:15",
            onConfirmar = { horaE, horaS ->
                viewModel.salvarHora(turmaId, linha, horaE, horaS)
                linhaEditandoHora = null
            },
            onCancelar = { linhaEditandoHora = null }
        )
    }

    // Dialog leve para edição de texto da disciplina
    celulaEditandoDisciplina?.let { (linha, dia) ->
        val disciplinaAtual = celulas.find { it.linha == linha && it.dia == dia }?.disciplina ?: ""
        EdicaoDisciplinaDialog(
            valorInicial = disciplinaAtual,
            onConfirmar = { novoTexto ->
                viewModel.salvarDisciplina(turmaId, linha, dia, novoTexto)
                celulaEditandoDisciplina = null
            },
            onCancelar = { celulaEditandoDisciplina = null }
        )
    }
}

@Composable
private fun GradeHorario(
    celulas: List<CelulaHorario>,
    onEditarHora: (linha: Int) -> Unit,
    onEditarDisciplina: (linha: Int, dia: Int) -> Unit
) {
    val diasSemana = listOf(
        stringResource(R.string.horario_coluna_hora),
        stringResource(R.string.horario_dia_segunda),
        stringResource(R.string.horario_dia_terca),
        stringResource(R.string.horario_dia_quarta),
        stringResource(R.string.horario_dia_quinta),
        stringResource(R.string.horario_dia_sexta),
        stringResource(R.string.horario_dia_sabado)
    )

    val diaAtual = remember { HorarioViewModel.obterDiaAtual() }

    val totalLinhas =
        maxOf(TOTAL_LINHAS_MIN, (celulas.maxOfOrNull { it.linha } ?: -1) + 1)

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    LaunchedEffect(diaAtual) {
        if (diaAtual > 0) {
            horizontalScrollState.animateScrollTo(
                diaAtual * 110
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // ============================================================
        // CABEÇALHO FIXO
        // ============================================================
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.horario_coluna_hora),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                diasSemana.drop(1).forEachIndexed { index, dia ->
                    val numeroDia = index + 1
                    val eDiaAtual = numeroDia == diaAtual

                    Box(
                        modifier = Modifier
                            .width(110.dp)
                            .height(48.dp)
                            .background(
                                if (eDiaAtual) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dia,
                            color = if (eDiaAtual) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // ============================================================
        // CORPO DA GRADE
        // ============================================================
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
        ) {
            Column {
                repeat(totalLinhas) { linha ->
                    val celulaHora = celulas.find { it.linha == linha && it.dia == 0 }
                    val horaEntrada = celulaHora?.horaEntrada?.takeIf { it.isNotBlank() } ?: "00:00"
                    val horaSaida = celulaHora?.horaSaida?.takeIf { it.isNotBlank() } ?: "00:00"

                    CelulaHoraGrade(
                        texto = "$horaEntrada\n$horaSaida",
                        onClick = { onEditarHora(linha) }
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(horizontalScrollState)
            ) {
                Column {
                    repeat(totalLinhas) { linha ->
                        Row {
                            for (dia in 1..6) {
                                val disciplina = celulas.find {
                                    it.linha == linha && it.dia == dia
                                }?.disciplina ?: ""

                                val celulaHora = celulas.find { it.linha == linha && it.dia == 0 }
                                val horaEntrada = celulaHora?.horaEntrada?.takeIf { it.isNotBlank() } ?: "00:00"
                                val horaSaida = celulaHora?.horaSaida?.takeIf { it.isNotBlank() } ?: "00:00"

                                val emCurso = dia == diaAtual &&
                                        HorarioViewModel.isCurrentTime(horaEntrada, horaSaida)

                                CelulaDisciplinaGrade(
                                    texto = disciplina,
                                    destacada = emCurso,
                                    onClick = { onEditarDisciplina(linha, dia) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CelulaHoraGrade(texto: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(110.dp)
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .clickable { onClick() }
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CelulaDisciplinaGrade(
    texto: String,
    destacada: Boolean,
    onClick: () -> Unit
) {
    val corFundo = if (destacada) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val textColor = if (destacada) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .width(110.dp)
            .height(56.dp)
            .background(corFundo)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .clickable { onClick() }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            fontWeight = if (destacada) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SeletorHoraEntradaSaida(
    horaEntradaInicial: String,
    horaSaidaInicial: String,
    onConfirmar: (horaEntrada: String, horaSaida: String) -> Unit,
    onCancelar: () -> Unit
) {
    var horaEntrada by remember { mutableStateOf(horaEntradaInicial) }
    var horaSaida by remember { mutableStateOf(horaSaidaInicial) }

    val context = LocalContext.current

    // Função que aciona o seletor de relógio nativo (extremamente intuitivo e livre de erros)
    fun mostrarRelogio(horaAtual: String, onHoraSelecionada: (String) -> Unit) {
        val partes = horaAtual.split(":")
        val h = partes.getOrNull(0)?.toIntOrNull() ?: 7
        val m = partes.getOrNull(1)?.toIntOrNull() ?: 30

        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val horaFormatada = String.format("%02d:%02d", hourOfDay, minute)
                onHoraSelecionada(horaFormatada)
            },
            h,
            m,
            true // Formato de 24 horas
        ).show()
    }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(stringResource(R.string.horario_dialog_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(R.string.horario_dialog_instrucao),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Campo de Entrada de Hora (Toque único)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.horario_label_hora_entrada),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.shapes.small
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                MaterialTheme.shapes.small
                            )
                            .clickable {
                                mostrarRelogio(horaEntrada) { novaHora ->
                                    horaEntrada = novaHora
                                }
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = horaEntrada.ifEmpty { "07:00" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Campo de Saída de Hora (Toque único)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.horario_label_hora_saida),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.shapes.small
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                MaterialTheme.shapes.small
                            )
                            .clickable {
                                mostrarRelogio(horaSaida) { novaHora ->
                                    horaSaida = novaHora
                                }
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = horaSaida.ifEmpty { "08:00" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmar(horaEntrada, horaSaida)
                }
            ) {
                Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) {
                Text(stringResource(R.string.cancelar))
            }
        }
    )
}

@Composable
private fun EdicaoDisciplinaDialog(
    valorInicial: String,
    onConfirmar: (String) -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember { mutableStateOf(valorInicial) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(stringResource(R.string.horario_dialog_disciplina_titulo)) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirmar(texto) }) {
                Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) {
                Text(stringResource(R.string.cancelar))
            }
        }
    )
}