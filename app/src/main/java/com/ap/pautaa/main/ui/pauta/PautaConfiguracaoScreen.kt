package com.ap.pautaa.main.ui.pauta

import android.util.Log
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import kotlinx.coroutines.launch

enum class TipoPautaConfiguracao {
    PAUTA_A4,
    PAUTA_FREQUENCIA,
    PAUTA_EXAMES
}

enum class SubTelaConfiguracao {
    PRINCIPAL,
    PARAMETROS_NOTAS,
    FORMATACAO_WORD_FOLHA
}

private enum class AbaConfiguracao(val tituloResId: Int) {
    NOMES(R.string.cfg_aba_nomes),
    PAGINA(R.string.cfg_aba_pagina),
    NOTAS(R.string.cfg_aba_notas),
    ESTATISTICA(R.string.cfg_aba_estatistica)
}

private val TAMANHOS_FONTE = listOf(10, 11, 12, 14, 16)
private val ESPACAMENTOS = listOf("1,0", "1,15", "1,5", "2,0", "2,5", "3,0")
private val FORMATOS_FOLHA = listOf("A2", "A3", "A4")
private val NOMES_DEMO = listOf(
    "Mário António Bamba Macuácua",
    "Teresa Maria Armando Cossa",
    "Armando Ricardo Pedro José Mucavel"
)

private fun fmtNota(v: Float): String =
    if (v % 1f == 0f) v.toInt().toString() else v.toString().replace('.', ',')

private fun lerNota(txt: String, padrao: Float = 10f): Float =
    txt.replace(',', '.').toFloatOrNull() ?: padrao

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PautaConfiguracaoScreen(
    tituloPauta: String,
    tipoPauta: TipoPautaConfiguracao = TipoPautaConfiguracao.PAUTA_A4,
    classeNumer: String = "",
    disciplinasTurma: List<String> = emptyList(),
    triggerSalvar: Int = 0,
    onBack: () -> Unit,
    onSubTelaChange: (SubTelaConfiguracao) -> Unit = {},
    onGuardar: (ConfiguracaoPauta) -> Unit = {}
) {
    val context = LocalContext.current
    val inicial = remember { PautaSettingsPrefs.carregarConfiguracao(context, classeNumer) }

    val disciplinas = remember(disciplinasTurma) {
        if (disciplinasTurma.isNotEmpty()) disciplinasTurma
        else listOf(
            "Português",
            "Matemática",
            "Inglês",
            "Física",
            "Química",
            "Geografia",
            "História",
            "Biologia"
        )
    }

    var aba by remember { mutableStateOf(AbaConfiguracao.NOMES) }

    // Estado ao vivo (tudo o que o professor mexe)
    var tamanhoFonte by remember { mutableIntStateOf(inicial.tamanhoFonteWord) }

    // Fonte (Calibri / Times New Roman / etc.)
    var fonteNome by remember { mutableStateOf(FontesPauta.selecionada(context)) }
    val baixadas = remember { mutableStateMapOf<String, Boolean>() }
    val baixando = remember { mutableStateListOf<String>() }
    val errosDownload = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        FontesPauta.todas.forEach { f ->
            baixadas[f.nome] = FontesPauta.baixada(context, f)
        }
    }

    val familia: FontFamily = FontesPauta.familiaPorNome(context, fonteNome)

    fun escolherFonte(f: FonteRemota) {
        fonteNome = f.nome
        if (baixadas[f.nome] == true) return
        if (f.nome in baixando) return

        baixando.add(f.nome)
        scope.launch {
            val r = FontesPauta.baixar(context, f)
            baixando.remove(f.nome)
            if (r.isSuccess) {
                baixadas[f.nome] = true
                errosDownload.remove(f.nome)
            } else {
                val exception = r.exceptionOrNull()
                val motivo = when {
                    exception?.message?.contains("Object does not exist", ignoreCase = true) == true ||
                            exception?.message?.contains("404", ignoreCase = true) == true ->
                        "Ficheiro não encontrado no servidor Firebase."
                    exception?.message?.contains("unauthorized", ignoreCase = true) == true ||
                            exception?.message?.contains("403", ignoreCase = true) == true ->
                        "Sem permissão de acesso no servidor."
                    exception?.message?.contains("network", ignoreCase = true) == true ||
                            exception?.message?.contains("connection", ignoreCase = true) == true ||
                            exception?.message?.contains("host", ignoreCase = true) == true ->
                        "Sem ligação à internet ou rede instável."
                    else -> exception?.localizedMessage ?: exception?.message ?: "Falha na transferência do ficheiro."
                }
                errosDownload[f.nome] = motivo
                Log.e("FontesPauta", "Falha ao baixar ${f.nome}: $motivo", exception)
                Toast.makeText(context, "Não foi possível baixar ${f.nome}: $motivo", Toast.LENGTH_LONG).show()
            }
        }
    }

    var espacamento by remember { mutableStateOf(inicial.espacamentoLinhasWord) }
    var abreviarMeio by remember { mutableStateOf(inicial.abreviarNomesMeio) }
    var maiusculas by remember { mutableStateOf(inicial.nomesEmMaiusculas) }
    var formato by remember { mutableStateOf(inicial.formatoFolha) }
    var anexar by remember { mutableStateOf(inicial.anexarEstatistica) }
    var criterio by remember { mutableStateOf(inicial.criterioAvaliado) }
    var incluirAreas by remember { mutableStateOf(inicial.incluirAreasLetrasCiencias) }
    var turmaTemExames by remember { mutableStateOf(inicial.turmaTemExames) }
    var notaLetras by remember { mutableStateOf(fmtNota(inicial.notaMinimaLetras)) }
    var notaCiencias by remember { mutableStateOf(fmtNota(inicial.notaMinimaCiencias)) }
    var notaPassagem by remember { mutableStateOf(fmtNota(inicial.notaMinimaPassagemClasse)) }

    var disciplinasObrigatorias by remember {
        mutableStateOf(inicial.disciplinasObrigatoriasAdmissao.toSet())
    }

    val mapaNotas = remember(disciplinas) {
        mutableStateMapOf<String, String>().apply {
            disciplinas.forEach { d ->
                put(d, fmtNota(inicial.notasMinimasPorDisciplina[d] ?: 10f))
            }
        }
    }

    fun montarConfig(): ConfiguracaoPauta {
        val porDisciplina = inicial.notasMinimasPorDisciplina.toMutableMap()
        mapaNotas.forEach { (d, txt) ->
            txt.replace(',', '.').toFloatOrNull()?.let { porDisciplina[d] = it }
        }
        return inicial.copy(
            turmaTemExames = turmaTemExames,
            anexarEstatistica = anexar,
            criterioAvaliado = criterio,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formato,
            notaMinimaLetras = lerNota(notaLetras),
            notaMinimaCiencias = lerNota(notaCiencias),
            notaMinimaPassagemClasse = lerNota(notaPassagem),
            disciplinasObrigatoriasAdmissao = disciplinasObrigatorias,
            notasMinimasPorDisciplina = porDisciplina,
            tamanhoFonteWord = tamanhoFonte,
            espacamentoLinhasWord = espacamento,
            abreviarNomesMeio = abreviarMeio,
            nomesEmMaiusculas = maiusculas
        )
    }

    LaunchedEffect(Unit) { onSubTelaChange(SubTelaConfiguracao.PRINCIPAL) }

    // "✓ Salvar" da TopBar: grava tudo de uma vez e fecha. Ponto final.
    LaunchedEffect(triggerSalvar) {
        if (triggerSalvar > 0) {
            val configFinal = montarConfig()
            PautaSettingsPrefs.guardarConfiguracao(context, configFinal)
            FontesPauta.guardarSelecionada(context, fonteNome)
            onGuardar(configFinal)
            Toast.makeText(context, context.getString(R.string.cfg_sucesso_salvar), Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        val alturaTotal = maxHeight
        val alturaPreview = (alturaTotal * 0.38f).coerceAtLeast(180.dp)
        val alturaPainel = alturaTotal - alturaPreview

        Column(Modifier.fillMaxSize()) {
            // METADE DE CIMA: PREVIEW DA FOLHA AO VIVO
            PreviewFolha(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(alturaPreview)
                    .background(MaterialTheme.colorScheme.surface),
                tituloPauta = tituloPauta,
                tamanhoFonte = tamanhoFonte,
                espacamento = espacamento,
                abreviarMeio = abreviarMeio,
                maiusculas = maiusculas,
                formato = formato,
                familia = familia
            )

            // METADE DE BAIXO: PAINEL COM ABAS ESTILO WPS OFFICE
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(alturaPainel)
            ) {
                Column(Modifier.fillMaxSize()) {
                    AbasConfiguracao(selecionada = aba, onSelecionar = { aba = it })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    key(aba) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (aba) {
                                AbaConfiguracao.NOMES -> AbaNomes(
                                    maiusculas = maiusculas,
                                    onMaiusculas = { maiusculas = it },
                                    abreviarMeio = abreviarMeio,
                                    onAbreviarMeio = { abreviarMeio = it },
                                    espacamento = espacamento,
                                    onEspacamento = { espacamento = it }
                                )

                                AbaConfiguracao.PAGINA -> AbaPagina(
                                    fonteNome = fonteNome,
                                    baixadas = baixadas,
                                    baixando = baixando,
                                    erros = errosDownload,
                                    onEscolherFonte = { escolherFonte(it) },
                                    tamanhoFonte = tamanhoFonte,
                                    onTamanhoFonte = { tamanhoFonte = it },
                                    formato = formato,
                                    onFormato = { formato = it }
                                )

                                AbaConfiguracao.NOTAS -> AbaNotas(
                                    tipoPauta = tipoPauta,
                                    disciplinas = disciplinas,
                                    turmaTemExames = turmaTemExames,
                                    onTurmaTemExamesChange = { turmaTemExames = it },
                                    disciplinasObrigatorias = disciplinasObrigatorias,
                                    onDisciplinasObrigatoriasChange = { disciplinasObrigatorias = it },
                                    mapaNotas = mapaNotas,
                                    notaLetras = notaLetras,
                                    onNotaLetras = { notaLetras = it },
                                    notaCiencias = notaCiencias,
                                    onNotaCiencias = { notaCiencias = it },
                                    notaPassagem = notaPassagem,
                                    onNotaPassagem = { notaPassagem = it },
                                    incluirAreas = incluirAreas,
                                    onIncluirAreas = { incluirAreas = it }
                                )

                                AbaConfiguracao.ESTATISTICA -> AbaEstatistica(
                                    anexar = anexar,
                                    onAnexar = { anexar = it },
                                    criterio = criterio,
                                    onCriterio = { criterio = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── PREVIEW DA FOLHA AO VIVO ──────────────────────────────────────────────────
@Composable
private fun PreviewFolha(
    modifier: Modifier,
    tituloPauta: String,
    tamanhoFonte: Int,
    espacamento: String,
    abreviarMeio: Boolean,
    maiusculas: Boolean,
    formato: String,
    familia: FontFamily?
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val multiplicador = espacamento.replace(',', '.').toFloatOrNull() ?: 1.15f
    val tamanhoNome = tamanhoFonte + 2
    val alturaLinha = (tamanhoNome * 1.2f * multiplicador).sp

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = tituloPauta,
                color = corTexto,
                fontFamily = familia,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "$formato • ${tamanhoFonte}pt",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = corTexto.copy(alpha = 0.5f), thickness = 1.dp)
        Spacer(Modifier.height(8.dp))

        NOMES_DEMO.forEachIndexed { index, nomeBruto ->
            val formatado = SharedPdfHelpers.formatarNomeAlunoCustom(
                nomeCompleto = nomeBruto,
                emMaiusculas = maiusculas,
                abreviarMeio = abreviarMeio
            )
            val partes = formatado.trim().split(Regex("\\s+"))
            val primeiroNome = if (partes.isNotEmpty()) partes.first() else ""
            val nomesMeio = if (partes.size > 2) partes.subList(1, partes.size - 1).joinToString(" ") else ""
            val apelido = if (partes.size >= 2) partes.last() else ""

            val wPrimeiro = if (abreviarMeio) 0.35f else 0.30f
            val wMeio = if (abreviarMeio) 0.35f else 0.42f
            val wApelido = if (abreviarMeio) 0.30f else 0.28f

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${index + 1}.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = familia,
                    fontSize = tamanhoNome.sp,
                    lineHeight = alturaLinha,
                    modifier = Modifier.width(26.dp)
                )
                Text(
                    text = primeiroNome,
                    color = corTexto,
                    fontFamily = familia,
                    fontSize = tamanhoNome.sp,
                    lineHeight = alturaLinha,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.weight(wPrimeiro)
                )
                Text(
                    text = nomesMeio,
                    color = corTexto,
                    fontFamily = familia,
                    fontSize = tamanhoNome.sp,
                    lineHeight = alturaLinha,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.weight(wMeio)
                )
                Text(
                    text = apelido,
                    color = corTexto,
                    fontFamily = familia,
                    fontSize = tamanhoNome.sp,
                    lineHeight = alturaLinha,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.weight(wApelido)
                )
            }
        }
    }
}

// ── ABAS (ESTILO WPS OFFICE) ───────────────────────────────────────────────────
@Composable
private fun AbasConfiguracao(
    selecionada: AbaConfiguracao,
    onSelecionar: (AbaConfiguracao) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        AbaConfiguracao.entries.forEach { item ->
            val ativa = item == selecionada
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelecionar(item) }
                    .padding(top = 14.dp)
            ) {
                Text(
                    text = stringResource(item.tituloResId),
                    fontSize = 15.sp,
                    fontWeight = if (ativa) FontWeight.Bold else FontWeight.Normal,
                    color = if (ativa) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (ativa) MaterialTheme.colorScheme.primary else Color.Transparent)
                )
            }
        }
    }
}

// ── ABA 1: NOMES ───────────────────────────────────────────────────────────────
@Composable
private fun AbaNomes(
    maiusculas: Boolean,
    onMaiusculas: (Boolean) -> Unit,
    abreviarMeio: Boolean,
    onAbreviarMeio: (Boolean) -> Unit,
    espacamento: String,
    onEspacamento: (String) -> Unit
) {
    GrupoCard {
        LinhaSwitch(
            titulo = stringResource(R.string.cfg_nomes_maiusculas_titulo),
            valor = maiusculas,
            onChange = onMaiusculas,
            subtitulo = stringResource(R.string.cfg_nomes_maiusculas_sub)
        )
        HorizontalDivider(Modifier.padding(horizontal = 14.dp))
        LinhaSwitch(
            titulo = stringResource(R.string.cfg_abreviar_meio_titulo),
            valor = abreviarMeio,
            onChange = onAbreviarMeio,
            subtitulo = stringResource(R.string.cfg_abreviar_meio_sub)
        )
    }

    TituloSecao(stringResource(R.string.cfg_espaco_apelido_titulo))
    Text(
        text = stringResource(R.string.cfg_espaco_apelido_sub),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp)
    )
    GrupoCard {
        ChipsLinha(
            opcoes = ESPACAMENTOS,
            selecionada = espacamento,
            onSelecionar = onEspacamento
        )
    }
}

// ── ABA 2: PÁGINA ──────────────────────────────────────────────────────────────
@Composable
private fun AbaPagina(
    fonteNome: String,
    baixadas: Map<String, Boolean>,
    baixando: List<String>,
    erros: Map<String, String>,
    onEscolherFonte: (FonteRemota) -> Unit,
    tamanhoFonte: Int,
    onTamanhoFonte: (Int) -> Unit,
    formato: String,
    onFormato: (String) -> Unit
) {
    // Fonte + tamanho lado a lado, no mesmo cartão
    TituloSecao(stringResource(R.string.cfg_letra_tamanho_secao))
    GrupoCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SeletorFonteDropdown(
                fonteAtual = fonteNome,
                baixadas = baixadas,
                baixando = baixando,
                erros = erros,
                onEscolher = onEscolherFonte,
                modifier = Modifier.weight(1f)
            )
            SeletorTamanhoDropdown(
                tamanhoAtual = tamanhoFonte,
                onEscolher = onTamanhoFonte,
                modifier = Modifier.width(96.dp)
            )
        }
    }

    TituloSecao(stringResource(R.string.cfg_formato_folha_secao))
    GrupoCard {
        ChipsLinha(
            opcoes = FORMATOS_FOLHA,
            selecionada = formato,
            onSelecionar = onFormato
        )
    }
}

// ── ABA 3: NOTAS (PERGUNTA 1: QUEM PODE ADMITIR/PASSAR? PERGUNTA 2: DISCIPLINAS OBRIGATÓRIAS) ─────────
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbaNotas(
    tipoPauta: TipoPautaConfiguracao,
    disciplinas: List<String>,
    turmaTemExames: Boolean,
    onTurmaTemExamesChange: (Boolean) -> Unit,
    disciplinasObrigatorias: Set<String>,
    onDisciplinasObrigatoriasChange: (Set<String>) -> Unit,
    mapaNotas: MutableMap<String, String>,
    notaLetras: String,
    onNotaLetras: (String) -> Unit,
    notaCiencias: String,
    onNotaCiencias: (String) -> Unit,
    notaPassagem: String,
    onNotaPassagem: (String) -> Unit,
    incluirAreas: Boolean,
    onIncluirAreas: (Boolean) -> Unit
) {
    // PERGUNTA 0: ESTA TURMA TEM EXAMES?
    GrupoCard {
        LinhaSwitch(
            titulo = stringResource(R.string.cfg_turma_tem_exames_titulo),
            valor = turmaTemExames,
            onChange = onTurmaTemExamesChange,
            subtitulo = stringResource(R.string.cfg_turma_tem_exames_sub)
        )
    }

    // PERGUNTA 1: QUEM PODE ADMITIR OU PASSAR DE CLASSE?
    val tituloPergunta1 = if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
        stringResource(R.string.cfg_quem_pode_admitir)
    } else {
        stringResource(R.string.cfg_quem_deve_passar)
    }
    TituloSecao(tituloPergunta1)
    GrupoCard {
        if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
            LinhaNumero(stringResource(R.string.cfg_media_min_letras), notaLetras, onNotaLetras)
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaNumero(stringResource(R.string.cfg_media_min_ciencias), notaCiencias, onNotaCiencias)
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaSwitch(
                titulo = stringResource(R.string.cfg_classificacao_areas_titulo),
                valor = incluirAreas,
                onChange = onIncluirAreas,
                subtitulo = stringResource(R.string.cfg_classificacao_areas_sub)
            )
        } else {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = stringResource(R.string.cfg_media_geral_superior),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notaPassagem,
                    onValueChange = onNotaPassagem,
                    label = { Text(stringResource(R.string.cfg_media_min_passar)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // PERGUNTA 2: TEM DISCIPLINAS EM QUE TER NOTA POSITIVA É OBRIGATÓRIO?
    TituloSecao(stringResource(R.string.cfg_pergunta_disciplinas_obrigatorias))
    GrupoCard {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.cfg_selecione_disciplinas_obrigatorias),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
                val disciplinasLetras = disciplinas.filter { SharedPdfHelpers.ehDisciplinaLetras(it) }
                val disciplinasCiencias = disciplinas.filter { !SharedPdfHelpers.ehDisciplinaLetras(it) }

                if (disciplinasLetras.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.cfg_disc_letras),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        disciplinasLetras.forEach { disc ->
                            val selecionada = disc in disciplinasObrigatorias
                            FilterChip(
                                selected = selecionada,
                                onClick = {
                                    val novaSelecao = if (selecionada) {
                                        disciplinasObrigatorias - disc
                                    } else {
                                        if (mapaNotas[disc].isNullOrBlank()) {
                                            mapaNotas[disc] = "10"
                                        }
                                        disciplinasObrigatorias + disc
                                    }
                                    onDisciplinasObrigatoriasChange(novaSelecao)
                                },
                                label = { Text(disc, fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    if (selecionada) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                    if (disciplinasCiencias.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(12.dp))
                    }
                }

                if (disciplinasCiencias.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.cfg_disc_ciencias),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        disciplinasCiencias.forEach { disc ->
                            val selecionada = disc in disciplinasObrigatorias
                            FilterChip(
                                selected = selecionada,
                                onClick = {
                                    val novaSelecao = if (selecionada) {
                                        disciplinasObrigatorias - disc
                                    } else {
                                        if (mapaNotas[disc].isNullOrBlank()) {
                                            mapaNotas[disc] = "10"
                                        }
                                        disciplinasObrigatorias + disc
                                    }
                                    onDisciplinasObrigatoriasChange(novaSelecao)
                                },
                                label = { Text(disc, fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    if (selecionada) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    disciplinas.forEach { disc ->
                        val selecionada = disc in disciplinasObrigatorias
                        FilterChip(
                            selected = selecionada,
                            onClick = {
                                val novaSelecao = if (selecionada) {
                                    disciplinasObrigatorias - disc
                                } else {
                                    if (mapaNotas[disc].isNullOrBlank()) {
                                        mapaNotas[disc] = "10"
                                    }
                                    disciplinasObrigatorias + disc
                                }
                                onDisciplinasObrigatoriasChange(novaSelecao)
                            },
                            label = { Text(disc, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                if (selecionada) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // LISTA DAS DISCIPLINAS SELECIONADAS QUE PASSAM PARA BAIXO COM INPUT INDIVIDUAL
    if (disciplinasObrigatorias.isNotEmpty()) {
        TituloSecao(stringResource(R.string.cfg_notas_minimas_disc_obrig))
        GrupoCard {
            Column(Modifier.padding(14.dp)) {
                if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
                    val obrigatoriasLetras = disciplinasObrigatorias.filter { SharedPdfHelpers.ehDisciplinaLetras(it) }
                    val obrigatoriasCiencias = disciplinasObrigatorias.filter { !SharedPdfHelpers.ehDisciplinaLetras(it) }

                    if (obrigatoriasLetras.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.cfg_area_letras),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        obrigatoriasLetras.forEachIndexed { index, disc ->
                            if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            val valAtual = mapaNotas[disc] ?: "10"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = disc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = valAtual,
                                    onValueChange = { mapaNotas[disc] = it },
                                    label = { Text(stringResource(R.string.cfg_nota_min_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }

                    if (obrigatoriasCiencias.isNotEmpty()) {
                        if (obrigatoriasLetras.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(Modifier.height(12.dp))
                        }
                        Text(
                            text = stringResource(R.string.cfg_area_ciencias),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(6.dp))
                        obrigatoriasCiencias.forEachIndexed { index, disc ->
                            if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            val valAtual = mapaNotas[disc] ?: "10"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = disc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = valAtual,
                                    onValueChange = { mapaNotas[disc] = it },
                                    label = { Text(stringResource(R.string.cfg_nota_min_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }
                } else {
                    disciplinasObrigatorias.forEachIndexed { index, disc ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        val valAtual = mapaNotas[disc] ?: "10"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = disc,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = valAtual,
                                onValueChange = { mapaNotas[disc] = it },
                                label = { Text(stringResource(R.string.cfg_nota_min_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.width(110.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // AVISO EXPLICATIVO
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA)
                                stringResource(R.string.cfg_aviso_frequencia)
                            else
                                stringResource(R.string.cfg_aviso_geral),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

// ── ABA 4: ESTATÍSTICA ─────────────────────────────────────────────────────────
@Composable
private fun AbaEstatistica(
    anexar: Boolean,
    onAnexar: (Boolean) -> Unit,
    criterio: CriterioAvaliadoEstatistica,
    onCriterio: (CriterioAvaliadoEstatistica) -> Unit
) {
    GrupoCard {
        LinhaSwitch(
            titulo = stringResource(R.string.cfg_anexar_estatistica_titulo),
            valor = anexar,
            onChange = onAnexar,
            subtitulo = stringResource(R.string.cfg_anexar_estatistica_sub)
        )
    }

    if (anexar) {
        TituloSecao(stringResource(R.string.cfg_criterio_avaliacao))
        GrupoCard {
            CriterioAvaliadoEstatistica.entries.forEachIndexed { i, op ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCriterio(op) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    RadioButton(selected = criterio == op, onClick = { onCriterio(op) })
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(op.labelResId), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// ── COMPONENTES REUTILIZÁVEIS DA INTERFACE ──────────────────────────────────────
@Composable
private fun GrupoCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
private fun TituloSecao(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
private fun LinhaSwitch(
    titulo: String,
    valor: Boolean,
    onChange: (Boolean) -> Unit,
    subtitulo: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!valor) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitulo != null) {
                Text(
                    subtitulo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = valor, onCheckedChange = onChange)
    }
}

@Composable
private fun LinhaNumero(titulo: String, valor: String, onChange: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.width(90.dp)
        )
    }
}

@Composable
private fun ChipsLinha(opcoes: List<String>, selecionada: String, onSelecionar: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opcoes.forEach { op ->
            FilterChip(
                selected = op == selecionada,
                onClick = { onSelecionar(op) },
                label = { Text(op, fontWeight = FontWeight.Bold) }
            )
        }
    }
}

@Composable
private fun ChipsNumericos(opcoes: List<Int>, selecionado: Int, onSelecionar: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opcoes.forEach { op ->
            FilterChip(
                selected = op == selecionado,
                onClick = { onSelecionar(op) },
                label = { Text("${op}pt", fontWeight = FontWeight.Bold) }
            )
        }
    }
}

/** Campo com contorno + seta, que abre um menu com a mesma largura do campo. */
@Composable
private fun CampoDropdown(
    modifier: Modifier = Modifier,
    corBorda: Color = MaterialTheme.colorScheme.outline,
    conteudo: @Composable RowScope.() -> Unit,
    menu: @Composable ColumnScope.(fechar: () -> Unit) -> Unit
) {
    var aberto by remember { mutableStateOf(false) }
    var larguraCampo by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    Box(modifier) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, corBorda),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { aberto = true }
                .onSizeChanged { larguraCampo = with(density) { it.width.toDp() } }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                conteudo()
            }
        }

        DropdownMenu(
            expanded = aberto,
            onDismissRequest = { aberto = false },
            modifier = Modifier.width(larguraCampo)
        ) {
            menu { aberto = false }
        }
    }
}

@Composable
private fun IconeEstadoFonte(baixada: Boolean, baixando: Boolean, erro: Boolean, tamanho: Dp = 22.dp) {
    when {
        baixando -> CircularProgressIndicator(
            modifier = Modifier.size(tamanho - 4.dp),
            strokeWidth = 2.dp
        )
        baixada -> Icon(
            imageVector = Icons.Outlined.CloudDone,
            contentDescription = null,
            modifier = Modifier.size(tamanho),
            tint = MaterialTheme.colorScheme.primary
        )
        else -> Icon(
            imageVector = Icons.Outlined.CloudDownload,
            contentDescription = null,
            modifier = Modifier.size(tamanho),
            tint = if (erro) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SeletorFonteDropdown(
    fonteAtual: String,
    baixadas: Map<String, Boolean>,
    baixando: List<String>,
    erros: Map<String, String>,
    onEscolher: (FonteRemota) -> Unit,
    modifier: Modifier = Modifier
) {
    val fonteObj = FontesPauta.porNome(fonteAtual)
    val erro = erros[fonteAtual]

    CampoDropdown(
        modifier = modifier,
        corBorda = if (erro != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
        conteudo = {
            Text(
                text = fonteObj.nome,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            IconeEstadoFonte(
                baixada = baixadas[fonteAtual] == true,
                baixando = fonteAtual in baixando,
                erro = erro != null
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        },
        menu = { fechar ->
            FontesPauta.todas.forEach { f ->
                val selecionada = f.nome == fonteAtual
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = f.nome,
                                fontWeight = if (selecionada) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            IconeEstadoFonte(
                                baixada = baixadas[f.nome] == true,
                                baixando = f.nome in baixando,
                                erro = erros[f.nome] != null
                            )
                        }
                    },
                    onClick = {
                        fechar()
                        onEscolher(f)
                    }
                )
            }
        }
    )
}

@Composable
private fun SeletorTamanhoDropdown(
    tamanhoAtual: Int,
    onEscolher: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    CampoDropdown(
        modifier = modifier,
        conteudo = {
            Text(
                text = tamanhoAtual.toString(),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        },
        menu = { fechar ->
            TAMANHOS_FONTE.forEach { t ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = t.toString(),
                            fontWeight = if (t == tamanhoAtual) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    onClick = {
                        fechar()
                        onEscolher(t)
                    }
                )
            }
        }
    )
}
