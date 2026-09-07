package com.ap.pautaa.main.ui.horario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

private const val TOTAL_LINHAS_MIN = 8
private val DIAS_SEMANA = listOf("Hora", "2ª Feira", "3ª Feira", "4ª Feira", "5ª Feira", "6ª Feira", "Sábado")
private val LARGURA_CELULA_DP = 110.dp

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

    // Consulta O(1) em memória
    val mapaCelulas = remember(celulas) {
        celulas.associateBy { Pair(it.linha, it.dia) }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            GradeHorario(
                celulas = celulas,
                mapaCelulas = mapaCelulas,
                onEditarHora = { linha -> linhaEditandoHora = linha },
                onEditarDisciplina = { linha, dia -> celulaEditandoDisciplina = Pair(linha, dia) }
            )
        }
    }

    linhaEditandoHora?.let { linha ->
        val celulaAtual = mapaCelulas[Pair(linha, 0)]
        SeletorHoraInputDialog(
            horaEntradaInicial = celulaAtual?.horaEntrada ?: "07:30",
            horaSaidaInicial = celulaAtual?.horaSaida ?: "08:15",
            onConfirmar = { horaE, horaS ->
                viewModel.salvarHora(turmaId, linha, horaE, horaS)
                linhaEditandoHora = null
            },
            onCancelar = { linhaEditandoHora = null }
        )
    }

    celulaEditandoDisciplina?.let { (linha, dia) ->
        val disciplinaAtual = mapaCelulas[Pair(linha, dia)]?.disciplina ?: ""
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
    mapaCelulas: Map<Pair<Int, Int>, CelulaHorario>,
    onEditarHora: (linha: Int) -> Unit,
    onEditarDisciplina: (linha: Int, dia: Int) -> Unit
) {
    val diaAtual = remember { HorarioViewModel.obterDiaAtual() }
    val totalLinhas = maxOf(TOTAL_LINHAS_MIN, (celulas.maxOfOrNull { it.linha } ?: -1) + 1)

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()
    val density = LocalDensity.current

    LaunchedEffect(diaAtual) {
        if (diaAtual > 0) {
            val pxToScroll = with(density) { (diaAtual * LARGURA_CELULA_DP.toPx()).toInt() }
            horizontalScrollState.animateScrollTo(pxToScroll)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // CABEÇALHO FIXO
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(LARGURA_CELULA_DP)
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Hora",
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
                DIAS_SEMANA.drop(1).forEachIndexed { index, dia ->
                    val numeroDia = index + 1
                    val eDiaAtual = numeroDia == diaAtual

                    Box(
                        modifier = Modifier
                            .width(LARGURA_CELULA_DP)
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

        // CORPO DA GRADE
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
        ) {
            // Coluna de horas fixa
            Column {
                repeat(totalLinhas) { linha ->
                    val celulaHora = mapaCelulas[Pair(linha, 0)]
                    val horaEntrada = celulaHora?.horaEntrada ?: "00:00"
                    val horaSaida = celulaHora?.horaSaida ?: "00:00"

                    CelulaHoraGrade(
                        texto = "$horaEntrada\n$horaSaida",
                        onClick = { onEditarHora(linha) }
                    )
                }
            }

            // Disciplinas com scroll horizontal
            Row(modifier = Modifier.horizontalScroll(horizontalScrollState)) {
                Column {
                    repeat(totalLinhas) { linha ->
                        Row {
                            for (dia in 1..6) {
                                val disciplina = mapaCelulas[Pair(linha, dia)]?.disciplina ?: ""
                                val celulaHora = mapaCelulas[Pair(linha, 0)]
                                val horaEntrada = celulaHora?.horaEntrada ?: "00:00"
                                val horaSaida = celulaHora?.horaSaida ?: "00:00"

                                val emCurso = dia == diaAtual && HorarioViewModel.isCurrentTime(horaEntrada, horaSaida)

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
            .width(LARGURA_CELULA_DP)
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
            .width(LARGURA_CELULA_DP)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeletorHoraInputDialog(
    horaEntradaInicial: String,
    horaSaidaInicial: String,
    onConfirmar: (horaEntrada: String, horaSaida: String) -> Unit,
    onCancelar: () -> Unit
) {
    val parseHora = { strHora: String ->
        val partes = strHora.split(":")
        Pair(partes.getOrNull(0)?.toIntOrNull() ?: 7, partes.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    val (hEntrada, mEntrada) = parseHora(horaEntradaInicial)
    val (hSaida, mSaida) = parseHora(horaSaidaInicial)

    var etapaAtual by remember { mutableStateOf(0) } // 0 = Entrada, 1 = Saída

    val estadoHoraEntrada = rememberTimePickerState(initialHour = hEntrada, initialMinute = mEntrada, is24Hour = true)
    val estadoHoraSaida = rememberTimePickerState(initialHour = hSaida, initialMinute = mSaida, is24Hour = true)

    AlertDialog(
        onDismissRequest = onCancelar,
        title = {
            Text(if (etapaAtual == 0) "Hora de Entrada" else "Hora de Saída")
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (etapaAtual == 0) {
                    TimeInput(state = estadoHoraEntrada)
                } else {
                    TimeInput(state = estadoHoraSaida)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (etapaAtual == 0) {
                        etapaAtual = 1
                    } else {
                        val horaE = String.format(Locale.getDefault(), "%02d:%02d", estadoHoraEntrada.hour, estadoHoraEntrada.minute)
                        val horaS = String.format(Locale.getDefault(), "%02d:%02d", estadoHoraSaida.hour, estadoHoraSaida.minute)
                        onConfirmar(horaE, horaS)
                    }
                }
            ) {
                Text(if (etapaAtual == 0) "Próximo (Saída)" else "Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (etapaAtual == 1) {
                        etapaAtual = 0
                    } else {
                        onCancelar()
                    }
                }
            ) {
                Text(if (etapaAtual == 1) "Voltar" else "Cancelar")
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
        title = { Text("Nome da Disciplina") },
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
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) {
                Text("Cancelar")
            }
        }
    )
}