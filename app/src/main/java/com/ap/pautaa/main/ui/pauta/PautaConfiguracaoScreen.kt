package com.ap.pautaa.main.ui.pauta

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R

enum class SubTelaConfiguracao {
    PRINCIPAL,
    PARAMETROS_NOTAS,          // CARD 1
    DISCIPLINAS_OBRIGATORIAS,  // CARD 2
    FORMATACAO_WORD_FOLHA      // CARD 3
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PautaConfiguracaoScreen(
    tituloPauta: String,
    disciplinasTurma: List<String> = emptyList(),
    onBack: () -> Unit,
    onSubTelaChange: (SubTelaConfiguracao) -> Unit = {},
    onGuardarEBaixar: (ConfiguracaoPauta) -> Unit
) {
    val context = LocalContext.current
    var configAtual by remember { mutableStateOf(PautaSettingsPrefs.carregarConfiguracao(context)) }
    var subTelaAtual by remember { mutableStateOf(SubTelaConfiguracao.PRINCIPAL) }

    val listaDisciplinasReais = remember(disciplinasTurma) {
        if (disciplinasTurma.isNotEmpty()) {
            disciplinasTurma
        } else {
            listOf("Português", "Matemática", "Inglês", "Física", "Química", "Geografia", "História", "Biologia")
        }
    }

    LaunchedEffect(subTelaAtual) {
        onSubTelaChange(subTelaAtual)
    }

    BackHandler(enabled = subTelaAtual != SubTelaConfiguracao.PRINCIPAL) {
        subTelaAtual = SubTelaConfiguracao.PRINCIPAL
    }

    fun salvarConfig(novaConfig: ConfiguracaoPauta) {
        configAtual = novaConfig
        PautaSettingsPrefs.guardarConfiguracao(context, novaConfig)
        Toast.makeText(context, "Configurações salvas com sucesso!", Toast.LENGTH_SHORT).show()
        subTelaAtual = SubTelaConfiguracao.PRINCIPAL
    }

    AnimatedContent(
        targetState = subTelaAtual,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "subtela_config"
    ) { tela ->
        when (tela) {
            SubTelaConfiguracao.PRINCIPAL -> TelaPrincipalConfiguracao(
                config = configAtual,
                onAbrirSubTela = { subTelaAtual = it }
            )

            SubTelaConfiguracao.PARAMETROS_NOTAS -> SubTelaParametrosNotas(
                configInicial = configAtual,
                disciplinas = listaDisciplinasReais,
                onSalvar = { salvarConfig(it) }
            )

            SubTelaConfiguracao.DISCIPLINAS_OBRIGATORIAS -> SubTelaDisciplinasObrigatorias(
                configInicial = configAtual,
                disciplinas = listaDisciplinasReais,
                onSalvar = { salvarConfig(it) }
            )

            SubTelaConfiguracao.FORMATACAO_WORD_FOLHA -> SubTelaFormatacaoWordFolha(
                configInicial = configAtual,
                onSalvar = { salvarConfig(it) }
            )
        }
    }
}

// ── TELA PRINCIPAL (EXACTAMENTE 3 CARDS RESUMIDOS) ─────────────────────────────
@Composable
private fun TelaPrincipalConfiguracao(
    config: ConfiguracaoPauta,
    onAbrirSubTela: (SubTelaConfiguracao) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // CARD 1: PARÂMETROS, ESTATÍSTICA & MÉDIAS MÍNIMAS
        CardConfiguracaoItem(
            icone = Icons.Default.Analytics,
            titulo = "1. Parâmetros & Notas Mínimas",
            subtitulo = "Estatísticas, critério de avaliação (${stringResource(config.criterioAvaliado.labelResId)}) e médias mínimas de passagem/secção",
            onClick = { onAbrirSubTela(SubTelaConfiguracao.PARAMETROS_NOTAS) }
        )

        // CARD 2: DISCIPLINAS OBRIGATÓRIAS DA TURMA
        CardConfiguracaoItem(
            icone = Icons.Default.Book,
            titulo = "2. Disciplinas Obrigatórias",
            subtitulo = if (config.disciplinasObrigatoriasAdmissao.isNotEmpty()) {
                "${config.disciplinasObrigatoriasAdmissao.size} disciplinas obrigatórias para admissão"
            } else "Nenhuma disciplina obrigatória selecionada",
            onClick = { onAbrirSubTela(SubTelaConfiguracao.DISCIPLINAS_OBRIGATORIAS) }
        )

        // CARD 3: FORMATAÇÃO WORD & FORMATO DA FOLHA
        CardConfiguracaoItem(
            icone = Icons.Default.TextFields,
            titulo = "3. Formatação Word & Papel",
            subtitulo = "Fonte ${config.tamanhoFonteWord}pt | Espaçamento ${config.espacamentoLinhasWord} | Folha ${config.formatoFolha}",
            onClick = { onAbrirSubTela(SubTelaConfiguracao.FORMATACAO_WORD_FOLHA) }
        )

        Spacer(Modifier.height(24.dp))
    }
}

// ── SUB-TELA 1: PARÂMETROS, ESTATÍSTICA & MÉDIAS MÍNIMAS ────────────────────────
@Composable
private fun SubTelaParametrosNotas(
    configInicial: ConfiguracaoPauta,
    disciplinas: List<String>,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var anexar by remember { mutableStateOf(configInicial.anexarEstatistica) }
    var criterio by remember { mutableStateOf(configInicial.criterioAvaliado) }

    var notaLetrasText by remember { mutableStateOf(configInicial.notaMinimaLetras.toString()) }
    var notaCienciasText by remember { mutableStateOf(configInicial.notaMinimaCiencias.toString()) }
    var notaPassagemText by remember { mutableStateOf(configInicial.notaMinimaPassagemClasse.toString()) }
    var incluirAreas by remember { mutableStateOf(configInicial.incluirAreasLetrasCiencias) }

    val mapaNotas = remember {
        mutableStateMapOf<String, String>().apply {
            disciplinas.forEach { disc ->
                val v = configInicial.notasMinimasPorDisciplina[disc] ?: 10f
                put(disc, v.toString())
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // ESTATÍSTICAS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { anexar = !anexar }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.anexar_tabela_estatistica_check),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Switch(checked = anexar, onCheckedChange = { anexar = it })
        }

        if (anexar) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.criterio_avaliados_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))

            CriterioAvaliadoEstatistica.entries.forEach { op ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { criterio = op }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = criterio == op, onClick = { criterio = op })
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(op.labelResId), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        // MÉDIAS MÍNIMAS
        Text("Médias Mínimas de Aprovação / Passagem:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = notaLetrasText,
            onValueChange = { notaLetrasText = it },
            label = { Text(stringResource(R.string.nota_minima_letras_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = notaCienciasText,
            onValueChange = { notaCienciasText = it },
            label = { Text(stringResource(R.string.nota_minima_ciencias_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = notaPassagemText,
            onValueChange = { notaPassagemText = it },
            label = { Text(stringResource(R.string.nota_minima_passagem_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { incluirAreas = !incluirAreas }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.exibir_areas_letras_ciencias), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = incluirAreas, onCheckedChange = { incluirAreas = it })
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        // NOTAS MÍNIMAS POR DISCIPLINA
        Text(stringResource(R.string.nota_minima_por_disciplina_label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        disciplinas.forEach { disc ->
            val valAtual = mapaNotas[disc] ?: "10"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(disc, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    value = valAtual,
                    onValueChange = { mapaNotas[disc] = it },
                    label = { Text(stringResource(R.string.nota_minima_curto)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(110.dp)
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                val nL = notaLetrasText.replace(",", ".").toFloatOrNull() ?: 10f
                val nC = notaCienciasText.replace(",", ".").toFloatOrNull() ?: 10f
                val nP = notaPassagemText.replace(",", ".").toFloatOrNull() ?: 10f

                val mapaRes = mutableMapOf<String, Float>()
                mapaNotas.forEach { (d, txt) ->
                    val v = txt.replace(",", ".").toFloatOrNull()
                    if (v != null) mapaRes[d] = v
                }

                onSalvar(
                    configInicial.copy(
                        anexarEstatistica = anexar,
                        criterioAvaliado = criterio,
                        notaMinimaLetras = nL,
                        notaMinimaCiencias = nC,
                        notaMinimaPassagemClasse = nP,
                        incluirAreasLetrasCiencias = incluirAreas,
                        notasMinimasPorDisciplina = mapaRes
                    )
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.salvar_configuracoes), fontWeight = FontWeight.Bold)
        }
    }
}

// ── SUB-TELA 2: DISCIPLINAS OBRIGATÓRIAS DA TURMA PARA ADMISSÃO ───────────────
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubTelaDisciplinasObrigatorias(
    configInicial: ConfiguracaoPauta,
    disciplinas: List<String>,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var seleccionadas by remember { mutableStateOf(configInicial.disciplinasObrigatoriasAdmissao.toSet()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.selecione_disciplinas_obrigatorias_sub),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { seleccionadas = disciplinas.toSet() }) {
                Text("Selecionar Todas", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { seleccionadas = emptySet() }) {
                Text("Limpar (Nenhuma)", color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(12.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            disciplinas.forEach { disc ->
                val sel = disc in seleccionadas
                FilterChip(
                    selected = sel,
                    onClick = {
                        seleccionadas = if (sel) seleccionadas - disc else seleccionadas + disc
                    },
                    label = { Text(disc, fontWeight = FontWeight.Medium) },
                    leadingIcon = {
                        if (sel) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(24.dp))

        Button(
            onClick = { onSalvar(configInicial.copy(disciplinasObrigatoriasAdmissao = seleccionadas)) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.salvar_configuracoes), fontWeight = FontWeight.Bold)
        }
    }
}

// ── SUB-TELA 3: FORMATAÇÃO WORD & FORMATO DA FOLHA ────────────────────────────
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubTelaFormatacaoWordFolha(
    configInicial: ConfiguracaoPauta,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var tamanhoFonte by remember { mutableIntStateOf(configInicial.tamanhoFonteWord) }
    var espacamentoWord by remember { mutableStateOf(configInicial.espacamentoLinhasWord) }
    var abreviarMeio by remember { mutableStateOf(configInicial.abreviarNomesMeio) }
    var maiusculas by remember { mutableStateOf(configInicial.nomesEmMaiusculas) }
    var formato by remember { mutableStateOf(configInicial.formatoFolha) }

    val listaTamanhosWord = listOf(10, 11, 12, 14, 16)
    val listaEspacamentosWord = listOf("1,0", "1,15", "1,5", "2,0", "2,5", "3,0")

    val nomeDemo = remember(abreviarMeio, maiusculas) {
        val base = if (abreviarMeio) "Mário A. B. Macuácua" else "Mário António Bamba Macuácua"
        if (maiusculas) base.uppercase() else base
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // 1. TAMANHO DA FONTE WORD (FOTO 1: 10, 11, 12, 14, 16)
        Text(
            text = "Tamanho da Fonte (Estilo Word - Foto 1):",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listaTamanhosWord.forEach { sz ->
                FilterChip(
                    selected = tamanhoFonte == sz,
                    onClick = { tamanhoFonte = sz },
                    label = { Text("${sz}pt", fontWeight = FontWeight.Bold) }
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider()
        Spacer(Modifier.height(14.dp))

        // 2. ESPAÇAMENTO DE LINHAS WORD (FOTO 2: 1,0; 1,15; 1,5; 2,0; 2,5; 3,0)
        Text(
            text = "Espaçamento de Linhas (Estilo Word - Foto 2):",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listaEspacamentosWord.forEach { esp ->
                FilterChip(
                    selected = espacamentoWord == esp,
                    onClick = { espacamentoWord = esp },
                    label = { Text(esp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // CARD PREVIEW DEMONSTRATIVO COM NOME AFRICANO
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Demonstração do Nome na Pauta:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                // Renderiza o nome em 3 linhas com o espaçamento simulado do Word
                val padVert = when (espacamentoWord) {
                    "1,0" -> 2.dp
                    "1,15" -> 5.dp
                    "1,5" -> 9.dp
                    "2,0" -> 14.dp
                    "2,5" -> 18.dp
                    else -> 22.dp
                }

                listOf("1. $nomeDemo", "2. Teresa M. A. Cossa", "3. Armando R. Mucavel").forEach { nomeItem ->
                    Text(
                        text = nomeItem,
                        fontSize = (tamanhoFonte + 2).sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = padVert)
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider()
        Spacer(Modifier.height(14.dp))

        // SWITCH: ABREVIAR NOMES DO MEIO
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { abreviarMeio = !abreviarMeio }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.abreviar_nomes_meio_label),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
            }
            Switch(checked = abreviarMeio, onCheckedChange = { abreviarMeio = it })
        }

        Spacer(Modifier.height(8.dp))

        // SWITCH: ESCREVER TODOS OS NOMES EM MAIÚSCULAS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { maiusculas = !maiusculas }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nomes_em_maiusculas_label),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
            }
            Switch(checked = maiusculas, onCheckedChange = { maiusculas = it })
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider()
        Spacer(Modifier.height(14.dp))

        // FORMATO DO PAPEL
        Text(
            text = stringResource(R.string.formato_da_folha_label),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("A2", "A3", "A4").forEach { fmt ->
                FilterChip(
                    selected = formato == fmt,
                    onClick = { formato = fmt },
                    label = { Text(fmt, fontWeight = FontWeight.Bold) }
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = {
                onSalvar(
                    configInicial.copy(
                        tamanhoFonteWord = tamanhoFonte,
                        espacamentoLinhasWord = espacamentoWord,
                        abreviarNomesMeio = abreviarMeio,
                        nomesEmMaiusculas = maiusculas,
                        formatoFolha = formato
                    )
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.salvar_configuracoes), fontWeight = FontWeight.Bold)
        }
    }
}

// ── CARD ITEM PARA A LISTA PRINCIPAL (EXACTAMENTE 3 CARDS) ─────────────────────
@Composable
private fun CardConfiguracaoItem(
    icone: ImageVector,
    titulo: String,
    subtitulo: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitulo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
