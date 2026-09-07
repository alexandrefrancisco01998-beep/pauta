package com.ap.pautaa.main.ui.horario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

private const val TOTAL_LINHAS_MIN = 8
private val DIAS_SEMANA = listOf("Hora", "2ª Feira", "3ª Feira", "4ª Feira", "5ª Feira", "6ª Feira", "Sábado")
private val VERDE_CABECALHO = Color(0xFF16A085)
private val LARANJA_ATUAL = Color(0xFFFFA500)

@Composable
fun HorarioScreen(
    turmaId: Long,
    viewModel: HorarioViewModel = viewModel()
) {
    val celulas by viewModel.celulas.collectAsState()
    val isDarkMode = isSystemInDarkTheme()

    LaunchedEffect(turmaId) {
        viewModel.carregarHorario(turmaId)
    }

    var linhaEditandoHora by remember { mutableStateOf<Int?>(null) }
    var celulaEditandoDisciplina by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Horário",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Toca numa célula para editar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            GradeHorario(
                celulas = celulas,
                isDarkMode = isDarkMode,
                onEditarHora = { linha -> linhaEditandoHora = linha },
                onEditarDisciplina = { linha, dia -> celulaEditandoDisciplina = Pair(linha, dia) }
            )
        }
    }

    // Dialog para seleção do intervalo de horas
    linhaEditandoHora?.let { linha ->
        val celulaAtual = celulas.find { it.linha == linha && it.dia == 0 }
        SeletorHoraEntradaSaida(
            horaEntradaInicial = celulaAtual?.horaEntrada ?: "00:00",
            horaSaidaInicial = celulaAtual?.horaSaida ?: "00:00",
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
    isDarkMode: Boolean,
    onEditarHora: (linha: Int) -> Unit,
    onEditarDisciplina: (linha: Int, dia: Int) -> Unit
) {
    val diaAtual = remember { HorarioViewModel.obterDiaAtual() }
    val totalLinhas = maxOf(TOTAL_LINHAS_MIN, (celulas.maxOfOrNull { it.linha } ?: -1) + 1)

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(horizontalScrollState)
            .verticalScroll(verticalScrollState)
    ) {
        Row {
            DIAS_SEMANA.forEach { dia ->
                Box(
                    modifier = Modifier
                        .width(110.dp)
                        .height(48.dp)
                        .background(VERDE_CABECALHO)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dia,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }

        repeat(totalLinhas) { linha ->
            val celulaHora = celulas.find { it.linha == linha && it.dia == 0 }
            val horaEntrada = celulaHora?.horaEntrada ?: "00:00"
            val horaSaida = celulaHora?.horaSaida ?: "00:00"

            Row {
                CelulaHoraGrade(
                    texto = "$horaEntrada\n$horaSaida",
                    isDarkMode = isDarkMode,
                    onClick = { onEditarHora(linha) }
                )

                for (dia in 1..6) {
                    val disciplina = celulas.find { it.linha == linha && it.dia == dia }?.disciplina ?: ""
                    val emCurso = dia == diaAtual && HorarioViewModel.isCurrentTime(horaEntrada, horaSaida)

                    CelulaDisciplinaGrade(
                        texto = disciplina,
                        isDarkMode = isDarkMode,
                        destacada = emCurso,
                        onClick = { onEditarDisciplina(linha, dia) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CelulaHoraGrade(texto: String, isDarkMode: Boolean, onClick: () -> Unit) {
    val borderColor = if (isDarkMode) Color.DarkGray else Color.LightGray
    val textColor = if (isDarkMode) Color.White else Color.Black

    Box(
        modifier = Modifier
            .width(110.dp)
            .height(56.dp)
            .border(0.5.dp, borderColor)
            .clickable { onClick() }
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = textColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CelulaDisciplinaGrade(
    texto: String,
    isDarkMode: Boolean,
    destacada: Boolean,
    onClick: () -> Unit
) {
    val corFundo = if (destacada) LARANJA_ATUAL else Color.Transparent
    val borderColor = if (isDarkMode) Color.DarkGray else Color.LightGray
    val textColor = if (destacada) Color.Black else if (isDarkMode) Color.White else Color.Black

    Box(
        modifier = Modifier
            .width(110.dp)
            .height(56.dp)
            .background(corFundo)
            .border(0.5.dp, borderColor)
            .clickable { onClick() }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeletorHoraEntradaSaida(
    horaEntradaInicial: String,
    horaSaidaInicial: String,
    onConfirmar: (horaEntrada: String, horaSaida: String) -> Unit,
    onCancelar: () -> Unit
) {
    var etapa by remember { mutableStateOf(0) }
    var horaEntrada by remember { mutableStateOf(horaEntradaInicial) }

    val (hE, mE) = horaEntradaInicial.split(":").let {
        (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1)?.toIntOrNull() ?: 0)
    }
    val (hS, mS) = horaSaidaInicial.split(":").let {
        (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    val stateEntrada = rememberTimePickerState(initialHour = hE, initialMinute = mE, is24Hour = true)
    val stateSaida = rememberTimePickerState(initialHour = hS, initialMinute = mS, is24Hour = true)

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (etapa == 0) "Hora de entrada" else "Hora de saída") },
        text = {
            if (etapa == 0) TimePicker(state = stateEntrada) else TimePicker(state = stateSaida)
        },
        confirmButton = {
            TextButton(onClick = {
                if (etapa == 0) {
                    horaEntrada = String.format(Locale.getDefault(), "%02d:%02d", stateEntrada.hour, stateEntrada.minute)
                    etapa = 1
                } else {
                    val horaSaida = String.format(Locale.getDefault(), "%02d:%02d", stateSaida.hour, stateSaida.minute)
                    onConfirmar(horaEntrada, horaSaida)
                }
            }) { Text(if (etapa == 0) "Seguinte" else "OK") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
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
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) {
                Text("Cancelar")
            }
        }
    )
}