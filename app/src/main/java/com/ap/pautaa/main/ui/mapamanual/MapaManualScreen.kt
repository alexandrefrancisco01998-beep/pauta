package com.ap.pautaa.main.ui.mapamanual

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.ap.pautaa.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.ap.pautaa.mapas.mapas.ApAd
import com.ap.pautaa.mapas.mapas.LinhaNivelCumprimento
import com.ap.pautaa.mapas.mapas.NivelCumprimento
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
// Modelo de estado manual (tudo digitado pelo utilizador)
// ─────────────────────────────────────────────────────────────────────────────

/** Configuração inicial do mapa: quantas disciplinas e quantas classes (1–6). */
data class ConfiguracaoMapa(
    val nomeTurma: String = "",
    val numDisciplinas: Int = 5,
    val numClasses: Int = 6,
    val trimestre: Int = 1,
    val nomesClasses: List<String> = NOMES_CLASSES_PADRAO.take(numClasses)
)

/** Nomes por omissão das classes — usados ao criar um mapa novo; depois disso são editáveis pelo professor. */
val NOMES_CLASSES_PADRAO =
    listOf("1ª Classe", "2ª Classe", "3ª Classe", "4ª Classe", "5ª Classe", "6ª Classe")

/** Uma disciplina com nome editável e os valores da Tabela 2 (Resultado de Avaliação). */
data class DisciplinaManual(
    val nome: String = "",
    val avalM: Int = 0,
    val avalHM: Int = 0,
    val posM: Int = 0,
    val posHM: Int = 0
)

/** Linha da Tabela 1 (Aproveitamento Pedagógico) — todos os campos editáveis. */
data class AproveitamentoManual(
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

/** Estado observável da tela de mapa manual. */
private class MapaManualState {
    var configurado by mutableStateOf(false)
    var config by mutableStateOf(ConfiguracaoMapa())
    var aproveitamento by mutableStateOf(AproveitamentoManual())
    var disciplinas = mutableStateListOf<DisciplinaManual>()
    var nivelCumprimento by mutableStateOf(NivelCumprimento())
}

// ─────────────────────────────────────────────────────────────────────────────
// TopBar actions (publicadas para a AppTopBar via callback)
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
    onTopBarActionsChange: (MapaManualTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val estado = remember { MapaManualState() }
    var mostrarDialogConfig by remember { mutableStateOf(false) }
    // trimestre activo na UI — o utilizador pode ter T1, T2 e T3 guardados
    var trimestreActivo by remember { mutableStateOf(1) }
    var carregando by remember { mutableStateOf(true) }

    // ── Carrega os dados guardados ao abrir o ecrã ────────────────────────────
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
            // Nenhum dado guardado para este trimestre → ecrã vazio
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

    // Publica a ação "Criar Mapa" para a AppTopBar mostrar o ícone "+"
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

    // ── Selector de trimestre (topo do ecrã) ──────────────────────────────────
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
                    label = { Text("${t}º Trim.") }
                )
            }
        }

        if (carregando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else if (!estado.configurado) {
            // Estado vazio: convida a criar o mapa
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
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
                        modifier = Modifier
                            .size(240.dp)
                    )
                    Text(
                        "Mapa de ${trimestreActivo}º Trimestre",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Toque em  +  na barra superior para criar o mapa e preencher os dados manualmente.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Button(onClick = { mostrarDialogConfig = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Criar Mapa")
                    }
                }
            }
        } else {
            // Mapa criado: mostra as 3 tabelas editáveis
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
                        estado.disciplinas[idx] = estado.disciplinas[idx].copy(nome = nome)
                        // Sincroniza o nome na tabela de nível de cumprimento
                        val linhas = estado.nivelCumprimento.linhas
                        if (idx < linhas.size) {
                            linhas[idx] = linhas[idx].copy(disciplina = nome)
                            estado.nivelCumprimento = NivelCumprimento(linhas)
                        }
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
                        // estado.config já foi actualizado em ConteudoMapaManual; persiste a config inteira.
                        scope.launch {
                            MapaManualRepository.salvarConfig(context, estado.config)
                        }
                    }
                )
                ExtendedFloatingActionButton(
                    onClick = {
                        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        val nomeTrim = when (trimestreActivo) {
                            1 -> "T1"; 2 -> "T2"; else -> "T3"
                        }
                        criarPdfLauncher.launch(
                            "MapaManual_${estado.config.nomeTurma.replace(" ", "_")}_${nomeTrim}_$ts.pdf"
                        )
                    },
                    icon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                    text = { Text("Exportar PDF") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }

    // Diálogo de configuração: nome, trimestre, disciplinas, classes
    if (mostrarDialogConfig) {
        DialogCriarMapa(
            configAtual = estado.config.copy(trimestre = trimestreActivo),
            onDismiss = { mostrarDialogConfig = false },
            onConfirmar = { novaConfig ->
                mostrarDialogConfig = false
                // Actualiza a UI imediatamente
                estado.config = novaConfig
                estado.aproveitamento = AproveitamentoManual()
                estado.disciplinas.clear()
                repeat(novaConfig.numDisciplinas) {
                    estado.disciplinas.add(DisciplinaManual(nome = "Disciplina ${it + 1}"))
                }
                val linhas = estado.disciplinas.map { d ->
                    LinhaNivelCumprimento(
                        disciplina = d.nome,
                        porClasse = MutableList(novaConfig.numClasses) { ApAd() }
                    )
                }.toMutableList()
                estado.nivelCumprimento = NivelCumprimento(linhas)
                estado.configurado = true
                // Persiste no SQLite (apaga dados anteriores e grava os novos)
                scope.launch {
                    MapaManualRepository.salvarConfig(context, novaConfig)
                    MapaManualRepository.salvarAproveitamento(
                        context, novaConfig.trimestre, AproveitamentoManual()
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
}

// ─────────────────────────────────────────────────────────────────────────────
// Diálogo "Criar Mapa"
// ─────────────────────────────────────────────────────────────────────────────

/** Número máximo de disciplinas que um mapa pode ter. */
private const val MAX_DISCIPLINAS = 12

@Composable
private fun DialogCriarMapa(
    configAtual: ConfiguracaoMapa,
    onDismiss: () -> Unit,
    onConfirmar: (ConfiguracaoMapa) -> Unit
) {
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
                // Barra superior — seta de voltar + título + ação principal,
                // no mesmo espírito do formulário de aluno.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    Text(
                        text = "Criar Mapa",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    Button(
                        enabled = podeGuardar,
                        shape = RoundedCornerShape(50),
                        onClick = {
                            val nd = numDisciplinas.text.toIntOrNull()?.coerceIn(1, MAX_DISCIPLINAS) ?: 5
                            onConfirmar(
                                ConfiguracaoMapa(
                                    nomeTurma = nomeTurma.text.trim().ifBlank { "Turma" },
                                    numDisciplinas = nd,
                                    numClasses = numClasses,
                                    trimestre = trimestre,
                                    nomesClasses = NOMES_CLASSES_PADRAO.take(numClasses)
                                )
                            )
                        }
                    ) { Text("Criar") }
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
                        label = { Text("Nome da turma") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    // Trimestre
                    Text("Trimestre", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { t ->
                            FilterChip(
                                selected = trimestre == t,
                                onClick = { trimestre = t },
                                label = { Text("${t}º") }
                            )
                        }
                    }

                    HorizontalDivider()

                    // Número de disciplinas — editável pelo professor, máximo 12
                    OutlinedTextField(
                        value = numDisciplinas,
                        onValueChange = { v ->
                            if (v.text.all { it.isDigit() } && v.text.length <= 2) {
                                numDisciplinas = v
                            }
                        },
                        label = { Text("Número de disciplinas") },
                        supportingText = { Text("Máximo de $MAX_DISCIPLINAS disciplinas") },
                        isError = (numDisciplinas.text.toIntOrNull() ?: 0) > MAX_DISCIPLINAS,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(0.6f)
                    )

                    HorizontalDivider()

                    // Número de classes (1 a 6) — editável pelo professor
                    Text("Número de classes", style = MaterialTheme.typography.bodyLarge)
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
// Conteúdo principal (3 tabelas editáveis)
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
    val nomeTrimestre = when (estado.config.trimestre) {
        1 -> "1º Trimestre"; 2 -> "2º Trimestre"; else -> "3º Trimestre"
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp)
    ) {
        // Subtítulo com nome da turma e trimestre
        Text(
            text = "${estado.config.nomeTurma}  ·  $nomeTrimestre",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        SecaoTitulo("Aproveitamento pedagógico")
        TabelaAproveitamentoManual(
            dados = estado.aproveitamento,
            nomeTurma = estado.config.nomeTurma,
            onDadosChange = { novo ->
                estado.aproveitamento = novo
                onAproveitamentoChange(novo)
            }
        )

        Spacer(Modifier.height(28.dp))

        SecaoTitulo("Resultado de avaliação")
        TabelaResultadoManual(
            disciplinas = estado.disciplinas,
            nomeTurma = estado.config.nomeTurma,
            onNomeChange = { idx, nome ->
                estado.disciplinas[idx] = estado.disciplinas[idx].copy(nome = nome)
                // Sincroniza o nome na tabela de nível de cumprimento
                val linhas = estado.nivelCumprimento.linhas
                if (idx < linhas.size) {
                    linhas[idx] = linhas[idx].copy(disciplina = nome)
                    estado.nivelCumprimento = NivelCumprimento(linhas)
                }
                onDisciplinaNomeChange(idx, nome)
            },
            onValorChange = { idx, d ->
                estado.disciplinas[idx] = d
                onDisciplinaValorChange(idx, d)
            }
        )

        Spacer(Modifier.height(28.dp))

        SecaoTitulo("Nível de cumprimento de programas")
        TabelaNivelCumprimentoManual(
            dados = estado.nivelCumprimento,
            numClasses = estado.config.numClasses,
            nomesClasses = estado.config.nomesClasses,
            onCelulaChange = { novoNivel, discIndex, classeIndex, ap, ad ->
                estado.nivelCumprimento = novoNivel
                onNivelChange(novoNivel, discIndex, classeIndex, ap, ad)
            },
            onNomeChange = { idx, nome ->
                estado.disciplinas[idx] = estado.disciplinas[idx].copy(nome = nome)
                val linhas = estado.nivelCumprimento.linhas
                if (idx < linhas.size) {
                    linhas[idx] = linhas[idx].copy(disciplina = nome)
                    estado.nivelCumprimento = NivelCumprimento(linhas)
                }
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

// ─── Título de secção ────────────────────────────────────────────────────────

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

// ─────────────────────────────────────────────────────────────────────────────
// Célula base com borda fina — igual ao MapasScreen
// ─────────────────────────────────────────────────────────────────────────────

private const val LARGURA_ROTULO = 92
private const val LARGURA_COL = 46
private const val ALTURA_HEADER_GRUPO = 32
private const val ALTURA_HEADER_SUB = 30
private const val ALTURA_DADOS = 42
private const val LARGURA_ROTULO_TURMA = 100
private const val LARGURA_SUBCOL = 46
private const val LARGURA_ROTULO_DISC = 110
private const val LARGURA_SUBCOL_NIVEL = 40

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

/** Campo numérico editável (idêntico ao CelulaNumeroEditavel do MapasScreen). */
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

/** Campo de texto editável para nome de disciplina ou nome de classe. */
@Composable
private fun CelulaTextoEditavel(
    valor: String,
    largura: Int,
    altura: Int = ALTURA_DADOS,
    negrito: Boolean = false,
    fundo: Color = Color.Transparent,
    tamanhoFonte: Int = 11,
    placeholder: String = "Disciplina",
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
            .background(if (fundo != Color.Transparent) fundo else MaterialTheme.colorScheme.primary.copy(alpha = 0.04f))
            .border(0.75.dp, corBorda),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
                if (valor.isEmpty()) {
                    Text(placeholder, fontSize = (tamanhoFonte - 1).sp, color = corTexto.copy(alpha = 0.3f))
                }
                innerTextField()
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Tabela 1 — Aproveitamento Pedagógico (manual)
// ─────────────────────────────────────────────────────────────────────────────

private data class SubGrupo(val titulo: String?, val colunas: List<String>)
private data class GrupoColunas(val titulo: String, val subGrupos: List<SubGrupo>) {
    val totalColunas: Int get() = subGrupos.sumOf { it.colunas.size }
}
private fun grupoSimples(titulo: String, colunas: List<String>) =
    GrupoColunas(titulo, listOf(SubGrupo(null, colunas)))

private val GRUPOS_APROVEITAMENTO_MANUAL = listOf(
    grupoSimples("Alunos Matriculados Até 03/03", listOf("M", "HM")),
    grupoSimples("Entradas depois de 3/3", listOf("M", "HM")),
    grupoSimples("Total", listOf("M", "HM")),
    GrupoColunas(
        "Saídas depois de 03/03",
        listOf(
            SubGrupo("Desistentes", listOf("M", "HM")),
            SubGrupo("Transferidos", listOf("M", "HM")),
            SubGrupo("Outros casos", listOf("M", "HM")),
            SubGrupo("Total", listOf("M", "HM")),
            SubGrupo("Avaliados no fim", listOf("M", "HM"))
        )
    ),
    grupoSimples("Positivos", listOf("M", "HM")),
    GrupoColunas(
        "Percentagem",
        listOf(
            SubGrupo("Em Rel. 3/3", listOf("M", "HM")),
            SubGrupo("Em Relec ao fim", listOf("M", "HM"))
        )
    )
)

@Composable
private fun TabelaAproveitamentoManual(
    dados: AproveitamentoManual,
    nomeTurma: String,
    onDadosChange: (AproveitamentoManual) -> Unit
) {
    val scrollState = rememberScrollState()
    val alturaTotalHeader = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        // ── Cabeçalho (idêntico ao MapasScreen) ──
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade(
                "Classe",
                largura = LARGURA_ROTULO,
                altura = alturaTotalHeader,
                negrito = true,
                tamanhoFonte = 11,
                maxLinhas = 1
            )
            GRUPOS_APROVEITAMENTO_MANUAL.forEach { grupo ->
                if (grupo.subGrupos.size == 1 && grupo.subGrupos[0].titulo == null) {
                    Column {
                        CelulaGrade(
                            grupo.titulo,
                            largura = grupo.totalColunas * LARGURA_COL,
                            altura = ALTURA_HEADER_GRUPO,
                            negrito = true,
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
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
                                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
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
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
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
                                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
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
                                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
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

        // ── Linha de dados (tudo editável, exceto campos calculados) ──
        Row {
            CelulaGrade(
                nomeTurma,
                largura = LARGURA_ROTULO,
                altura = ALTURA_DADOS,
                tamanhoFonte = 11,
                maxLinhas = 1
            )
            // Matriculados
            CelulaEditavel(dados.matM, largura = LARGURA_COL) { onDadosChange(dados.copy(matM = it)) }
            CelulaEditavel(dados.matHM, largura = LARGURA_COL) { onDadosChange(dados.copy(matHM = it)) }
            // Entradas
            CelulaEditavel(dados.entM, largura = LARGURA_COL) { onDadosChange(dados.copy(entM = it)) }
            CelulaEditavel(dados.entHM, largura = LARGURA_COL) { onDadosChange(dados.copy(entHM = it)) }
            // Total (calculado)
            CelulaGrade(dados.totalM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(dados.totalHM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            // Desistentes
            CelulaEditavel(dados.desM, largura = LARGURA_COL) { onDadosChange(dados.copy(desM = it)) }
            CelulaEditavel(dados.desHM, largura = LARGURA_COL) { onDadosChange(dados.copy(desHM = it)) }
            // Transferidos
            CelulaEditavel(dados.transM, largura = LARGURA_COL) { onDadosChange(dados.copy(transM = it)) }
            CelulaEditavel(dados.transHM, largura = LARGURA_COL) { onDadosChange(dados.copy(transHM = it)) }
            // Outros
            CelulaEditavel(dados.outrosM, largura = LARGURA_COL) { onDadosChange(dados.copy(outrosM = it)) }
            CelulaEditavel(dados.outrosHM, largura = LARGURA_COL) { onDadosChange(dados.copy(outrosHM = it)) }
            // Total saídas (calculado)
            CelulaGrade(dados.totalSaidasM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(dados.totalSaidasHM.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            // Avaliados
            CelulaEditavel(dados.avalM, largura = LARGURA_COL) { onDadosChange(dados.copy(avalM = it)) }
            CelulaEditavel(dados.avalHM, largura = LARGURA_COL) { onDadosChange(dados.copy(avalHM = it)) }
            // Positivos
            CelulaEditavel(dados.posM, largura = LARGURA_COL) { onDadosChange(dados.copy(posM = it)) }
            CelulaEditavel(dados.posHM, largura = LARGURA_COL) { onDadosChange(dados.copy(posHM = it)) }
            // Percentagens (calculadas)
            CelulaGrade("${dados.percRelM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
            CelulaGrade("${dados.percRelHM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
            CelulaGrade("${dados.percFimM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
            CelulaGrade("${dados.percFimHM()}%", largura = LARGURA_COL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
        }

        // ── Linha Totais (igual à linha de dados — para mapa de escola com várias turmas) ──
        val fundoTotais = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        Row {
            CelulaGrade("Totais", largura = LARGURA_ROTULO, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            listOf(
                dados.matM, dados.matHM, dados.entM, dados.entHM,
                dados.totalM, dados.totalHM,
                dados.desM, dados.desHM, dados.transM, dados.transHM, dados.outrosM, dados.outrosHM,
                dados.totalSaidasM, dados.totalSaidasHM,
                dados.avalM, dados.avalHM, dados.posM, dados.posHM
            ).forEach { v ->
                CelulaGrade(v.toString(), largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            }
            listOf("${dados.percRelM()}%", "${dados.percRelHM()}%", "${dados.percFimM()}%", "${dados.percFimHM()}%").forEach { v ->
                CelulaGrade(v, largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 11, maxLinhas = 1)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tabela 2 — Resultado de Avaliação (manual)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TabelaResultadoManual(
    disciplinas: List<DisciplinaManual>,
    nomeTurma: String,
    onNomeChange: (Int, String) -> Unit,
    onValorChange: (Int, DisciplinaManual) -> Unit
) {
    if (disciplinas.isEmpty()) return

    val totalAvalM = disciplinas.sumOf { it.avalM }
    val totalAvalHM = disciplinas.sumOf { it.avalHM }
    val totalPosM = disciplinas.sumOf { it.posM }
    val totalPosHM = disciplinas.sumOf { it.posHM }

    val scrollState = rememberScrollState()
    val alturaTotalHeader = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        // ── Cabeçalho ──
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade("Turma", largura = LARGURA_ROTULO_TURMA, altura = alturaTotalHeader, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            disciplinas.forEachIndexed { idx, d ->
                GrupoCabecalhoResultadoManual(
                    nome = d.nome,
                    larguraNome = 4 * LARGURA_SUBCOL,
                    onNomeChange = { onNomeChange(idx, it) }
                )
            }
            GrupoCabecalhoResultadoFixo("Geral")
        }

        // ── Linha de dados ──
        Row {
            CelulaGrade(nomeTurma, largura = LARGURA_ROTULO_TURMA, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
            disciplinas.forEachIndexed { idx, d ->
                CelulaEditavel(d.avalM, largura = LARGURA_SUBCOL) { onValorChange(idx, d.copy(avalM = it)) }
                CelulaEditavel(d.avalHM, largura = LARGURA_SUBCOL) { onValorChange(idx, d.copy(avalHM = it)) }
                CelulaEditavel(d.posM, largura = LARGURA_SUBCOL) { onValorChange(idx, d.copy(posM = it)) }
                CelulaEditavel(d.posHM, largura = LARGURA_SUBCOL) { onValorChange(idx, d.copy(posHM = it)) }
            }
            CelulaGrade(totalAvalM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(totalAvalHM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(totalPosM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(totalPosHM.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
        }

        // ── Linha Totais ──
        val fundoTotais = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        Row {
            CelulaGrade("Totais", largura = LARGURA_ROTULO_TURMA, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            disciplinas.forEach { d ->
                listOf(d.avalM, d.avalHM, d.posM, d.posHM).forEach { v ->
                    CelulaGrade(v.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
                }
            }
            listOf(totalAvalM, totalAvalHM, totalPosM, totalPosHM).forEach { v ->
                CelulaGrade(v.toString(), largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotais, tamanhoFonte = 12, maxLinhas = 1)
            }
        }
    }
}

/** Cabeçalho de disciplina com nome editável (Tabela 2 manual). */
@Composable
private fun GrupoCabecalhoResultadoManual(
    nome: String,
    larguraNome: Int,
    onNomeChange: (String) -> Unit
) {
    val alturaTotalHeader = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB
    Column {
        CelulaTextoEditavel(
            valor = nome,
            largura = larguraNome,
            altura = ALTURA_HEADER_GRUPO,
            onValorChange = onNomeChange
        )
        Row {
            CelulaGrade(
                "Avaliados", largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10, maxLinhas = 1
            )
            CelulaGrade(
                "N° de Positivas", largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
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
                "Avaliados", largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10, maxLinhas = 1
            )
            CelulaGrade(
                "N° de Positivas", largura = 2 * LARGURA_SUBCOL, altura = ALTURA_HEADER_SUB,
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
// Tabela 3 — Nível de Cumprimento (manual, todas as classes e disciplinas editáveis)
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
        val novasLinhas = dados.linhas.map { l ->
            l.copy(porClasse = l.porClasse.toMutableList())
        }.toMutableList()
        val linha = novasLinhas[linhaIndex]
        val atual = linha.porClasse.getOrElse(classeIndex) { ApAd() }
        val novaCelula = ApAd(ap = novoAp ?: atual.ap, ad = novoAd ?: atual.ad)
        linha.porClasse[classeIndex] = novaCelula
        onCelulaChange(NivelCumprimento(novasLinhas), linhaIndex, classeIndex, novaCelula.ap, novaCelula.ad)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        // ── Cabeçalho ──
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade("Classes", largura = LARGURA_ROTULO_DISC, altura = alturaTotalHeaderNivel, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            classesVisiveis.forEachIndexed { classeIndex, nomeClasse ->
                Column {
                    CelulaTextoEditavel(
                        valor = nomeClasse,
                        largura = 3 * LARGURA_SUBCOL_NIVEL,
                        altura = ALTURA_HEADER_GRUPO,
                        negrito = true,
                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        tamanhoFonte = 10,
                        placeholder = "Classe",
                        onValorChange = { novoNome -> onNomeClasseChange(classeIndex, novoNome) }
                    )
                    Row {
                        listOf("AP", "AD", "%").forEach { sub ->
                            CelulaGrade(
                                sub, largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_SUB,
                                negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                tamanhoFonte = 10, maxLinhas = 1
                            )
                        }
                    }
                }
            }
            // Coluna Total
            Column {
                CelulaGrade(
                    "Total", largura = 3 * LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_GRUPO,
                    negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    tamanhoFonte = 10, maxLinhas = 1
                )
                Row {
                    listOf("AP", "AD", "%").forEach { sub ->
                        CelulaGrade(
                            sub, largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_SUB,
                            negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            tamanhoFonte = 10, maxLinhas = 1
                        )
                    }
                }
            }
        }

        // ── Linhas de dados (todas editáveis) ──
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
                    CelulaGrade("${par.percentual()}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
                }
                // Total da linha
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

        // ── Linha Total (soma de todas as disciplinas) ──
        val fundoTotal = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        Row {
            CelulaGrade("Total", largura = LARGURA_ROTULO_DISC, altura = ALTURA_DADOS, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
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
            "AP – Aulas Planificadas · AD – Aulas Dadas · % – Percentagem Positiva",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Geração de PDF — mesma estrutura do MapasScreen, dados vêm do estado manual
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
                val nomeTrimestre = when (config.trimestre) {
                    1 -> "1º Trimestre"; 2 -> "2º Trimestre"; else -> "3º Trimestre"
                }
                val fTitulo = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, BaseColor.BLACK)
                val fSub = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, BaseColor.BLACK)
                val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
                val fM = Font(Font.FontFamily.HELVETICA, 6.5f, Font.BOLD, BaseColor.BLACK)
                val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)
                val fD = Font(Font.FontFamily.HELVETICA, 7f, Font.NORMAL, BaseColor.BLACK)
                val fDB = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)

                fun cell(
                    texto: String, font: Font,
                    colspan: Int = 1, rowspan: Int = 1,
                    align: Int = Element.ALIGN_CENTER
                ) = PdfPCell(Phrase(texto, font)).apply {
                    horizontalAlignment = align
                    verticalAlignment = Element.ALIGN_MIDDLE
                    this.colspan = colspan; this.rowspan = rowspan
                    setPadding(3f); backgroundColor = BaseColor.WHITE
                    borderWidth = 0.5f; borderColor = BaseColor.BLACK
                }

                // ── Tabela 1: Aproveitamento Pedagógico ──
                Paragraph("MAPA DE APROVEITAMENTO PEDAGÓGICO", fTitulo).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 4f; document.add(this)
                }
                Paragraph("Turma: ${config.nomeTurma}   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 10f; document.add(this)
                }

                val tbl1 = PdfPTable(23).apply {
                    widthPercentage = 100f
                    setWidths(floatArrayOf(8f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f, 4f, 4f, 4f, 4f))
                }
                // Cabeçalho
                tbl1.addCell(cell("Classe", fH, rowspan = 3))
                tbl1.addCell(cell("Alunos Matriculados Até 03/03", fM, colspan = 2))
                tbl1.addCell(cell("Entradas depois de 3/3", fM, colspan = 2))
                tbl1.addCell(cell("Total", fM, colspan = 2))
                tbl1.addCell(cell("Saídas depois de 03/03", fM, colspan = 10))
                tbl1.addCell(cell("Positivos", fM, colspan = 2))
                tbl1.addCell(cell("Percentagem", fM, colspan = 4))

                tbl1.addCell(cell("", fS, colspan = 6))
                tbl1.addCell(cell("Desistentes", fM, colspan = 2))
                tbl1.addCell(cell("Transferidos", fM, colspan = 2))
                tbl1.addCell(cell("Outros casos", fM, colspan = 2))
                tbl1.addCell(cell("Total", fM, colspan = 2))
                tbl1.addCell(cell("Avaliados no fim", fM, colspan = 2))
                tbl1.addCell(cell("", fS, colspan = 2))
                tbl1.addCell(cell("Em Rel. 3/3", fM, colspan = 2))
                tbl1.addCell(cell("Em Relec ao fim", fM, colspan = 2))

                listOf("M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM","M","HM").forEach {
                    tbl1.addCell(cell(it, fS))
                }
                // Dados
                fun addLinhaAprov(nome: String, f: Font, a: AproveitamentoManual) {
                    tbl1.addCell(cell(nome, f, align = Element.ALIGN_LEFT))
                    listOf(a.matM, a.matHM, a.entM, a.entHM, a.totalM, a.totalHM,
                        a.desM, a.desHM, a.transM, a.transHM, a.outrosM, a.outrosHM,
                        a.totalSaidasM, a.totalSaidasHM, a.avalM, a.avalHM, a.posM, a.posHM
                    ).forEach { tbl1.addCell(cell(it.toString(), f)) }
                    listOf("${a.percRelM()}%","${a.percRelHM()}%","${a.percFimM()}%","${a.percFimHM()}%").forEach {
                        tbl1.addCell(cell(it, f))
                    }
                }
                addLinhaAprov(config.nomeTurma, fD, aproveitamento)
                addLinhaAprov("TOTAIS", fDB, aproveitamento)
                document.add(tbl1)

                document.add(Paragraph("\n"))

                // ── Tabela 2: Resultado de Avaliação ──
                Paragraph("RESULTADO DE AVALIAÇÃO", fTitulo).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 4f; document.add(this)
                }
                Paragraph("Turma: ${config.nomeTurma}   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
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
                tbl2.addCell(cell("TURMA", fH, rowspan = 3))
                disciplinas.forEach { d -> tbl2.addCell(cell(d.nome.uppercase(), fH, colspan = 4)) }
                tbl2.addCell(cell("GERAL", fH, colspan = 4))

                repeat(disciplinas.size + 1) {
                    tbl2.addCell(cell("Avaliados", fH, colspan = 2))
                    tbl2.addCell(cell("N° de Positivas", fH, colspan = 2))
                }
                repeat(disciplinas.size + 1) {
                    listOf("M","HM","M","HM").forEach { tbl2.addCell(cell(it, fS)) }
                }

                fun addLinhaResult(nome: String, f: Font) {
                    tbl2.addCell(cell(nome, f, align = Element.ALIGN_LEFT))
                    disciplinas.forEach { d ->
                        listOf(d.avalM, d.avalHM, d.posM, d.posHM).forEach { tbl2.addCell(cell(it.toString(), f)) }
                    }
                    tbl2.addCell(cell(disciplinas.sumOf { it.avalM }.toString(), f))
                    tbl2.addCell(cell(disciplinas.sumOf { it.avalHM }.toString(), f))
                    tbl2.addCell(cell(disciplinas.sumOf { it.posM }.toString(), f))
                    tbl2.addCell(cell(disciplinas.sumOf { it.posHM }.toString(), f))
                }
                addLinhaResult(config.nomeTurma, fD)
                addLinhaResult("TOTAIS", fDB)
                document.add(tbl2)

                // ── Tabela 3: Nível de Cumprimento ──
                if (nivelCumprimento.linhas.isNotEmpty()) {
                    document.add(Paragraph("\n"))
                    Paragraph("NÍVEL DE CUMPRIMENTO DE PROGRAMAS DE ENSINO", fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f; document.add(this)
                    }
                    Paragraph("Turma: ${config.nomeTurma}   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f; document.add(this)
                    }

                    val nc = config.numClasses
                    val numCols3 = 1 + (nc + 1) * 3
                    val tbl3 = PdfPTable(numCols3).apply {
                        widthPercentage = 100f
                        val w = FloatArray(numCols3); w[0] = 8f
                        for (i in 1 until numCols3) w[i] = 4f
                        setWidths(w)
                    }
                    tbl3.addCell(cell("CLASSES", fH, colspan = 1, rowspan = 2))
                    config.nomesClasses.take(nc).forEach { n -> tbl3.addCell(cell(n.uppercase(), fH, colspan = 3)) }
                    tbl3.addCell(cell("TOTAL", fH, colspan = 3))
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
                        val pT = if (apT <= 0) "0.0" else { val v = adT*100.0/apT; if (v>=99.95) "100" else String.format("%.1f",v) }
                        tbl3.addCell(cell(apT.toString(), fD))
                        tbl3.addCell(cell(adT.toString(), fD))
                        tbl3.addCell(cell("$pT%", fD))
                    }

                    // Linha total
                    tbl3.addCell(cell("Total", fDB, align = Element.ALIGN_LEFT))
                    for (ci in 0 until nc) {
                        val apC = nivelCumprimento.linhas.sumOf { it.porClasse.getOrElse(ci) { ApAd() }.ap }
                        val adC = nivelCumprimento.linhas.sumOf { it.porClasse.getOrElse(ci) { ApAd() }.ad }
                        val pC = if (apC <= 0) "0.0" else { val v = adC*100.0/apC; if (v>=99.95) "100" else String.format("%.1f",v) }
                        tbl3.addCell(cell(apC.toString(), fDB))
                        tbl3.addCell(cell(adC.toString(), fDB))
                        tbl3.addCell(cell("$pC%", fDB))
                    }
                    val apG = nivelCumprimento.linhas.sumOf { l -> (0 until nc).sumOf { l.porClasse.getOrElse(it) { ApAd() }.ap } }
                    val adG = nivelCumprimento.linhas.sumOf { l -> (0 until nc).sumOf { l.porClasse.getOrElse(it) { ApAd() }.ad } }
                    val pG = if (apG <= 0) "0.0" else { val v = adG*100.0/apG; if (v>=99.95) "100" else String.format("%.1f",v) }
                    tbl3.addCell(cell(apG.toString(), fDB))
                    tbl3.addCell(cell(adG.toString(), fDB))
                    tbl3.addCell(cell("$pG%", fDB))
                    document.add(tbl3)

                    Paragraph("AP - Aulas Planificadas;  AD - Aulas Dadas;  % - Percentagem Positiva.", fSub).apply {
                        spacingBefore = 6f; document.add(this)
                    }
                }

                document.close()
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "PDF gerado com sucesso.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
