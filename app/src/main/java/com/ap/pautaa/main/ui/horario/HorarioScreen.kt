package com.ap.pautaa.main.ui.horario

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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private const val TOTAL_LINHAS_MIN = 8
private val DIAS_SEMANA = listOf("Hora", "2ª Feira", "3ª Feira", "4ª Feira", "5ª Feira", "6ª Feira", "Sábado")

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

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            GradeHorario(
                celulas = celulas,
                onEditarHora = { linha -> linhaEditandoHora = linha },
                onEditarDisciplina = { linha, dia -> celulaEditandoDisciplina = Pair(linha, dia) }
            )
        }
    }

    // Dialog para introdução manual de horário (para facilitada acessibilidade)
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
    onEditarHora: (linha: Int) -> Unit,
    onEditarDisciplina: (linha: Int, dia: Int) -> Unit
) {
    val diaAtual = remember { HorarioViewModel.obterDiaAtual() }

    val totalLinhas =
        maxOf(TOTAL_LINHAS_MIN, (celulas.maxOfOrNull { it.linha } ?: -1) + 1)

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    /*
     * Quando abrir, posiciona automaticamente no dia atual.
     *
     * 0 = Hora
     * 1 = Segunda
     * 2 = Terça
     * ...
     */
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

            // Coluna fixa "Hora"
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(48.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .border(
                        0.5.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Hora",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Dias com scroll horizontal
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
                            .width(110.dp)
                            .height(48.dp)
                            .background(
                                if (eDiaAtual) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            )
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.outlineVariant
                            )
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dia,
                            color = if (eDiaAtual) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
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

            // --------------------------------------------------------
            // COLUNA DE HORAS FIXA
            // --------------------------------------------------------

            Column {
                repeat(totalLinhas) { linha ->

                    val celulaHora =
                        celulas.find {
                            it.linha == linha && it.dia == 0
                        }

                    val horaEntrada =
                        celulaHora?.horaEntrada ?: "00:00"

                    val horaSaida =
                        celulaHora?.horaSaida ?: "00:00"

                    CelulaHoraGrade(
                        texto = "$horaEntrada\n$horaSaida",
                        onClick = {
                            onEditarHora(linha)
                        }
                    )
                }
            }

            // --------------------------------------------------------
            // DIAS / DISCIPLINAS COM SCROLL HORIZONTAL
            // --------------------------------------------------------

            Row(
                modifier = Modifier
                    .horizontalScroll(horizontalScrollState)
            ) {

                Column {

                    repeat(totalLinhas) { linha ->

                        Row {

                            for (dia in 1..6) {

                                val disciplina =
                                    celulas.find {
                                        it.linha == linha &&
                                                it.dia == dia
                                    }?.disciplina ?: ""

                                val celulaHora =
                                    celulas.find {
                                        it.linha == linha &&
                                                it.dia == 0
                                    }

                                val horaEntrada =
                                    celulaHora?.horaEntrada ?: "00:00"

                                val horaSaida =
                                    celulaHora?.horaSaida ?: "00:00"

                                val emCurso =
                                    dia == diaAtual &&
                                            HorarioViewModel.isCurrentTime(
                                                horaEntrada,
                                                horaSaida
                                            )

                                CelulaDisciplinaGrade(
                                    texto = disciplina,
                                    destacada = emCurso,
                                    onClick = {
                                        onEditarDisciplina(
                                            linha,
                                            dia
                                        )
                                    }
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
    val corFundo = if (destacada) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }

    val textColor = if (destacada) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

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
    var erroValidacao by remember { mutableStateOf(false) }

    // Validação simples de formato HH:mm
    fun isHoraValida(hora: String): Boolean {
        val regex = Regex("^([0-1]?[0-9]|2[0-3]):[0-5][0-9]\$")
        return regex.matches(hora)
    }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Definir Horário da Aula") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Escreva as horas no formato 08:00",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = horaEntrada,
                    onValueChange = {
                        horaEntrada = it
                        erroValidacao = false
                    },
                    label = { Text("Hora de Entrada (ex: 07:30)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = erroValidacao,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = horaSaida,
                    onValueChange = {
                        horaSaida = it
                        erroValidacao = false
                    },
                    label = { Text("Hora de Saída (ex: 08:15)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = erroValidacao,
                    modifier = Modifier.fillMaxWidth()
                )

                if (erroValidacao) {
                    Text(
                        text = "Por favor, introduza horas válidas (ex: 08:00 e 09:30).",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val entradaFormatada = horaEntrada.trim()
                    val saidaFormatada = horaSaida.trim()

                    if (isHoraValida(entradaFormatada) && isHoraValida(saidaFormatada)) {
                        onConfirmar(entradaFormatada, saidaFormatada)
                    } else {
                        erroValidacao = true
                    }
                }
            ) {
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