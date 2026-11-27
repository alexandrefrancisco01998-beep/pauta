package com.ap.pautaa.main.ui.pauta

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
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
import com.ap.pautaa.R

enum class SubTelaConfiguracao {
    PRINCIPAL,
    ESTATISTICA,
    NOTAS_SECAO,
    DISCIPLINAS_OBRIGATORIAS,
    NOTAS_DISCIPLINA,
    FORMATO_PAPEL
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PautaConfiguracaoScreen(
    tituloPauta: String,
    disciplinasTurma: List<String> = emptyList(),
    onBack: () -> Unit,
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

    BackHandler(enabled = subTelaAtual != SubTelaConfiguracao.PRINCIPAL) {
        subTelaAtual = SubTelaConfiguracao.PRINCIPAL
    }

    fun salvarConfig(novaConfig: ConfiguracaoPauta) {
        configAtual = novaConfig
        PautaSettingsPrefs.guardarConfiguracao(context, novaConfig)
        Toast.makeText(context, "Configuração salva com sucesso!", Toast.LENGTH_SHORT).show()
        subTelaAtual = SubTelaConfiguracao.PRINCIPAL
    }

    AnimatedContent(
        targetState = subTelaAtual,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "subtela_config"
    ) { tela ->
        when (tela) {
            SubTelaConfiguracao.PRINCIPAL -> TelaPrincipalConfiguracao(
                tituloPauta = tituloPauta,
                config = configAtual,
                disciplinas = listaDisciplinasReais,
                onBack = onBack,
                onAbrirSubTela = { subTelaAtual = it }
            )

            SubTelaConfiguracao.ESTATISTICA -> SubTelaEstatistica(
                configInicial = configAtual,
                onBack = { subTelaAtual = SubTelaConfiguracao.PRINCIPAL },
                onSalvar = { salvarConfig(it) }
            )

            SubTelaConfiguracao.NOTAS_SECAO -> SubTelaNotasSecao(
                configInicial = configAtual,
                onBack = { subTelaAtual = SubTelaConfiguracao.PRINCIPAL },
                onSalvar = { salvarConfig(it) }
            )

            SubTelaConfiguracao.DISCIPLINAS_OBRIGATORIAS -> SubTelaDisciplinasObrigatorias(
                configInicial = configAtual,
                disciplinas = listaDisciplinasReais,
                onBack = { subTelaAtual = SubTelaConfiguracao.PRINCIPAL },
                onSalvar = { salvarConfig(it) }
            )

            SubTelaConfiguracao.NOTAS_DISCIPLINA -> SubTelaNotasDisciplina(
                configInicial = configAtual,
                disciplinas = listaDisciplinasReais,
                onBack = { subTelaAtual = SubTelaConfiguracao.PRINCIPAL },
                onSalvar = { salvarConfig(it) }
            )

            SubTelaConfiguracao.FORMATO_PAPEL -> SubTelaFormatoPapel(
                configInicial = configAtual,
                onBack = { subTelaAtual = SubTelaConfiguracao.PRINCIPAL },
                onSalvar = { salvarConfig(it) }
            )
        }
    }
}

// ── TELA PRINCIPAL (LISTA DE CARDS ESTILO CONFIGURAÇÕES DO CELULAR) ───────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TelaPrincipalConfiguracao(
    tituloPauta: String,
    config: ConfiguracaoPauta,
    disciplinas: List<String>,
    onBack: () -> Unit,
    onAbrirSubTela: (SubTelaConfiguracao) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.definicoes_da_pauta_titulo),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tituloPauta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.voltar)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // CARD 1: ESTATÍSTICA
            CardConfiguracaoItem(
                icone = Icons.Default.Analytics,
                titulo = stringResource(R.string.tabela_de_estatistica_titulo),
                subtitulo = if (config.anexarEstatistica) "Anexo ativado (${stringResource(config.criterioAvaliado.labelResId)})" else "Tabela de estatística desativada",
                onClick = { onAbrirSubTela(SubTelaConfiguracao.ESTATISTICA) }
            )

            // CARD 2: ADMISSÃO E NOTAS MÍNIMAS
            CardConfiguracaoItem(
                icone = Icons.Default.FilterList,
                titulo = stringResource(R.string.secao_admissao_nota_minima),
                subtitulo = "Letras: ${config.notaMinimaLetras} v. | Ciências: ${config.notaMinimaCiencias} v.",
                onClick = { onAbrirSubTela(SubTelaConfiguracao.NOTAS_SECAO) }
            )

            // CARD 3: DISCIPLINAS OBRIGATÓRIAS
            CardConfiguracaoItem(
                icone = Icons.Default.Book,
                titulo = stringResource(R.string.disciplinas_obrigatorias_admissao_titulo),
                subtitulo = if (config.disciplinasObrigatoriasAdmissao.isNotEmpty()) {
                    "${config.disciplinasObrigatoriasAdmissao.size} disciplinas obrigatórias"
                } else "Nenhuma disciplina selecionada",
                onClick = { onAbrirSubTela(SubTelaConfiguracao.DISCIPLINAS_OBRIGATORIAS) }
            )

            // CARD 4: NOTAS MÍNIMAS POR DISCIPLINA
            CardConfiguracaoItem(
                icone = Icons.Default.School,
                titulo = stringResource(R.string.nota_minima_por_disciplina_label),
                subtitulo = "Ajustar nota mínima para cada disciplina da turma",
                onClick = { onAbrirSubTela(SubTelaConfiguracao.NOTAS_DISCIPLINA) }
            )

            // CARD 5: FORMATO DA FOLHA
            CardConfiguracaoItem(
                icone = Icons.Default.FormatSize,
                titulo = stringResource(R.string.formato_da_folha_label),
                subtitulo = "Formato selecionado: ${config.formatoFolha}",
                onClick = { onAbrirSubTela(SubTelaConfiguracao.FORMATO_PAPEL) }
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ── SUB-TELA 1: ESTATÍSTICA & CRITÉRIOS ─────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubTelaEstatistica(
    configInicial: ConfiguracaoPauta,
    onBack: () -> Unit,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var anexar by remember { mutableStateOf(configInicial.anexarEstatistica) }
    var criterio by remember { mutableStateOf(configInicial.criterioAvaliado) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tabela_de_estatistica_titulo), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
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
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.criterio_avaliados_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))

                CriterioAvaliadoEstatistica.entries.forEach { op ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { criterio = op }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = criterio == op, onClick = { criterio = op })
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(op.labelResId), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { onSalvar(configInicial.copy(anexarEstatistica = anexar, criterioAvaliado = criterio)) },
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
}

// ── SUB-TELA 2: NOTAS MÍNIMAS POR SECÇÃO (LETRAS & CIÊNCIAS) ─────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubTelaNotasSecao(
    configInicial: ConfiguracaoPauta,
    onBack: () -> Unit,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var notaLetrasText by remember { mutableStateOf(configInicial.notaMinimaLetras.toString()) }
    var notaCienciasText by remember { mutableStateOf(configInicial.notaMinimaCiencias.toString()) }
    var incluirAreas by remember { mutableStateOf(configInicial.incluirAreasLetrasCiencias) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.secao_admissao_nota_minima), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = notaLetrasText,
                onValueChange = { notaLetrasText = it },
                label = { Text(stringResource(R.string.nota_minima_letras_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = notaCienciasText,
                onValueChange = { notaCienciasText = it },
                label = { Text(stringResource(R.string.nota_minima_ciencias_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { incluirAreas = !incluirAreas }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.exibir_areas_letras_ciencias),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(checked = incluirAreas, onCheckedChange = { incluirAreas = it })
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    val nL = notaLetrasText.replace(",", ".").toFloatOrNull() ?: 10f
                    val nC = notaCienciasText.replace(",", ".").toFloatOrNull() ?: 10f
                    onSalvar(configInicial.copy(notaMinimaLetras = nL, notaMinimaCiencias = nC, incluirAreasLetrasCiencias = incluirAreas))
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
}

// ── SUB-TELA 3: DISCIPLINAS OBRIGATÓRIAS DA TURMA PARA ADMISSÃO ───────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SubTelaDisciplinasObrigatorias(
    configInicial: ConfiguracaoPauta,
    disciplinas: List<String>,
    onBack: () -> Unit,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var seleccionadas by remember { mutableStateOf(configInicial.disciplinasObrigatoriasAdmissao.toSet()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.disciplinas_obrigatorias_admissao_titulo), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.selecione_disciplinas_obrigatorias_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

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
}

// ── SUB-TELA 4: NOTAS MÍNIMAS POR DISCIPLINA REAL DA TURMA ───────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubTelaNotasDisciplina(
    configInicial: ConfiguracaoPauta,
    disciplinas: List<String>,
    onBack: () -> Unit,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    val mapaNotas = remember {
        mutableStateMapOf<String, String>().apply {
            disciplinas.forEach { disc ->
                val v = configInicial.notasMinimasPorDisciplina[disc] ?: 10f
                put(disc, v.toString())
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nota_minima_por_disciplina_label), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.ajustar_nota_minima_materia_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            disciplinas.forEach { disc ->
                val valAtual = mapaNotas[disc] ?: "10"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(disc, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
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
                    val mapaRes = mutableMapOf<String, Float>()
                    mapaNotas.forEach { (d, txt) ->
                        val v = txt.replace(",", ".").toFloatOrNull()
                        if (v != null) mapaRes[d] = v
                    }
                    onSalvar(configInicial.copy(notasMinimasPorDisciplina = mapaRes))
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
}

// ── SUB-TELA 5: FORMATO DA FOLHA ──────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubTelaFormatoPapel(
    configInicial: ConfiguracaoPauta,
    onBack: () -> Unit,
    onSalvar: (ConfiguracaoPauta) -> Unit
) {
    var formato by remember { mutableStateOf(configInicial.formatoFolha) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.formato_da_folha_label), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("A2", "A3", "A4").forEach { fmt ->
                    FilterChip(
                        selected = formato == fmt,
                        onClick = { formato = fmt },
                        label = { Text(fmt, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { onSalvar(configInicial.copy(formatoFolha = formato)) },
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
}

// ── CARD ITEM PARA A LISTA PRINCIPAL ESTILO CONFIGURAÇÕES DO CELULAR ──────────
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
