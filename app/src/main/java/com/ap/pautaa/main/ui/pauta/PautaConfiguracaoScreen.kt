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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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

private enum class AbaConfiguracao(val titulo: String) {
    NOMES("Nomes"),
    PAGINA("Página"),
    NOTAS("Notas"),
    ESTATISTICA("Estatística")
}

private val TAMANHOS_FONTE = listOf(10, 11, 12, 14, 16)
private val ESPACAMENTOS = listOf("1,0", "1,15", "1,5", "2,0", "2,5", "3,0")
private val FORMATOS_FOLHA = listOf("A2", "A3", "A4")
private val NOMES_DEMO = listOf(
    "Mário António Bamba Macuácua",
    "Teresa Maria Armando Cossa",
    "Armando Ricardo Mucavel"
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
    disciplinasTurma: List<String> = emptyList(),
    triggerSalvar: Int = 0,
    onBack: () -> Unit,
    onSubTelaChange: (SubTelaConfiguracao) -> Unit = {},
    onGuardarEBaixar: (ConfiguracaoPauta) -> Unit = {}
) {
    val context = LocalContext.current
    val inicial = remember { PautaSettingsPrefs.carregarConfiguracao(context) }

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
            onGuardarEBaixar(configFinal)
            Toast.makeText(context, "Configurações salvas com sucesso!", Toast.LENGTH_SHORT).show()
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

        val resumoNotas = if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
            "Média Letras: $notaLetras v. • Ciências: $notaCiencias v."
        } else {
            "Média para Passar: $notaPassagem v."
        }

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
                familia = familia,
                anexar = anexar,
                criterio = criterio,
                resumoNotas = resumoNotas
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
    familia: FontFamily?,
    anexar: Boolean,
    criterio: CriterioAvaliadoEstatistica,
    resumoNotas: String
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val alturaLinha = (espacamento.replace(',', '.').toFloatOrNull() ?: 1.15f)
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
            val nomeFormatado = SharedPdfHelpers.formatarNomeAlunoCustom(
                nomeCompleto = nomeBruto,
                emMaiusculas = maiusculas,
                abreviarMeio = abreviarMeio
            )
            Row(Modifier.padding(vertical = (3f * alturaLinha).dp)) {
                Text(
                    text = "${index + 1}.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = familia,
                    fontSize = (tamanhoFonte + 2).sp,
                    modifier = Modifier.width(26.dp)
                )
                Text(
                    text = nomeFormatado,
                    color = corTexto,
                    fontFamily = familia,
                    fontSize = (tamanhoFonte + 2).sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(10.dp)) {
                if (anexar) {
                    Text(
                        text = "Tabela de Estatística • Critério: ${stringResource(criterio.labelResId)}",
                        color = corTexto,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = resumoNotas,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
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
                    text = item.titulo,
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
        LinhaSwitch("Nomes em MAIÚSCULAS", maiusculas, onMaiusculas)
        HorizontalDivider(Modifier.padding(horizontal = 14.dp))
        LinhaSwitch("Abreviar nomes do meio", abreviarMeio, onAbreviarMeio)
    }

    TituloSecao("Espaçamento entre nome e apelido")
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
    TituloSecao("Fonte da pauta")
    GrupoCard {
        SeletorFonteDropdown(
            fonteAtual = fonteNome,
            baixadas = baixadas,
            baixando = baixando,
            erros = erros,
            onEscolher = onEscolherFonte
        )
    }

    TituloSecao("Tamanho da fonte (pt)")
    GrupoCard {
        ChipsNumericos(
            opcoes = TAMANHOS_FONTE,
            selecionado = tamanhoFonte,
            onSelecionar = onTamanhoFonte
        )
    }

    TituloSecao("Formato da folha")
    GrupoCard {
        ChipsLinha(
            opcoes = FORMATOS_FOLHA,
            selecionada = formato,
            onSelecionar = onFormato
        )
    }
}

// ── ABA 3: NOTAS (PERGUNTA 1: QUEM DEVE PASSAR? PERGUNTA 2: DISCIPLINAS OBRIGATÓRIAS?) ─────────
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbaNotas(
    tipoPauta: TipoPautaConfiguracao,
    disciplinas: List<String>,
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
    // PERGUNTA 1: QUEM DEVE PASSAR DE CLASSE?
    TituloSecao("Quem deve passar de classe?")
    GrupoCard {
        if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
            LinhaNumero("Média mínima de Letras", notaLetras, onNotaLetras)
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaNumero("Média mínima de Ciências", notaCiencias, onNotaCiencias)
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaSwitch("Classificação por Áreas", incluirAreas, onIncluirAreas)
        } else {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "Aquele que tiver média geral igual ou superior a:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notaPassagem,
                    onValueChange = onNotaPassagem,
                    label = { Text("Média Mínima para Passar") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // PERGUNTA 2: TEM DISCIPLINAS EM QUE TER NOTA POSITIVA É OBRIGATÓRIO?
    TituloSecao("Tem disciplinas em que ter nota positiva é obrigatório?")
    GrupoCard {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "Selecione as disciplinas da turma onde a nota mínima é obrigatória:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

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

    // LISTA DAS DISCIPLINAS SELECIONADAS QUE PASSAM PARA BAIXO COM INPUT INDIVIDUAL
    if (disciplinasObrigatorias.isNotEmpty()) {
        TituloSecao("Nota Mínima para Passar nas Disciplinas Obrigatórias:")
        GrupoCard {
            Column(Modifier.padding(14.dp)) {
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
                            label = { Text("Nota Mín.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(110.dp)
                        )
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
                            text = "Mesmo com uma boa média geral, se o aluno tiver nota abaixo do mínimo nestas disciplinas obrigatórias, o resultado é REPROVAR.",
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
        LinhaSwitch("Anexar tabela de estatística", anexar, onAnexar)
    }

    if (anexar) {
        TituloSecao("Critério de avaliação")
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
private fun LinhaSwitch(titulo: String, valor: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!valor) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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

@Composable
private fun SeletorFonteDropdown(
    fonteAtual: String,
    baixadas: Map<String, Boolean>,
    baixando: List<String>,
    erros: Map<String, String>,
    onEscolher: (FonteRemota) -> Unit
) {
    var aberto by remember { mutableStateOf(false) }
    val fonteObj = FontesPauta.porNome(fonteAtual)
    val estaBaixada = baixadas[fonteAtual] == true
    val estaBaixando = fonteAtual in baixando
    val erro = erros[fonteAtual]

    Box(Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, if (erro != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { aberto = true }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = fonteObj.nome,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = when {
                            estaBaixando -> "A baixar do servidor..."
                            estaBaixada -> "Pronta a usar"
                            erro != null -> "Motivo da falha: $erro"
                            else -> "Toque para baixar do servidor"
                        },
                        fontSize = 11.sp,
                        color = if (erro != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (estaBaixando) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else if (estaBaixada) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CloudDownload,
                            contentDescription = null,
                            tint = if (erro != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
        }

        DropdownMenu(
            expanded = aberto,
            onDismissRequest = { aberto = false },
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            FontesPauta.todas.forEach { f ->
                val fBaixada = baixadas[f.nome] == true
                val fBaixando = f.nome in baixando

                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(f.nome, fontWeight = FontWeight.SemiBold)
                            when {
                                fBaixando -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                fBaixada -> Icon(
                                    imageVector = Icons.Outlined.CloudDone,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                else -> Icon(
                                    imageVector = Icons.Outlined.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = {
                        aberto = false
                        onEscolher(f)
                    }
                )
            }
        }
    }
}
