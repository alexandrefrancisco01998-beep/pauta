package com.ap.pautaa.main.ui.mapamanual

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.ap.pautaa.R
import com.ap.pautaa.mapas.mapas.ApAd
import com.ap.pautaa.mapas.mapas.LinhaNivelCumprimento
import com.ap.pautaa.mapas.mapas.NivelCumprimento
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// Modelos de estado
// ─────────────────────────────────────────────────────────────────────────────

data class ConfiguracaoMapa(
    val nomeTurma: String = "",
    val numDisciplinas: Int = 5,
    val numClasses: Int = 6,
    val trimestre: Int = 1,
    val nomesClasses: List<String> = NOMES_CLASSES_PADRAO.take(numClasses)
)

val NOMES_CLASSES_PADRAO =
    listOf("1ª Classe", "2ª Classe", "3ª Classe", "4ª Classe", "5ª Classe", "6ª Classe")

data class ResultadoClasse(
    val avalM: Int = 0,
    val avalHM: Int = 0,
    val posM: Int = 0,
    val posHM: Int = 0
)

data class DisciplinaManual(
    val nome: String = "",
    val porClasse: List<ResultadoClasse> = emptyList()
) {
    fun avalMTotal(numClasses: Int) = porClasse.take(numClasses).sumOf { it.avalM }
    fun avalHMTotal(numClasses: Int) = porClasse.take(numClasses).sumOf { it.avalHM }
    fun posMTotal(numClasses: Int) = porClasse.take(numClasses).sumOf { it.posM }
    fun posHMTotal(numClasses: Int) = porClasse.take(numClasses).sumOf { it.posHM }
}

data class LinhaAproveitamentoManual(
    val classe: String = "",
    val matM: Int = 0, val matHM: Int = 0,
    val entM: Int = 0, val entHM: Int = 0,
    val desM: Int = 0, val desHM: Int = 0,
    val transM: Int = 0, val transHM: Int = 0,
    val outrosM: Int = 0, val outrosHM: Int = 0,
    val avalM: Int = 0, val avalHM: Int = 0,
    val posM: Int = 0, val posHM: Int = 0
) {
    val totalM get() = matM + entM
    val totalHM get() = matHM + entHM
    val totalSaidasM get() = desM + transM + outrosM
    val totalSaidasHM get() = desHM + transHM + outrosHM
    fun percRelM() = perc(avalM, matM)
    fun percRelHM() = perc(avalHM, matHM)
    fun percFimM() = perc(posM, avalM)
    fun percFimHM() = perc(posHM, avalHM)

    private fun perc(n: Int, d: Int): String {
        if (d <= 0) return "0.0"
        val v = n * 100.0 / d
        return if (v >= 99.95) "100" else String.format("%.1f", v)
    }
}

data class AproveitamentoManual(
    val linhas: List<LinhaAproveitamentoManual> = emptyList()
) {
    val totalMatM get() = linhas.sumOf { it.matM }
    val totalMatHM get() = linhas.sumOf { it.matHM }
    val totalEntM get() = linhas.sumOf { it.entM }
    val totalEntHM get() = linhas.sumOf { it.entHM }
    val totalGeralM get() = linhas.sumOf { it.totalM }
    val totalGeralHM get() = linhas.sumOf { it.totalHM }
    val totalDesM get() = linhas.sumOf { it.desM }
    val totalDesHM get() = linhas.sumOf { it.desHM }
    val totalTransM get() = linhas.sumOf { it.transM }
    val totalTransHM get() = linhas.sumOf { it.transHM }
    val totalOutrosM get() = linhas.sumOf { it.outrosM }
    val totalOutrosHM get() = linhas.sumOf { it.outrosHM }
    val totalSaidasM get() = linhas.sumOf { it.totalSaidasM }
    val totalSaidasHM get() = linhas.sumOf { it.totalSaidasHM }
    val totalAvalM get() = linhas.sumOf { it.avalM }
    val totalAvalHM get() = linhas.sumOf { it.avalHM }
    val totalPosM get() = linhas.sumOf { it.posM }
    val totalPosHM get() = linhas.sumOf { it.posHM }

    fun totalPercRelM() = perc(totalAvalM, totalMatM)
    fun totalPercRelHM() = perc(totalAvalHM, totalMatHM)
    fun totalPercFimM() = perc(totalPosM, totalAvalM)
    fun totalPercFimHM() = perc(totalPosHM, totalAvalHM)

    private fun perc(n: Int, d: Int): String {
        if (d <= 0) return "0.0"
        val v = n * 100.0 / d
        return if (v >= 99.95) "100" else String.format("%.1f", v)
    }
}

private class MapaManualState {
    var configurado by mutableStateOf(false)
    var config by mutableStateOf(ConfiguracaoMapa())
    var aproveitamento by mutableStateOf(AproveitamentoManual())
    var disciplinas = mutableStateListOf<DisciplinaManual>()
    var nivelCumprimento by mutableStateOf(NivelCumprimento())
}

// ─────────────────────────────────────────────────────────────────────────────
// TopBar actions
// ─────────────────────────────────────────────────────────────────────────────

data class MapaManualTopBarActions(
    val ativo: Boolean = false,
    val onCriarMapa: () -> Unit = {}
)

// ─────────────────────────────────────────────────────────────────────────────
// Ecrã principal
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MapaManualScreen(
    onTopBarActionsChange: (MapaManualTopBarActions) -> Unit = {},
    onAbrirPagamento: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val estado = remember { MapaManualState() }
    var mostrarDialogConfig by remember { mutableStateOf(false) }
    var mostrarDialogoPro by remember { mutableStateOf(false) }
    var trimestreActivo by remember { mutableStateOf(1) }
    var carregando by remember { mutableStateOf(true) }

    LaunchedEffect(trimestreActivo) {
        carregando = true
        val salvo = MapaManualRepository.carregar(context, trimestreActivo)
        if (salvo != null) {
            estado.config = salvo.config
            estado.aproveitamento = salvo.aproveitamento
            estado.disciplinas.clear()
            estado.disciplinas.addAll(salvo.disciplinas)
            estado.nivelCumprimento = salvo.nivelCumprimento
            estado.configurado = true
        } else {
            estado.configurado = false
            estado.config = ConfiguracaoMapa(trimestre = trimestreActivo)
            estado.aproveitamento = AproveitamentoManual()
            estado.disciplinas.clear()
            estado.nivelCumprimento = NivelCumprimento()
        }
        carregando = false
    }

    val criarPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { destino ->
            gerarPdfManual(
                context = context,
                config = estado.config,
                aproveitamento = estado.aproveitamento,
                disciplinas = estado.disciplinas.toList(),
                nivelCumprimento = estado.nivelCumprimento,
                uri = destino
            )
        }
    }

    LaunchedEffect(Unit) {
        onTopBarActionsChange(
            MapaManualTopBarActions(
                ativo = true,
                onCriarMapa = { mostrarDialogConfig = true }
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(MapaManualTopBarActions(ativo = false)) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1, 2, 3).forEach { t ->
                FilterChip(
                    selected = trimestreActivo == t,
                    onClick = { if (!carregando) trimestreActivo = t },
                    label = { Text(stringResource(R.string.mapa_trimestre_chip, t)) }
                )
            }
        }

        if (carregando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else if (!estado.configurado) {
            Box(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mapas),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(240.dp)
                    )
                    Text(
                        stringResource(R.string.mapa_titulo_vazio, trimestreActivo),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        stringResource(R.string.mapa_instrucao_vazio),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Button(onClick = { mostrarDialogConfig = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.mapa_btn_criar))
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                ConteudoMapaManual(
                    estado = estado,
                    onAproveitamentoChange = { novo ->
                        estado.aproveitamento = novo
                        scope.launch {
                            MapaManualRepository.salvarAproveitamento(
                                context, trimestreActivo, novo
                            )
                        }
                    },
                    onDisciplinaNomeChange = { idx, nome ->
                        estado.nivelCumprimento = NivelCumprimento(
                            estado.nivelCumprimento.linhas.mapIndexed { i, l ->
                                if (i == idx) l.copy(disciplina = nome) else l
                            }.toMutableList()
                        )
                        scope.launch {
                            MapaManualRepository.salvarDisciplina(
                                context, trimestreActivo, idx, estado.disciplinas[idx]
                            )
                            MapaManualRepository.salvarNivelCumprimento(
                                context, trimestreActivo, estado.nivelCumprimento
                            )
                        }
                    },
                    onDisciplinaValorChange = { idx, d ->
                        estado.disciplinas[idx] = d
                        scope.launch {
                            MapaManualRepository.salvarDisciplina(
                                context, trimestreActivo, idx, d
                            )
                        }
                    },
                    onNivelChange = { novoNivel, discIndex, classeIndex, ap, ad ->
                        estado.nivelCumprimento = novoNivel
                        scope.launch {
                            MapaManualRepository.salvarCelulaNivel(
                                context, trimestreActivo, discIndex, classeIndex, ap, ad,
                                nomeDisciplina = novoNivel.linhas.getOrNull(discIndex)?.disciplina
                            )
                        }
                    },
                    onNomeClasseChange = { _, _ ->
                        scope.launch {
                            MapaManualRepository.salvarConfig(context, estado.config)
                        }
                    }
                )
                ExtendedFloatingActionButton(
                    onClick = {
                        val user = FirebaseAuth.getInstance().currentUser
                        if (user == null) {
                            Toast.makeText(context, context.getString(R.string.erro_agente), Toast.LENGTH_SHORT).show()
                        } else {
                            ProStatusChecker.isPro(user.uid) { isPro ->
                                if (isPro) {
                                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                                    val nomeTrim = when (trimestreActivo) {
                                        1 -> "T1"; 2 -> "T2"; else -> "T3"
                                    }
                                    criarPdfLauncher.launch(
                                        "MapaManual_${estado.config.nomeTurma.replace(" ", "_")}_${nomeTrim}_$ts.pdf"
                                    )
                                } else {
                                    mostrarDialogoPro = true
                                }
                            }
                        }
                    },
                    icon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                    text = { Text(stringResource(R.string.mapa_btn_exportar_pdf)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }

    if (mostrarDialogConfig) {
        DialogCriarMapa(
            configAtual = estado.config.copy(trimestre = trimestreActivo),
            onDismiss = { mostrarDialogConfig = false },
            onConfirmar = { novaConfig ->
                mostrarDialogConfig = false
                estado.config = novaConfig

                val padraoClasseStr = context.getString(R.string.mapa_dialog_padrao_classe)
                val padraoDisciplinaStr = context.getString(R.string.mapa_dialog_padrao_disciplina)

                val novasLinhasAprov = List(novaConfig.numClasses) { i ->
                    LinhaAproveitamentoManual(
                        classe = novaConfig.nomesClasses.getOrElse(i) { String.format(padraoClasseStr, i + 1) }
                    )
                }
                estado.aproveitamento = AproveitamentoManual(novasLinhasAprov)

                estado.disciplinas.clear()
                repeat(novaConfig.numDisciplinas) {
                    estado.disciplinas.add(
                        DisciplinaManual(
                            nome = String.format(padraoDisciplinaStr, it + 1),
                            porClasse = List(novaConfig.numClasses) { ResultadoClasse() }
                        )
                    )
                }
                val linhas = estado.disciplinas.map { d ->
                    LinhaNivelCumprimento(
                        disciplina = d.nome,
                        porClasse = MutableList(novaConfig.numClasses) { ApAd() }
                    )
                }.toMutableList()
                estado.nivelCumprimento = NivelCumprimento(linhas)
                estado.configurado = true
                scope.launch {
                    MapaManualRepository.salvarConfig(context, novaConfig)
                    MapaManualRepository.salvarAproveitamento(
                        context, novaConfig.trimestre, estado.aproveitamento
                    )
                    MapaManualRepository.salvarDisciplinas(
                        context, novaConfig.trimestre, estado.disciplinas.toList()
                    )
                    MapaManualRepository.salvarNivelCumprimento(
                        context, novaConfig.trimestre, estado.nivelCumprimento
                    )
                }
            }
        )
    }

    if (mostrarDialogoPro) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoPro = false },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.dialogo_pro_titulo)) },
            text = { Text(stringResource(R.string.dialogo_pro_texto)) },
            confirmButton = {
                Button(onClick = {
                    mostrarDialogoPro = false
                    onAbrirPagamento()
                }) {
                    Text(stringResource(R.string.btn_obter_pro))
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoPro = false }) {
                    Text(stringResource(R.string.btn_cancelar))
                }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Diálogo "Criar Mapa"
// ─────────────────────────────────────────────────────────────────────────────

private const val MAX_DISCIPLINAS = 12

@Composable
private fun DialogCriarMapa(
    configAtual: ConfiguracaoMapa,
    onDismiss: () -> Unit,
    onConfirmar: (ConfiguracaoMapa) -> Unit
) {
    val context = LocalContext.current
    var nomeTurma by remember {
        mutableStateOf(TextFieldValue(configAtual.nomeTurma, TextRange(configAtual.nomeTurma.length)))
    }
    var numDisciplinas by remember {
        val text = configAtual.numDisciplinas.coerceIn(1, MAX_DISCIPLINAS).toString()
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    var numClasses by remember { mutableStateOf(configAtual.numClasses) }
    var trimestre by remember { mutableStateOf(configAtual.trimestre) }

    val podeGuardar = nomeTurma.text.isNotBlank() && numDisciplinas.text.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.btn_voltar))
                    }
                    Text(
                        text = stringResource(R.string.mapa_dialog_titulo_criar),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                    Button(
                        enabled = podeGuardar,
                        shape = RoundedCornerShape(50),
                        onClick = {
                            val nd = numDisciplinas.text.toIntOrNull()?.coerceIn(1, MAX_DISCIPLINAS) ?: 5
                            val turmaPadrao = context.getString(R.string.mapa_dialog_padrao_turma)
                            val classePadraoFormat = context.getString(R.string.mapa_dialog_padrao_classe)

                            onConfirmar(
                                ConfiguracaoMapa(
                                    nomeTurma = nomeTurma.text.trim().ifBlank { turmaPadrao },
                                    numDisciplinas = nd,
                                    numClasses = numClasses,
                                    trimestre = trimestre,
                                    nomesClasses = List(numClasses) { i ->
                                        configAtual.nomesClasses.getOrElse(i) {
                                            NOMES_CLASSES_PADRAO.getOrElse(i) { String.format(classePadraoFormat, i + 1) }
                                        }
                                    }
                                )
                            )
                        }
                    ) { Text(stringResource(R.string.btn_criar)) }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    OutlinedTextField(
                        value = nomeTurma,
                        onValueChange = { nomeTurma = it },
                        label = { Text(stringResource(R.string.mapa_dialog_label_turma)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    Text(stringResource(R.string.mapa_dialog_label_trimestre), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { t ->
                            FilterChip(
                                selected = trimestre == t,
                                onClick = { trimestre = t },
                                label = { Text(stringResource(R.string.mapa_trimestre_simples, t)) }
                            )
                        }
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = numDisciplinas,
                        onValueChange = { v ->
                            if (v.text.all { it.isDigit() } && v.text.length <= 2) {
                                numDisciplinas = v
                            }
                        },
                        label = { Text(stringResource(R.string.mapa_dialog_label_num_disciplinas)) },
                        supportingText = { Text(stringResource(R.string.mapa_dialog_suporte_num_disciplinas, MAX_DISCIPLINAS)) },
                        isError = (numDisciplinas.text.toIntOrNull() ?: 0) > MAX_DISCIPLINAS,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(0.6f)
                    )

                    HorizontalDivider()

                    Text(stringResource(R.string.mapa_dialog_label_num_classes), style = MaterialTheme.typography.bodyLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        (1..6).forEach { c ->
                            FilterChip(
                                selected = numClasses == c,
                                onClick = { numClasses = c },
                                label = { Text("$c") }
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Conteúdo principal
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ConteudoMapaManual(
    estado: MapaManualState,
    onAproveitamentoChange: (AproveitamentoManual) -> Unit = {},
    onDisciplinaNomeChange: (Int, String) -> Unit = { _, _ -> },
    onDisciplinaValorChange: (Int, DisciplinaManual) -> Unit = { _, _ -> },
    onNivelChange: (NivelCumprimento, Int, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onNomeClasseChange: (Int, String) -> Unit = { _, _ -> }
) {
    val nomeTrimestre = stringResource(R.string.mapa_trimestre_ordinal, estado.config.trimestre)
    val nc = estado.config.numClasses

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp)
    ) {
        Text(
            text = "${estado.config.nomeTurma}  ·  $nomeTrimestre",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        // ── Tabela 1: Aproveitamento Pedagógico ──────────────────────
        SecaoTitulo(stringResource(R.string.mapa_secao_aproveitamento))
        TabelaAproveitamentoManual(
            dados = estado.aproveitamento,
            numClasses = nc,
            nomesClasses = estado.config.nomesClasses,
            onDadosChange = { novo ->
                estado.aproveitamento = novo
                onAproveitamentoChange(novo)
            },
            onNomeClasseChange = { idx, nome ->
                val novosNomes = estado.config.nomesClasses.toMutableList()
                while (novosNomes.size <= idx) novosNomes.add("")
                novosNomes[idx] = nome
                estado.config = estado.config.copy(nomesClasses = novosNomes)
                onNomeClasseChange(idx, nome)
            }
        )

        Spacer(Modifier.height(28.dp))

        // ── Tabela 2: Resultado de Avaliação ─────────────────────────────────
        SecaoTitulo(stringResource(R.string.mapa_secao_resultado))
        TabelaResultadoManual(
            disciplinas = estado.disciplinas,
            numClasses = nc,
            nomesClasses = estado.config.nomesClasses,
            onNomeChange = { idx, nome ->
                estado.disciplinas[idx] = estado.disciplinas[idx].copy(nome = nome)
                estado.nivelCumprimento = NivelCumprimento(
                    estado.nivelCumprimento.linhas.mapIndexed { i, l ->
                        if (i == idx) l.copy(disciplina = nome) else l
                    }.toMutableList()
                )
                onDisciplinaNomeChange(idx, nome)
            },
            onValorChange = { idx, d ->
                estado.disciplinas[idx] = d
                onDisciplinaValorChange(idx, d)
            },
            onNomeClasseChange = { classeIndex, novoNome ->
                val novosNomes = estado.config.nomesClasses.toMutableList()
                while (novosNomes.size <= classeIndex) novosNomes.add("")
                novosNomes[classeIndex] = novoNome
                estado.config = estado.config.copy(nomesClasses = novosNomes)
                onNomeClasseChange(classeIndex, novoNome)
            }
        )

        Spacer(Modifier.height(28.dp))

        // ── Tabela 3: Nível de Cumprimento ────────────────────────────────────
        SecaoTitulo(stringResource(R.string.mapa_secao_nivel_cumprimento))
        TabelaNivelCumprimentoManual(
            dados = estado.nivelCumprimento,
            numClasses = nc,
            nomesClasses = estado.config.nomesClasses,
            onCelulaChange = { novoNivel, discIndex, classeIndex, ap, ad ->
                estado.nivelCumprimento = novoNivel
                onNivelChange(novoNivel, discIndex, classeIndex, ap, ad)
            },
            onNomeChange = { idx, nome ->
                estado.disciplinas[idx] = estado.disciplinas[idx].copy(nome = nome)
                estado.nivelCumprimento = NivelCumprimento(
                    estado.nivelCumprimento.linhas.mapIndexed { i, l ->
                        if (i == idx) l.copy(disciplina = nome) else l
                    }.toMutableList()
                )
                onDisciplinaNomeChange(idx, nome)
            },
            onNomeClasseChange = { classeIndex, novoNome ->
                val novosNomes = estado.config.nomesClasses.toMutableList()
                while (novosNomes.size <= classeIndex) novosNomes.add("")
                novosNomes[classeIndex] = novoNome
                estado.config = estado.config.copy(nomesClasses = novosNomes)
                onNomeClasseChange(classeIndex, novoNome)
            }
        )

        Spacer(Modifier.height(100.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Componentes base
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SecaoTitulo(texto: String) {
    Text(
        text = texto,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

private const val LARGURA_ROTULO      = 92
private const val LARGURA_COL         = 46
private const val ALTURA_HEADER_GRUPO = 32
private const val ALTURA_HEADER_SUB   = 30
private const val ALTURA_DADOS        = 42
private const val LARGURA_ROTULO_TURMA   = 100
private const val LARGURA_SUBCOL         = 46
private const val LARGURA_ROTULO_DISC    = 110
private const val LARGURA_SUBCOL_NIVEL   = 40

@Composable
private fun CelulaGrade(
    texto: String,
    largura: Int,
    altura: Int,
    negrito: Boolean = false,
    fundo: Color = Color.Transparent,
    tamanhoFonte: Int = 12,
    maxLinhas: Int = 2
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val corBorda = corTexto.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .width(largura.dp)
            .height(altura.dp)
            .background(fundo)
            .border(0.75.dp, corBorda),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            fontSize = tamanhoFonte.sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
            color = corTexto,
            maxLines = maxLinhas,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = (tamanhoFonte + 1).sp,
            modifier = Modifier.padding(horizontal = 3.dp)
        )
    }
}

@Composable
private fun CelulaEditavel(
    valor: Int,
    largura: Int = LARGURA_SUBCOL_NIVEL,
    altura: Int = ALTURA_DADOS,
    onValorChange: (Int) -> Unit
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val corBorda = corTexto.copy(alpha = 0.15f)
    var texto by remember(valor) { mutableStateOf(if (valor == 0) "" else valor.toString()) }

    BasicTextField(
        value = texto,
        onValueChange = { novo ->
            val filtrado = novo.filter { it.isDigit() }.take(4)
            texto = filtrado
            onValorChange(filtrado.toIntOrNull() ?: 0)
        },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontSize = 12.sp,
            color = corTexto,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .width(largura.dp)
            .height(altura.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
            .border(0.75.dp, corBorda),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (texto.isEmpty()) {
                    Text("0", fontSize = 12.sp, color = corTexto.copy(alpha = 0.3f))
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun CelulaTextoEditavel(
    valor: String,
    largura: Int,
    altura: Int = ALTURA_DADOS,
    negrito: Boolean = false,
    fundo: Color = Color.Transparent,
    tamanhoFonte: Int = 11,
    placeholder: String = stringResource(R.string.placeholder_disciplina),
    onValorChange: (String) -> Unit
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val corBorda = corTexto.copy(alpha = 0.15f)

    BasicTextField(
        value = valor,
        onValueChange = onValorChange,
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontSize = tamanhoFonte.sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
            color = corTexto,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .width(largura.dp)
            .height(altura.dp)
            .background(
                if (fundo != Color.Transparent) fundo
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
            )
            .border(0.75.dp, corBorda),
        decorationBox = { innerTextField ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp)
            ) {
                if (valor.isEmpty()) {
                    Text(placeholder, fontSize = (tamanhoFonte - 1).sp, color = corTexto.copy(alpha = 0.3f))
                }
                innerTextField()
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Tabela 1 — Aproveitamento Pedagógico
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TabelaAproveitamentoManual(
    dados: AproveitamentoManual,
    numClasses: Int,
    nomesClasses: List<String>,
    onDadosChange: (AproveitamentoManual) -> Unit,
    onNomeClasseChange: (Int, String) -> Unit = { _, _ -> }
) {
    val classesVisiveis = nomesClasses.take(numClasses)
    val scrollState = rememberScrollState()
    val alturaTotalHeader = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB
    val fundoCabecalho = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fundoSub = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    val fundoSubLeve = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)

    data class SubGrupo(val titulo: String?, val colunas: List<String>)
    data class GrupoColunas(val titulo: String, val subGrupos: List<SubGrupo>) {
        val totalColunas: Int get() = subGrupos.sumOf { it.colunas.size }
    }
    fun grupoSimples(titulo: String, colunas: List<String>) =
        GrupoColunas(titulo, listOf(SubGrupo(null, colunas)))

    val grupos = listOf(
        grupoSimples(stringResource(R.string.mapa_col_matriculados), listOf("M", "HM")),
        grupoSimples(stringResource(R.string.mapa_col_entradas), listOf("M", "HM")),
        grupoSimples(stringResource(R.string.mapa_col_total), listOf("M", "HM")),
        GrupoColunas(
            stringResource(R.string.mapa_col_saidas),
            listOf(
                SubGrupo(stringResource(R.string.mapa_sub_desistentes), listOf("M", "HM")),
                SubGrupo(stringResource(R.string.mapa_sub_transferidos), listOf("M", "HM")),
                SubGrupo(stringResource(R.string.mapa_sub_outros), listOf("M", "HM")),
                SubGrupo(stringResource(R.string.mapa_col_total), listOf("M", "HM")),
                SubGrupo(stringResource(R.string.mapa_sub_avaliados_fim), listOf("M", "HM"))
            )
        ),
        grupoSimples(stringResource(R.string.mapa_col_positivos), listOf("M", "HM")),
        GrupoColunas(
            stringResource(R.string.mapa_col_percentagem),
            listOf(
                SubGrupo(stringResource(R.string.mapa_sub_perc_rel), listOf("M", "HM")),
                SubGrupo(stringResource(R.string.mapa_sub_perc_fim), listOf("M", "HM"))
            )
        )
    )

    fun atualizarLinha(classeIndex: Int, novaLinha: LinhaAproveitamentoManual) {
        val novasLinhas = dados.linhas.toMutableList()
        while (novasLinhas.size <= classeIndex) {
            novasLinhas.add(
                LinhaAproveitamentoManual(
                    classe = classesVisiveis.getOrElse(novasLinhas.size) { "" }
                )
            )
        }
        novasLinhas[classeIndex] = novaLinha
        onDadosChange(dados.copy(linhas = novasLinhas))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade(
                stringResource(R.string.mapa_col_classe),
                largura = LARGURA_ROTULO,
                altura = alturaTotalHeader,
                negrito = true,
                tamanhoFonte = 11,
                maxLinhas = 1
            )
            grupos.forEach { grupo ->
                if (grupo.subGrupos.size == 1 && grupo.subGrupos[0].titulo == null) {
                    Column {
                        CelulaGrade(
                            grupo.titulo,
                            largura = grupo.totalColunas * LARGURA_COL,
                            altura = ALTURA_HEADER_GRUPO,
                            negrito = true,
                            fundo = fundoCabecalho,
                            tamanhoFonte = 10,
                            maxLinhas = 2
                        )
                        Row {
                            grupo.subGrupos[0].colunas.forEach { col ->
                                CelulaGrade(
                                    col,
                                    largura = LARGURA_COL,
                                    altura = ALTURA_HEADER_SUB * 2,
                                    negrito = true,
                                    fundo = fundoSubLeve,
                                    tamanhoFonte = 10,
                                    maxLinhas = 1
                                )
                            }
                        }
                    }
                } else {
                    Column {
                        CelulaGrade(
                            grupo.titulo,
                            largura = grupo.totalColunas * LARGURA_COL,
                            altura = ALTURA_HEADER_GRUPO,
                            negrito = true,
                            fundo = fundoCabecalho,
                            tamanhoFonte = 10,
                            maxLinhas = 2
                        )
                        Row {
                            grupo.subGrupos.forEach { sub ->
                                CelulaGrade(
                                    sub.titulo ?: "",
                                    largura = sub.colunas.size * LARGURA_COL,
                                    altura = ALTURA_HEADER_SUB,
                                    negrito = true,
                                    fundo = fundoSub,
                                    tamanhoFonte = 10,
                                    maxLinhas = 1
                                )
                            }
                        }
                        Row {
                            grupo.subGrupos.forEach { sub ->
                                sub.colunas.forEach { col ->
                                    CelulaGrade(
                                        col,
                                        largura = LARGURA_COL,
                                        altura = ALTURA_HEADER_SUB,
                                        negrito = true,
                                        fundo = fundoSubLeve,
                                        tamanhoFonte = 10,
                                        maxLinhas = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        classesVisiveis.forEachIndexed { classeIndex, nomeClasse ->
            val linha = dados.linhas.getOrElse(classeIndex) { LinhaAproveitamentoManual(classe = nomeClasse) }

            Row {
                CelulaTextoEditavel(
                    valor = nomeClasse,
                    largura = LARGURA_ROTULO,
                    altura = ALTURA_DADOS,
                    tamanhoFonte = 11,
                    placeholder = stringResource(R.string.mapa_col_classe),
                    onValorChange = { onNomeClasseChange(classeIndex, it) }
                )
                CelulaEditavel(linha.matM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(matM = it)) }
                CelulaEditavel(linha.matHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(matHM = it)) }
                CelulaEditavel(linha.entM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(entM = it)) }
                CelulaEditavel(linha.entHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(entHM = it)) }
                CelulaGrade(linha.totalM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(linha.totalHM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaEditavel(linha.desM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(desM = it)) }
                CelulaEditavel(linha.desHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(desHM = it)) }
                CelulaEditavel(linha.transM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(transM = it)) }
                CelulaEditavel(linha.transHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(transHM = it)) }
                CelulaEditavel(linha.outrosM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(outrosM = it)) }
                CelulaEditavel(linha.outrosHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(outrosHM = it)) }
                CelulaGrade(linha.totalSaidasM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(linha.totalSaidasHM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaEditavel(linha.avalM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(avalM = it)) }
                CelulaEditavel(linha.avalHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(avalHM = it)) }
                CelulaEditavel(linha.posM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(posM = it)) }
                CelulaEditavel(linha.posHM, largura = LARGURA_COL) { atualizarLinha(classeIndex, linha.copy(posHM = it)) }
                CelulaGrade("${linha.percRelM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
                CelulaGrade("${linha.percRelHM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
                CelulaGrade("${linha.percFimM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
                CelulaGrade("${linha.percFimHM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
            }
        }

        val fundoTotais = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        Row {
            CelulaGrade(stringResource(R.string.mapa_totais), largura = LARGURA_ROTULO, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            listOf(
                dados.totalMatM, dados.totalMatHM, dados.totalEntM, dados.totalEntHM,
                dados.totalGeralM, dados.totalGeralHM,
                dados.totalDesM, dados.totalDesHM, dados.totalTransM, dados.totalTransHM, dados.totalOutrosM, dados.totalOutrosHM,
                dados.totalSaidasM, dados.totalSaidasHM,
                dados.totalAvalM, dados.totalAvalHM, dados.totalPosM, dados.totalPosHM
            ).forEach { v ->
                CelulaGrade(v.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            }
            listOf("${dados.totalPercRelM()}%", "${dados.totalPercRelHM()}%", "${dados.totalPercFimM()}%", "${dados.totalPercFimHM()}%").forEach { v ->
                CelulaGrade(v, largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 11, maxLinhas = 1)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tabela 2 — Resultado de Avaliação
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TabelaResultadoManual(
    disciplinas: List<DisciplinaManual>,
    numClasses: Int,
    nomesClasses: List<String>,
    onNomeChange: (Int, String) -> Unit,
    onValorChange: (Int, DisciplinaManual) -> Unit,
    onNomeClasseChange: (Int, String) -> Unit = { _, _ -> }
) {
    if (disciplinas.isEmpty()) return

    val classesVisiveis = nomesClasses.take(numClasses)
    val scrollState = rememberScrollState()
    val alturaTotalHeader = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB

    fun atualizarCelula(discIndex: Int, classeIndex: Int, novoResultado: ResultadoClasse) {
        val d = disciplinas[discIndex]
        val novasClasses = d.porClasse.toMutableList()
        while (novasClasses.size <= classeIndex) {
            novasClasses.add(ResultadoClasse())
        }
        novasClasses[classeIndex] = novoResultado
        onValorChange(discIndex, d.copy(porClasse = novasClasses))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade(stringResource(R.string.mapa_col_turma), largura = LARGURA_ROTULO_TURMA, altura = alturaTotalHeader, negrito = true, tamanhoFonte = 11, maxLinhas = 1)

            disciplinas.forEachIndexed { idx, d ->
                GrupoCabecalhoResultadoManual(
                    nome = d.nome,
                    larguraNome = 4 * LARGURA_SUBCOL,
                    onNomeChange = { onNomeChange(idx, it) }
                )
            }

            GrupoCabecalhoResultadoFixo(stringResource(R.string.mapa_col_geral))
        }

        classesVisiveis.forEachIndexed { classeIndex, nomeClasse ->
            Row {
                CelulaTextoEditavel(
                    valor = nomeClasse,
                    largura = LARGURA_ROTULO_TURMA,
                    altura = ALTURA_DADOS,
                    tamanhoFonte = 11,
                    placeholder = stringResource(R.string.mapa_col_classe),
                    onValorChange = { onNomeClasseChange(classeIndex, it) }
                )
                disciplinas.forEachIndexed { discIdx, d ->
                    val res = d.porClasse.getOrElse(classeIndex) { ResultadoClasse() }
                    CelulaEditavel(res.avalM, largura = LARGURA_SUBCOL) { atualizarCelula(discIdx, classeIndex, res.copy(avalM = it)) }
                    CelulaEditavel(res.avalHM, largura = LARGURA_SUBCOL) { atualizarCelula(discIdx, classeIndex, res.copy(avalHM = it)) }
                    CelulaEditavel(res.posM, largura = LARGURA_SUBCOL) { atualizarCelula(discIdx, classeIndex, res.copy(posM = it)) }
                    CelulaEditavel(res.posHM, largura = LARGURA_SUBCOL) { atualizarCelula(discIdx, classeIndex, res.copy(posHM = it)) }
                }

                val geralAvalM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.avalM }
                val geralAvalHM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.avalHM }
                val geralPosM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.posM }
                val geralPosHM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.posHM }

                CelulaGrade(geralAvalM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(geralAvalHM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(geralPosM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(geralPosHM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            }
        }

        val fundoTotais = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        Row {
            CelulaGrade(stringResource(R.string.mapa_totais), largura = LARGURA_ROTULO_TURMA, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)

            var sumGeralAvalM = 0
            var sumGeralAvalHM = 0
            var sumGeralPosM = 0
            var sumGeralPosHM = 0

            disciplinas.forEach { d ->
                val aM = d.avalMTotal(numClasses)
                val aHM = d.avalHMTotal(numClasses)
                val pM = d.posMTotal(numClasses)
                val pHM = d.posHMTotal(numClasses)

                sumGeralAvalM += aM
                sumGeralAvalHM += aHM
                sumGeralPosM += pM
                sumGeralPosHM += pHM

                listOf(aM, aHM, pM, pHM).forEach { v ->
                    CelulaGrade(v.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
                }
            }
            listOf(sumGeralAvalM, sumGeralAvalHM, sumGeralPosM, sumGeralPosHM).forEach { v ->
                CelulaGrade(v.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            }
        }
    }
}

@Composable
private fun GrupoCabecalhoResultadoManual(
    nome: String,
    larguraNome: Int,
    onNomeChange: (String) -> Unit
) {
    Column {
        CelulaTextoEditavel(
            valor = nome,
            largura = larguraNome,
            altura = ALTURA_HEADER_GRUPO,
            onValorChange = onNomeChange
        )
        Row {
            CelulaGrade(
                stringResource(R.string.mapa_sub_avaliados), largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10, maxLinhas = 1
            )
            CelulaGrade(
                stringResource(R.string.mapa_sub_num_positivas), largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10, maxLinhas = 1
            )
        }
        Row {
            listOf("M", "HM", "M", "HM").forEach { sub ->
                CelulaGrade(
                    sub, largura = LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                    negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    tamanhoFonte = 10, maxLinhas = 1
                )
            }
        }
    }
}

@Composable
private fun GrupoCabecalhoResultadoFixo(titulo: String) {
    Column {
        CelulaGrade(
            titulo, largura = 4 * LARGURA_SUBCOL, altura = ALTURA_HEADER_GRUPO,
            negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            tamanhoFonte = 10, maxLinhas = 1
        )
        Row {
            CelulaGrade(
                stringResource(R.string.mapa_sub_avaliados), largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10, maxLinhas = 1
            )
            CelulaGrade(
                stringResource(R.string.mapa_sub_num_positivas), largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10, maxLinhas = 1
            )
        }
        Row {
            listOf("M", "HM", "M", "HM").forEach { sub ->
                CelulaGrade(
                    sub, largura = LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                    negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    tamanhoFonte = 10, maxLinhas = 1
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tabela 3 — Nível de Cumprimento
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TabelaNivelCumprimentoManual(
    dados: NivelCumprimento,
    numClasses: Int,
    nomesClasses: List<String>,
    onCelulaChange: (NivelCumprimento, Int, Int, Int, Int) -> Unit,
    onNomeChange: (Int, String) -> Unit = { _, _ -> },
    onNomeClasseChange: (Int, String) -> Unit = { _, _ -> }
) {
    if (dados.linhas.isEmpty()) return

    val classesVisiveis = nomesClasses.take(numClasses)
    val scrollState = rememberScrollState()
    val alturaTotalHeaderNivel = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB

    fun editarCelula(linhaIndex: Int, classeIndex: Int, novoAp: Int? = null, novoAd: Int? = null) {
        val novasLinhas = dados.linhas.mapIndexed { li, l ->
            if (li == linhaIndex) {
                val novosPorClasse = l.porClasse.toMutableList()
                val atual = novosPorClasse.getOrElse(classeIndex) { ApAd() }
                val nova = ApAd(ap = novoAp ?: atual.ap, ad = novoAd ?: atual.ad)
                while (novosPorClasse.size <= classeIndex) novosPorClasse.add(ApAd())
                novosPorClasse[classeIndex] = nova
                l.copy(porClasse = novosPorClasse)
            } else {
                l.copy(porClasse = l.porClasse.toMutableList())
            }
        }.toMutableList()
        val novaCelula = novasLinhas[linhaIndex].porClasse.getOrElse(classeIndex) { ApAd() }
        onCelulaChange(NivelCumprimento(novasLinhas), linhaIndex, classeIndex, novaCelula.ap, novaCelula.ad)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade(
                stringResource(R.string.mapa_col_disciplina),
                largura = LARGURA_ROTULO_DISC,
                altura = alturaTotalHeaderNivel,
                negrito = true,
                tamanhoFonte = 11,
                maxLinhas = 1
            )
            classesVisiveis.forEachIndexed { classeIndex, nomeClasse ->
                Column {
                    CelulaTextoEditavel(
                        valor = nomeClasse,
                        largura = 3 * LARGURA_SUBCOL_NIVEL,
                        altura = ALTURA_HEADER_GRUPO,
                        negrito = true,
                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        tamanhoFonte = 10,
                        placeholder = stringResource(R.string.mapa_col_classe),
                        onValorChange = { novoNome -> onNomeClasseChange(classeIndex, novoNome) }
                    )
                    Row {
                        listOf("AP", "AD", "%").forEach { sub ->
                            CelulaGrade(
                                sub, largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_SUB,
                                negrito = true,
                                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                tamanhoFonte = 10, maxLinhas = 1
                            )
                        }
                    }
                }
            }
            Column {
                CelulaGrade(
                    stringResource(R.string.mapa_col_total), largura = 3 * LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_GRUPO,
                    negrito = true,
                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    tamanhoFonte = 10, maxLinhas = 1
                )
                Row {
                    listOf("AP", "AD", "%").forEach { sub ->
                        CelulaGrade(
                            sub, largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_SUB,
                            negrito = true,
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            tamanhoFonte = 10, maxLinhas = 1
                        )
                    }
                }
            }
        }

        dados.linhas.forEachIndexed { linhaIndex, linha ->
            Row {
                CelulaTextoEditavel(
                    valor = linha.disciplina,
                    largura = LARGURA_ROTULO_DISC,
                    altura = ALTURA_DADOS,
                    onValorChange = { novoNome -> onNomeChange(linhaIndex, novoNome) }
                )
                for (classeIndex in 0 until numClasses) {
                    val par = linha.porClasse.getOrElse(classeIndex) { ApAd() }
                    CelulaEditavel(par.ap) { novo -> editarCelula(linhaIndex, classeIndex, novoAp = novo) }
                    CelulaEditavel(par.ad) { novo -> editarCelula(linhaIndex, classeIndex, novoAd = novo) }
                    CelulaGrade(
                        "${par.percentual()}%",
                        largura = LARGURA_SUBCOL_NIVEL,
                        altura = ALTURA_DADOS,
                        tamanhoFonte = 11, maxLinhas = 1
                    )
                }
                val apTotal = (0 until numClasses).sumOf { linha.porClasse.getOrElse(it) { ApAd() }.ap }
                val adTotal = (0 until numClasses).sumOf { linha.porClasse.getOrElse(it) { ApAd() }.ad }
                val percTotal = if (apTotal <= 0) "0.0" else {
                    val v = adTotal * 100.0 / apTotal
                    if (v >= 99.95) "100" else String.format("%.1f", v)
                }
                CelulaGrade(apTotal.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(adTotal.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade("$percTotal%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            }
        }

        val fundoTotal = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        Row {
            CelulaGrade(
                stringResource(R.string.mapa_totais), largura = LARGURA_ROTULO_DISC, altura = ALTURA_DADOS,
                negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1
            )
            for (classeIndex in 0 until numClasses) {
                val apCol = dados.linhas.sumOf { it.porClasse.getOrElse(classeIndex) { ApAd() }.ap }
                val adCol = dados.linhas.sumOf { it.porClasse.getOrElse(classeIndex) { ApAd() }.ad }
                val percCol = if (apCol <= 0) "0.0" else {
                    val v = adCol * 100.0 / apCol
                    if (v >= 99.95) "100" else String.format("%.1f", v)
                }
                CelulaGrade(apCol.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(adCol.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade("$percCol%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 11, maxLinhas = 1)
            }
            val apGeral = dados.linhas.sumOf { l -> (0 until numClasses).sumOf { l.porClasse.getOrElse(it) { ApAd() }.ap } }
            val adGeral = dados.linhas.sumOf { l -> (0 until numClasses).sumOf { l.porClasse.getOrElse(it) { ApAd() }.ad } }
            val percGeral = if (apGeral <= 0) "0.0" else {
                val v = adGeral * 100.0 / apGeral
                if (v >= 99.95) "100" else String.format("%.1f", v)
            }
            CelulaGrade(apGeral.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(adGeral.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade("$percGeral%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 11, maxLinhas = 1)
        }

        Text(
            stringResource(R.string.mapa_legenda_nivel),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Geração de PDF
// ─────────────────────────────────────────────────────────────────────────────

private fun gerarPdfManual(
    context: android.content.Context,
    config: ConfiguracaoMapa,
    aproveitamento: AproveitamentoManual,
    disciplinas: List<DisciplinaManual>,
    nivelCumprimento: NivelCumprimento,
    uri: Uri
) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val document = Document(PageSize.A4.rotate())
                document.setMargins(36f, 36f, 36f, 36f)
                PdfWriter.getInstance(document, out)
                document.open()

                val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
                val nomeTrimestre = context.getString(R.string.mapa_trimestre_ordinal, config.trimestre)
                val nc = config.numClasses

                val fTitulo = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, BaseColor.BLACK)
                val fSub    = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, BaseColor.BLACK)
                val fH      = Font(Font.FontFamily.HELVETICA,  7f, Font.BOLD, BaseColor.BLACK)
                val fM      = Font(Font.FontFamily.HELVETICA,  6.5f, Font.BOLD, BaseColor.BLACK)
                val fS      = Font(Font.FontFamily.HELVETICA,  6f, Font.BOLD, BaseColor.BLACK)
                val fD      = Font(Font.FontFamily.HELVETICA,  7f, Font.NORMAL, BaseColor.BLACK)
                val fDB     = Font(Font.FontFamily.HELVETICA,  7f, Font.BOLD, BaseColor.BLACK)

                fun cell(
                    texto: String, font: Font,
                    colspan: Int = 1, rowspan: Int = 1,
                    align: Int = Element.ALIGN_CENTER
                ) = PdfPCell(Phrase(texto, font)).apply {
                    horizontalAlignment = align
                    verticalAlignment   = Element.ALIGN_MIDDLE
                    this.colspan = colspan; this.rowspan = rowspan
                    setPadding(3f); backgroundColor = BaseColor.WHITE
                    borderWidth = 0.5f; borderColor = BaseColor.BLACK
                }

                // ── Tabela 1: Aproveitamento Pedagógico ──────────────────────
                Paragraph(context.getString(R.string.pdf_titulo_aproveitamento), fTitulo).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 4f; document.add(this)
                }
                Paragraph(context.getString(R.string.pdf_subtitulo_info, config.nomeTurma, anoAtual, nomeTrimestre), fSub).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 10f; document.add(this)
                }

                val tbl1 = PdfPTable(23).apply {
                    widthPercentage = 100f
                    setWidths(floatArrayOf(8f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 4f, 4f, 4f, 4f))
                }
                tbl1.addCell(cell(context.getString(R.string.mapa_col_classe), fH, rowspan = 3))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_matriculados), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_entradas), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_total), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_saidas), fM, colspan = 10))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_positivos), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_percentagem), fM, colspan = 4))
                tbl1.addCell(cell("", fS, colspan = 6))
                tbl1.addCell(cell(context.getString(R.string.mapa_sub_desistentes), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_sub_transferidos), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_sub_outros), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_col_total), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_sub_avaliados_fim), fM, colspan = 2))
                tbl1.addCell(cell("", fS, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_sub_perc_rel), fM, colspan = 2))
                tbl1.addCell(cell(context.getString(R.string.mapa_sub_perc_fim), fM, colspan = 2))
                listOf("M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM").forEach {
                    tbl1.addCell(cell(it, fS))
                }

                fun addLinhaAprov(nome: String, f: Font, a: LinhaAproveitamentoManual) {
                    tbl1.addCell(cell(nome, f, align = Element.ALIGN_LEFT))
                    listOf(a.matM, a.matHM, a.entM, a.entHM, a.totalM, a.totalHM,
                        a.desM, a.desHM, a.transM, a.transHM, a.outrosM, a.outrosHM,
                        a.totalSaidasM, a.totalSaidasHM, a.avalM, a.avalHM, a.posM, a.posHM
                    ).forEach { tbl1.addCell(cell(it.toString(), f)) }
                    listOf("${a.percRelM()}%","${a.percRelHM()}%","${a.percFimM()}%","${a.percFimHM()}%").forEach {
                        tbl1.addCell(cell(it, f))
                    }
                }

                config.nomesClasses.take(nc).forEachIndexed { index, nomeClasse ->
                    val l = aproveitamento.linhas.getOrElse(index) { LinhaAproveitamentoManual(classe = nomeClasse) }
                    addLinhaAprov(nomeClasse, fD, l)
                }

                tbl1.addCell(cell(context.getString(R.string.pdf_totais_caps), fDB, align = Element.ALIGN_LEFT))
                listOf(
                    aproveitamento.totalMatM, aproveitamento.totalMatHM,
                    aproveitamento.totalEntM, aproveitamento.totalEntHM,
                    aproveitamento.totalGeralM, aproveitamento.totalGeralHM,
                    aproveitamento.totalDesM, aproveitamento.totalDesHM,
                    aproveitamento.totalTransM, aproveitamento.totalTransHM,
                    aproveitamento.totalOutrosM, aproveitamento.totalOutrosHM,
                    aproveitamento.totalSaidasM, aproveitamento.totalSaidasHM,
                    aproveitamento.totalAvalM, aproveitamento.totalAvalHM,
                    aproveitamento.totalPosM, aproveitamento.totalPosHM
                ).forEach { tbl1.addCell(cell(it.toString(), fDB)) }
                listOf(
                    "${aproveitamento.totalPercRelM()}%", "${aproveitamento.totalPercRelHM()}%",
                    "${aproveitamento.totalPercFimM()}%", "${aproveitamento.totalPercFimHM()}%"
                ).forEach { tbl1.addCell(cell(it, fDB)) }

                document.add(tbl1)

                document.add(Paragraph("\n"))

                // ── Tabela 2: Resultado de Avaliação ─────────────────────────
                Paragraph(context.getString(R.string.pdf_titulo_resultado), fTitulo).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 4f; document.add(this)
                }
                Paragraph(context.getString(R.string.pdf_subtitulo_info, config.nomeTurma, anoAtual, nomeTrimestre), fSub).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 10f; document.add(this)
                }

                val numCols2 = 1 + disciplinas.size * 4 + 4
                val tbl2 = PdfPTable(numCols2).apply {
                    widthPercentage = 100f
                    val w = FloatArray(numCols2)
                    w[0] = 6f
                    for (i in 1 until numCols2) w[i] = 2.5f
                    setWidths(w)
                }
                tbl2.addCell(cell(context.getString(R.string.pdf_col_turma_caps), fH, rowspan = 3))
                disciplinas.forEach { d -> tbl2.addCell(cell(d.nome.uppercase(), fH, colspan = 4)) }
                tbl2.addCell(cell(context.getString(R.string.pdf_col_geral_caps), fH, colspan = 4))
                repeat(disciplinas.size + 1) {
                    tbl2.addCell(cell(context.getString(R.string.mapa_sub_avaliados), fH, colspan = 2))
                    tbl2.addCell(cell(context.getString(R.string.mapa_sub_num_positivas), fH, colspan = 2))
                }
                repeat(disciplinas.size + 1) {
                    listOf("M","HM","M","HM").forEach { tbl2.addCell(cell(it, fS)) }
                }

                config.nomesClasses.take(nc).forEachIndexed { classeIndex, nomeClasse ->
                    tbl2.addCell(cell(nomeClasse, fD, align = Element.ALIGN_LEFT))
                    disciplinas.forEach { d ->
                        val res = d.porClasse.getOrElse(classeIndex) { ResultadoClasse() }
                        listOf(res.avalM, res.avalHM, res.posM, res.posHM).forEach { tbl2.addCell(cell(it.toString(), fD)) }
                    }
                    val gAvalM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.avalM }
                    val gAvalHM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.avalHM }
                    val gPosM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.posM }
                    val gPosHM = disciplinas.sumOf { it.porClasse.getOrElse(classeIndex) { ResultadoClasse() }.posHM }

                    tbl2.addCell(cell(gAvalM.toString(), fD))
                    tbl2.addCell(cell(gAvalHM.toString(), fD))
                    tbl2.addCell(cell(gPosM.toString(), fD))
                    tbl2.addCell(cell(gPosHM.toString(), fD))
                }

                // Linha Totais do PDF
                tbl2.addCell(cell(context.getString(R.string.pdf_totais_caps), fDB, align = Element.ALIGN_LEFT))
                var totalGeralAvalM = 0
                var totalGeralAvalHM = 0
                var totalGeralPosM = 0
                var totalGeralPosHM = 0

                disciplinas.forEach { d ->
                    val aM = d.avalMTotal(nc)
                    val aHM = d.avalHMTotal(nc)
                    val pM = d.posMTotal(nc)
                    val pHM = d.posHMTotal(nc)

                    totalGeralAvalM += aM
                    totalGeralAvalHM += aHM
                    totalGeralPosM += pM
                    totalGeralPosHM += pHM

                    listOf(aM, aHM, pM, pHM).forEach { tbl2.addCell(cell(it.toString(), fDB)) }
                }

                tbl2.addCell(cell(totalGeralAvalM.toString(), fDB))
                tbl2.addCell(cell(totalGeralAvalHM.toString(), fDB))
                tbl2.addCell(cell(totalGeralPosM.toString(), fDB))
                tbl2.addCell(cell(totalGeralPosHM.toString(), fDB))

                document.add(tbl2)

                // ── Tabela 3: Nível de Cumprimento ────────────────────────────
                if (nivelCumprimento.linhas.isNotEmpty()) {
                    document.add(Paragraph("\n"))
                    Paragraph(context.getString(R.string.pdf_titulo_nivel), fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f; document.add(this)
                    }
                    Paragraph(context.getString(R.string.pdf_subtitulo_info, config.nomeTurma, anoAtual, nomeTrimestre), fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f; document.add(this)
                    }

                    val numCols3 = 1 + (nc + 1) * 3
                    val tbl3 = PdfPTable(numCols3).apply {
                        widthPercentage = 100f
                        val w = FloatArray(numCols3); w[0] = 8f
                        for (i in 1 until numCols3) w[i] = 4f
                        setWidths(w)
                    }
                    tbl3.addCell(cell(context.getString(R.string.pdf_col_disciplinas_caps), fH, colspan = 1, rowspan = 2))
                    config.nomesClasses.take(nc).forEach { n ->
                        tbl3.addCell(cell(n.uppercase(), fH, colspan = 3))
                    }
                    tbl3.addCell(cell(context.getString(R.string.pdf_col_total_caps), fH, colspan = 3))
                    repeat(nc + 1) { listOf("AP","AD","%").forEach { tbl3.addCell(cell(it, fS)) } }

                    nivelCumprimento.linhas.forEach { linha ->
                        tbl3.addCell(cell(linha.disciplina, fD, align = Element.ALIGN_LEFT))
                        for (ci in 0 until nc) {
                            val par = linha.porClasse.getOrElse(ci) { ApAd() }
                            tbl3.addCell(cell(par.ap.toString(), fD))
                            tbl3.addCell(cell(par.ad.toString(), fD))
                            tbl3.addCell(cell("${par.percentual()}%", fD))
                        }
                        val apT = (0 until nc).sumOf { linha.porClasse.getOrElse(it) { ApAd() }.ap }
                        val adT = (0 until nc).sumOf { linha.porClasse.getOrElse(it) { ApAd() }.ad }
                        val pT = if (apT <= 0) "0.0" else {
                            val v = adT * 100.0 / apT
                            if (v >= 99.95) "100" else String.format("%.1f", v)
                        }
                        tbl3.addCell(cell(apT.toString(), fD))
                        tbl3.addCell(cell(adT.toString(), fD))
                        tbl3.addCell(cell("$pT%", fD))
                    }

                    tbl3.addCell(cell(context.getString(R.string.mapa_totais), fDB, align = Element.ALIGN_LEFT))
                    for (ci in 0 until nc) {
                        val apC = nivelCumprimento.linhas.sumOf { it.porClasse.getOrElse(ci) { ApAd() }.ap }
                        val adC = nivelCumprimento.linhas.sumOf { it.porClasse.getOrElse(ci) { ApAd() }.ad }
                        val pC = if (apC <= 0) "0.0" else {
                            val v = adC * 100.0 / apC
                            if (v >= 99.95) "100" else String.format("%.1f", v)
                        }
                        tbl3.addCell(cell(apC.toString(), fDB))
                        tbl3.addCell(cell(adC.toString(), fDB))
                        tbl3.addCell(cell("$pC%", fDB))
                    }
                    val apG = nivelCumprimento.linhas.sumOf { l -> (0 until nc).sumOf { l.porClasse.getOrElse(it) { ApAd() }.ap } }
                    val adG = nivelCumprimento.linhas.sumOf { l -> (0 until nc).sumOf { l.porClasse.getOrElse(it) { ApAd() }.ad } }
                    val pG  = if (apG <= 0) "0.0" else {
                        val v = adG * 100.0 / apG
                        if (v >= 99.95) "100" else String.format("%.1f", v)
                    }
                    tbl3.addCell(cell(apG.toString(), fDB))
                    tbl3.addCell(cell(adG.toString(), fDB))
                    tbl3.addCell(cell("$pG%", fDB))
                    document.add(tbl3)

                    Paragraph(context.getString(R.string.pdf_legenda_nivel), fSub).apply {
                        spacingBefore = 6f; document.add(this)
                    }
                }

                document.close()
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.pdf_sucesso), Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.pdf_erro, e.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
}