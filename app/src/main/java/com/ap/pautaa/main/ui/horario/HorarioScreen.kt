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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.HorarioHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class CelulaHorario(
    val linha: Int,
    val dia: Int,
    val horaEntrada: String,
    val horaSaida: String,
    val disciplina: String
)

private const val TOTAL_LINHAS_MIN = 8
private val DIAS_SEMANA = listOf("Horários", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")

// Paleta harmonizada com as ilustrações (Soft Peach, Mint Accent, Dark Chocolate)
private val CorFundoTela = Color(0xFFFDF1EC)
private val CorBordaTabela = Color(0xFF6EC9BB)
private val CorCelulaFundo = Color(0xFFFFFFFF)
private val CorTextoCabecalho = Color(0xFF7B4B3A)
private val CorTexto = Color(0xFF5A3928)
private val CorTitulo = Color(0xFFE8836F)
private val CorDestaqueAtual = Color(0xFFF7D0B4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HorarioScreen(turmaId: Long) {
    val context = LocalContext.current
    val dbHelper = remember { HorarioHelper(context.applicationContext) }

    DisposableEffect(Unit) {
        onDispose { dbHelper.close() }
    }

    var versao by remember { mutableStateOf(0) }
    var celulas by remember { mutableStateOf<List<CelulaHorario>>(emptyList()) }

    LaunchedEffect(versao) {
        celulas = carregarCelulas(dbHelper, turmaId)
    }

    var linhaEditandoHora by remember { mutableStateOf<Int?>(null) }
    var celulaEditandoDisciplina by remember { mutableStateOf<Pair<Int, Int>?>(null) } // Pair(linha, dia)

    Scaffold(
        containerColor = CorFundoTela
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CorFundoTela)
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Tabela de Horários",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = CorTitulo
            )
            Text(
                text = "Toca numa célula para alterar a disciplina ou na hora para ajustar o período.",
                style = MaterialTheme.typography.bodySmall,
                color = CorTexto,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            GradeHorario(
                celulas = celulas,
                onEditarHora = { linha -> linhaEditandoHora = linha },
                onSelecionarDisciplina = { linha, dia -> celulaEditandoDisciplina = Pair(linha, dia) }
            )
        }
    }

    // Modal de Edição de Horário (Entrada/Saída)
    linhaEditandoHora?.let { linha ->
        val celulaAtual = celulas.find { it.linha == linha && it.dia == 0 }
        SeletorHoraEntradaSaida(
            horaEntradaInicial = celulaAtual?.horaEntrada ?: "07:00",
            horaSaidaInicial = celulaAtual?.horaSaida ?: "07:45",
            onConfirmar = { horaE, horaS ->
                dbHelper.addHorario(turmaId, linha, 0, horaE, horaS, null)
                linhaEditandoHora = null
                versao++
            },
            onCancelar = { linhaEditandoHora = null }
        )
    }

    // Modal para alteração rápida da disciplina (Melhor UX mobile)
    celulaEditandoDisciplina?.let { (linha, dia) ->
        val celula = celulas.find { it.linha == linha && it.dia == dia }
        ModalEdicaoDisciplina(
            nomeInicial = celula?.disciplina ?: "",
            onConfirmar = { novoTexto ->
                val refHora = celulas.find { it.linha == linha && it.dia == 0 }
                dbHelper.addHorario(
                    turmaId, linha, dia,
                    refHora?.horaEntrada ?: "00:00",
                    refHora?.horaSaida ?: "00:00",
                    novoTexto.trim()
                )
                celulaEditandoDisciplina = null
                versao++
            },
            onCancelar = { celulaEditandoDisciplina = null }
        )
    }
}

@Composable
private fun GradeHorario(
    celulas: List<CelulaHorario>,
    onEditarHora: (linha: Int) -> Unit,
    onSelecionarDisciplina: (linha: Int, dia: Int) -> Unit
) {
    val horarioAtual = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val calendar = Calendar.getInstance()
    // Converte DAY_OF_WEEK (Segunda=2, Terça=3... Sábado=7) para índice do app (Segunda=1 ... Sábado=6)
    val diaSemanaAtual = when (calendar.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> -1
    }

    val totalLinhas = maxOf(TOTAL_LINHAS_MIN, (celulas.maxOfOrNull { it.linha } ?: -1) + 1)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .border(2.dp, CorBordaTabela, RoundedCornerShape(16.dp))
            .background(CorCelulaFundo)
    ) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            // Cabeçalho dos Dias
            Row {
                DIAS_SEMANA.forEach { dia ->
                    Box(
                        modifier = Modifier
                            .width(110.dp)
                            .border(0.5.dp, CorBordaTabela)
                            .background(CorFundoTela)
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dia.uppercase(),
                            color = CorTextoCabecalho,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Linhas da Tabela
            repeat(totalLinhas) { linha ->
                val horaEntrada = celulas.find { it.linha == linha && it.dia == 0 }?.horaEntrada ?: "00:00"
                val horaSaida = celulas.find { it.linha == linha && it.dia == 0 }?.horaSaida ?: "00:00"

                Row {
                    // Coluna de Horários
                    CelulaHoraGrade(
                        texto = "$horaEntrada\n$horaSaida",
                        onClick = { onEditarHora(linha) }
                    )

                    // Colunas de Segunda a Sábado
                    for (dia in 1..6) {
                        val disciplina = celulas.find { it.linha == linha && it.dia == dia }?.disciplina ?: ""
                        val emCurso = (dia == diaSemanaAtual) && isCurrentTime(horarioAtual, horaEntrada, horaSaida)

                        CelulaDisciplinaGrade(
                            texto = disciplina,
                            destacada = emCurso,
                            onClick = { onSelecionarDisciplina(linha, dia) }
                        )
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
            .border(0.5.dp, CorBordaTabela)
            .clickable { onClick() }
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = CorTextoCabecalho,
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
    val corFundo = if (destacada) CorDestaqueAtual else CorCelulaFundo

    Box(
        modifier = Modifier
            .width(110.dp)
            .border(0.5.dp, CorBordaTabela)
            .background(corFundo)
            .clickable { onClick() }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto.ifEmpty { "-" },
            color = if (texto.isEmpty()) CorTexto.copy(alpha = 0.4f) else CorTexto,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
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

    val (hE, mE) = horaEntradaInicial.split(":").mapNotNull { it.toIntOrNull() }.let {
        (it.getOrNull(0) ?: 7) to (it.getOrNull(1) ?: 0)
    }
    val (hS, mS) = horaSaidaInicial.split(":").mapNotNull { it.toIntOrNull() }.let {
        (it.getOrNull(0) ?: 7) to (it.getOrNull(1) ?: 45)
    }

    val stateEntrada = rememberTimePickerState(initialHour = hE, initialMinute = mE, is24Hour = true)
    val stateSaida = rememberTimePickerState(initialHour = hS, initialMinute = mS, is24Hour = true)

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (etapa == 0) "Hora de Entrada" else "Hora de Saída") },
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
            }) { Text(if (etapa == 0) "Próximo" else "Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ModalEdicaoDisciplina(
    nomeInicial: String,
    onConfirmar: (String) -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember { mutableStateOf(nomeInicial) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Editar Disciplina") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                label = { Text("Nome da disciplina") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirmar(texto) }) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

private fun carregarCelulas(dbHelper: HorarioHelper, turmaId: Long): List<CelulaHorario> {
    return dbHelper.getHorario(turmaId).map {
        CelulaHorario(
            linha = it.linha,
            dia = it.dia,
            horaEntrada = it.horaEntrada ?: "00:00",
            horaSaida = it.horaSaida ?: "00:00",
            disciplina = it.disciplina ?: ""
        )
    }
}

private fun isCurrentTime(current: String, start: String, end: String): Boolean {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return try {
        val curDate = fmt.parse(current)
        val startDate = fmt.parse(start)
        val endDate = fmt.parse(end)
        if (curDate != null && startDate != null && endDate != null) {
            curDate in startDate..endDate
        } else false
    } catch (e: Exception) {
        false
    }
}