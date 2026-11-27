package com.ap.pautaa.main.ui.pauta

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Save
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PautaConfiguracaoScreen(
    tituloPauta: String,
    disciplinasTurma: List<String> = emptyList(),
    onBack: () -> Unit,
    onGuardarEBaixar: (ConfiguracaoPauta) -> Unit
) {
    val context = LocalContext.current
    val configInicial = remember(context) { PautaSettingsPrefs.carregarConfiguracao(context) }

    // Disciplinas reais da turma (se vazio, usa lista padrão de disciplinas)
    val listaDisciplinasReais = remember(disciplinasTurma) {
        if (disciplinasTurma.isNotEmpty()) {
            disciplinasTurma
        } else {
            listOf("Português", "Matemática", "Inglês", "Física", "Química", "Geografia", "História", "Biologia")
        }
    }

    var anexarEstatistica by remember { mutableStateOf(configInicial.anexarEstatistica) }
    var criterioAvaliado by remember { mutableStateOf(configInicial.criterioAvaliado) }
    var criterioExclusao by remember { mutableStateOf(configInicial.criterioExclusao) }
    var incluirAreas by remember { mutableStateOf(configInicial.incluirAreasLetrasCiencias) }
    var formatoFolha by remember { mutableStateOf(configInicial.formatoFolha) }

    // Regras de Admissão e Notas Mínimas
    var notaLetrasText by remember { mutableStateOf(configInicial.notaMinimaLetras.toString()) }
    var notaCienciasText by remember { mutableStateOf(configInicial.notaMinimaCiencias.toString()) }
    var disciplinasObrigatoriasSeleccionadas by remember {
        mutableStateOf(
            if (configInicial.disciplinasObrigatoriasAdmissao.isNotEmpty()) {
                configInicial.disciplinasObrigatoriasAdmissao.toSet()
            } else {
                listaDisciplinasReais.take(2).toSet()
            }
        )
    }

    val mapaNotasDisciplinas = remember {
        mutableStateMapOf<String, String>().apply {
            listaDisciplinasReais.forEach { disc ->
                val notaSalva = configInicial.notasMinimasPorDisciplina[disc] ?: 10f
                put(disc, notaSalva.toString())
            }
        }
    }

    // Estados de expansão dos Cards estilo Android Settings
    var card1Expandido by remember { mutableStateOf(true) }
    var card2Expandido by remember { mutableStateOf(false) }
    var card3Expandido by remember { mutableStateOf(false) }
    var card4Expandido by remember { mutableStateOf(false) }
    var card5Expandido by remember { mutableStateOf(false) }

    fun extrairConfiguracao(): ConfiguracaoPauta {
        val notaLetras = notaLetrasText.replace(",", ".").toFloatOrNull() ?: 10f
        val notaCiencias = notaCienciasText.replace(",", ".").toFloatOrNull() ?: 10f

        val mapaResultado = mutableMapOf<String, Float>()
        mapaNotasDisciplinas.forEach { (disc, text) ->
            val v = text.replace(",", ".").toFloatOrNull()
            if (v != null) mapaResultado[disc] = v
        }

        return ConfiguracaoPauta(
            anexarEstatistica = anexarEstatistica,
            criterioAvaliado = criterioAvaliado,
            criterioExclusao = criterioExclusao,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formatoFolha,
            notaMinimaLetras = notaLetras,
            notaMinimaCiencias = notaCiencias,
            disciplinasObrigatoriasAdmissao = disciplinasObrigatoriasSeleccionadas,
            notasMinimasPorDisciplina = mapaResultado
        )
    }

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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            // BOTTOM BAR COM A MESMA COR E ESTILO DO BOTTOM NAVIGATION DA APLICAÇÃO
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            val config = extrairConfiguracao()
                            PautaSettingsPrefs.guardarConfiguracao(context, config)
                            onGuardarEBaixar(config)
                            onBack()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.salvar_configuracoes),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // CARD 1: TABELA DE ESTATÍSTICA & CRITÉRIOS
            ItemConfiguracaoCard(
                icone = Icons.Default.Analytics,
                titulo = stringResource(R.string.tabela_de_estatistica_titulo),
                subtitulo = if (anexarEstatistica) "Anexo ativado (${stringResource(criterioAvaliado.labelResId)})" else "Tabela de estatística desativada",
                expandido = card1Expandido,
                onCardClick = { card1Expandido = !card1Expandido }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { anexarEstatistica = !anexarEstatistica }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.anexar_tabela_estatistica_check),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = anexarEstatistica,
                        onCheckedChange = { anexarEstatistica = it }
                    )
                }

                if (anexarEstatistica) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.criterio_avaliados_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    CriterioAvaliadoEstatistica.entries.forEach { op ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { criterioAvaliado = op }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = criterioAvaliado == op,
                                onClick = { criterioAvaliado = op }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(op.labelResId),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            // CARD 2: ADMISSÃO E NOTAS MÍNIMAS POR SECÇÃO (LETRAS & CIÊNCIAS)
            ItemConfiguracaoCard(
                icone = Icons.Default.FilterList,
                titulo = stringResource(R.string.secao_admissao_nota_minima),
                subtitulo = "Letras: $notaLetrasText v. | Ciências: $notaCienciasText v.",
                expandido = card2Expandido,
                onCardClick = { card2Expandido = !card2Expandido }
            ) {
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

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { incluirAreas = !incluirAreas }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.exibir_areas_letras_ciencias),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = incluirAreas,
                        onCheckedChange = { incluirAreas = it }
                    )
                }
            }

            // CARD 3: DISCIPLINAS OBRIGATÓRIAS DA TURMA PARA ADMISSÃO
            ItemConfiguracaoCard(
                icone = Icons.Default.Book,
                titulo = stringResource(R.string.disciplinas_obrigatorias_admissao_titulo),
                subtitulo = if (disciplinasObrigatoriasSeleccionadas.isNotEmpty()) {
                    "${disciplinasObrigatoriasSeleccionadas.size} disciplinas"
                } else "Nenhuma",
                expandido = card3Expandido,
                onCardClick = { card3Expandido = !card3Expandido }
            ) {
                Text(
                    text = stringResource(R.string.selecione_disciplinas_obrigatorias_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listaDisciplinasReais.forEach { discNome ->
                        val selecionada = discNome in disciplinasObrigatoriasSeleccionadas
                        FilterChip(
                            selected = selecionada,
                            onClick = {
                                disciplinasObrigatoriasSeleccionadas = if (selecionada) {
                                    disciplinasObrigatoriasSeleccionadas - discNome
                                } else {
                                    disciplinasObrigatoriasSeleccionadas + discNome
                                }
                            },
                            label = { Text(discNome) },
                            leadingIcon = {
                                if (selecionada) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        )
                    }
                }
            }

            // CARD 4: NOTAS MÍNIMAS PERSONALIZADAS POR DISCIPLINA REAL DA TURMA
            ItemConfiguracaoCard(
                icone = Icons.Default.School,
                titulo = stringResource(R.string.nota_minima_por_disciplina_label),
                subtitulo = stringResource(R.string.ajustar_nota_minima_materia_sub),
                expandido = card4Expandido,
                onCardClick = { card4Expandido = !card4Expandido }
            ) {
                listaDisciplinasReais.forEach { discNome ->
                    val textAtual = mapaNotasDisciplinas[discNome] ?: "10"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = discNome,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = textAtual,
                            onValueChange = { mapaNotasDisciplinas[discNome] = it },
                            label = { Text(stringResource(R.string.nota_minima_curto)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(110.dp)
                        )
                    }
                }
            }

            // CARD 5: FORMATO DO PAPEL E LAYOUT
            ItemConfiguracaoCard(
                icone = Icons.Default.FormatSize,
                titulo = stringResource(R.string.formato_da_folha_label),
                subtitulo = "Formato atual: $formatoFolha",
                expandido = card5Expandido,
                onCardClick = { card5Expandido = !card5Expandido }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("A2", "A3", "A4").forEach { fmt ->
                        FilterChip(
                            selected = formatoFolha == fmt,
                            onClick = { formatoFolha = fmt },
                            label = { Text(fmt, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Card Estilo Android Settings (Pixel / Material 3) com ícone, título, subtítulo e expansão.
 */
@Composable
private fun ItemConfiguracaoCard(
    icone: ImageVector,
    titulo: String,
    subtitulo: String,
    expandido: Boolean,
    onCardClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onCardClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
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
                    imageVector = if (expandido) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expandido) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}
