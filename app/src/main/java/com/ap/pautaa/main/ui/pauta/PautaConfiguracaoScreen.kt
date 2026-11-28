package com.ap.pautaa.main.ui.pauta

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

enum class TipoPautaConfiguracao {
    PAUTA_A4,
    PAUTA_FREQUENCIA,
    PAUTA_EXAMES
}

// Mantido apenas por compatibilidade com quem já chama onSubTelaChange.
// A tela agora é única (preview em cima + painel com abas em baixo).
enum class SubTelaConfiguracao {
    PRINCIPAL,
    PARAMETROS_NOTAS,
    FORMATACAO_WORD_FOLHA
}

// Cor primária amarela (nada de roxo padrão do Android)
private val Amarelo = Color(0xFFFFC107)
private val OnAmarelo = Color(0xFF3A2C00)
private val AmareloEscuro = Color(0xFFB88900)

private enum class AbaConfiguracao(val titulo: String) {
    NOMES("Nomes"),
    PAGINA("Página"),
    NOTAS("Notas"),
    ESTATISTICA("Estatística")
}

private val TAMANHOS_FONTE = listOf(8, 9, 10, 11, 12, 14, 16, 18)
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

// ── TELA ÚNICA: PREVIEW EM CIMA + PAINEL DE AJUSTES EM BAIXO ───────────────────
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
        else listOf("Português", "Matemática", "Inglês", "Física", "Química", "Geografia", "História", "Biologia")
    }

    var aba by remember { mutableStateOf(AbaConfiguracao.NOMES) }

    // Estado ao vivo (tudo o que o professor mexe)
    var tamanhoFonte by remember { mutableIntStateOf(inicial.tamanhoFonteWord) }

    // Fonte (Calibri / Times New Roman): baixada do Firebase Storage para o armazenamento interno
    val scope = rememberCoroutineScope()
    var fonteNome by remember { mutableStateOf(FontesPauta.selecionada(context)) }
    val baixadas = remember {
        mutableStateMapOf<String, Boolean>().apply {
            FontesPauta.todas.forEach { put(it.nome, FontesPauta.baixada(context, it)) }
        }
    }
    val baixando = remember { mutableStateListOf<String>() }
    val familiaFonte: FontFamily? =
        if (baixadas[fonteNome] == true) FontesPauta.familiaPorNome(context, fonteNome) else null

    fun escolherFonte(f: FonteRemota) {
        if (baixadas[f.nome] == true) {
            fonteNome = f.nome
            return
        }
        if (f.nome in baixando) return
        baixando.add(f.nome)
        scope.launch {
            val r = FontesPauta.baixar(context, f)
            baixando.remove(f.nome)
            if (r.isSuccess) {
                baixadas[f.nome] = true
                fonteNome = f.nome
            } else {
                Toast.makeText(context, "Não foi possível baixar ${f.nome}. Verifique a internet.", Toast.LENGTH_SHORT).show()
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
    val mapaNotas = remember(disciplinas) {
        mutableStateMapOf<String, String>().apply {
            disciplinas.forEach { d -> put(d, fmtNota(inicial.notasMinimasPorDisciplina[d] ?: 10f)) }
        }
    }

    fun montarConfig(): ConfiguracaoPauta {
        val porDisciplina = inicial.notasMinimasPorDisciplina.toMutableMap()
        mapaNotas.forEach { (d, txt) -> txt.replace(',', '.').toFloatOrNull()?.let { porDisciplina[d] = it } }
        return inicial.copy(
            anexarEstatistica = anexar,
            criterioAvaliado = criterio,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formato,
            notaMinimaLetras = lerNota(notaLetras),
            notaMinimaCiencias = lerNota(notaCiencias),
            notaMinimaPassagemClasse = lerNota(notaPassagem),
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
            PautaSettingsPrefs.guardarConfiguracao(context, montarConfig())
            FontesPauta.guardarSelecionada(context, fonteNome)
            Toast.makeText(context, "Configurações salvas com sucesso!", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .imePadding()
    ) {
        val alturaPainel: Dp = (maxHeight * 0.5f).coerceAtLeast(240.dp)

        Column(Modifier.fillMaxSize()) {
            PreviewFolha(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                tituloPauta = tituloPauta,
                tamanhoFonte = tamanhoFonte,
                espacamento = espacamento,
                abreviarMeio = abreviarMeio,
                maiusculas = maiusculas,
                formato = formato,
                familia = familiaFonte
            )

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
                                    onEscolherFonte = { escolherFonte(it) },
                                    tamanhoFonte = tamanhoFonte,
                                    onTamanhoFonte = { tamanhoFonte = it },
                                    formato = formato,
                                    onFormato = { formato = it }
                                )

                                AbaConfiguracao.NOTAS -> AbaNotas(
                                    tipoPauta = tipoPauta,
                                    disciplinas = disciplinas,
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

// ── PREVIEW (NOMES DE EXEMPLO, SEM CARTÕES) ────────────────────────────────────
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
            Surface(shape = RoundedCornerShape(8.dp), color = Amarelo) {
                Text(
                    text = "$formato • ${tamanhoFonte}pt",
                    color = OnAmarelo,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = corTexto, thickness = 1.dp)
        Spacer(Modifier.height(8.dp))

        NOMES_DEMO.forEachIndexed { index, nomeBruto ->
            val nomeFormatado = SharedPdfHelpers.formatarNomeAlunoCustom(
                nomeCompleto = nomeBruto,
                emMaiusculas = maiusculas,
                abreviarMeio = abreviarMeio,
                espacamentoEntrePalavras = espacamento
            )
            Row(Modifier.padding(vertical = 4.dp)) {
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
    }
}

// ── ABAS (ESTILO WPS: TEXTO + SUBLINHADO AMARELO) ──────────────────────────────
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
                    color = if (ativa) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (ativa) Amarelo else Color.Transparent)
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
    onEscolherFonte: (FonteRemota) -> Unit,
    tamanhoFonte: Int,
    onTamanhoFonte: (Int) -> Unit,
    formato: String,
    onFormato: (String) -> Unit
) {
    TituloSecao("Fonte")
    GrupoCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            SeletorFonte(
                modifier = Modifier.weight(1f),
                fonteNome = fonteNome,
                baixadas = baixadas,
                baixando = baixando,
                onEscolher = onEscolherFonte
            )
            SeletorTamanho(
                modifier = Modifier.width(88.dp),
                tamanho = tamanhoFonte,
                onSelecionar = onTamanhoFonte
            )
        }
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

// ── ABA 3: NOTAS ───────────────────────────────────────────────────────────────
@Composable
private fun AbaNotas(
    tipoPauta: TipoPautaConfiguracao,
    disciplinas: List<String>,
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
    if (tipoPauta == TipoPautaConfiguracao.PAUTA_FREQUENCIA) {
        TituloSecao("Admissão (ADMI. / EXCL.)")
        GrupoCard {
            LinhaNumero("Média mínima de Letras", notaLetras, onNotaLetras)
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaNumero("Média mínima de Ciências", notaCiencias, onNotaCiencias)
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaSwitch("Classificação por Áreas", incluirAreas, onIncluirAreas)
        }
    } else {
        TituloSecao("Passagem de classe")
        GrupoCard {
            LinhaNumero("Média mínima para passar", notaPassagem, onNotaPassagem)
        }
    }

    TituloSecao("Nota mínima por disciplina")
    GrupoCard {
        disciplinas.forEachIndexed { i, disc ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            LinhaNumero(
                titulo = disc,
                valor = mapaNotas[disc] ?: "10",
                onChange = { mapaNotas[disc] = it }
            )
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
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    RadioButton(
                        selected = criterio == op,
                        onClick = { onCriterio(op) },
                        colors = RadioButtonDefaults.colors(selectedColor = AmareloEscuro)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(op.labelResId), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

// ── COMPONENTES REUTILIZÁVEIS (ESTILO CARTÕES AGRUPADOS DO WPS) ───────────────
@Composable
private fun GrupoCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

// Campo estilo Word: "Calibri  ▾"  |  "11  ▾"
@Composable
private fun CampoWord(
    texto: String,
    modifier: Modifier,
    fontFamily: FontFamily?,
    naoBaixada: Boolean,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(46.dp)
            .clip(forma)
            .border(1.dp, MaterialTheme.colorScheme.outline, forma)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp)
    ) {
        Text(
            text = texto,
            fontFamily = fontFamily,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (naoBaixada) {
            Icon(
                Icons.Outlined.CloudDownload,
                contentDescription = "Fonte não baixada",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
    }
}

@Composable
private fun SeletorFonte(
    modifier: Modifier,
    fonteNome: String,
    baixadas: Map<String, Boolean>,
    baixando: List<String>,
    onEscolher: (FonteRemota) -> Unit
) {
    val context = LocalContext.current
    var aberto by remember { mutableStateOf(false) }
    // Fecha o menu quando a fonte escolhida muda (incl. depois de terminar o download)
    LaunchedEffect(fonteNome) { aberto = false }

    Box(modifier) {
        CampoWord(
            texto = fonteNome,
            modifier = Modifier.fillMaxWidth(),
            fontFamily = if (baixadas[fonteNome] == true) FontesPauta.familiaPorNome(context, fonteNome) else null,
            naoBaixada = baixadas[fonteNome] != true,
            onClick = { aberto = true }
        )
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            FontesPauta.todas.forEach { f ->
                val baixada = baixadas[f.nome] == true
                val carregando = f.nome in baixando
                DropdownMenuItem(
                    text = {
                        Text(
                            text = f.nome,
                            fontFamily = if (baixada) FontesPauta.familia(context, f) else null,
                            fontSize = 16.sp,
                            fontWeight = if (f.nome == fonteNome) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = {
                        when {
                            carregando -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = AmareloEscuro
                            )
                            baixada -> Icon(Icons.Outlined.CloudDone, contentDescription = "Baixada", tint = AmareloEscuro)
                            else -> Icon(Icons.Outlined.CloudDownload, contentDescription = "Baixar")
                        }
                    },
                    onClick = {
                        onEscolher(f)
                        if (baixada) aberto = false
                    }
                )
            }
        }
    }
}

@Composable
private fun SeletorTamanho(modifier: Modifier, tamanho: Int, onSelecionar: (Int) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Box(modifier) {
        CampoWord(
            texto = tamanho.toString(),
            modifier = Modifier.fillMaxWidth(),
            fontFamily = null,
            naoBaixada = false,
            onClick = { aberto = true }
        )
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            TAMANHOS_FONTE.forEach { t ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = t.toString(),
                            fontSize = 16.sp,
                            fontWeight = if (t == tamanho) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        onSelecionar(t)
                        aberto = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TituloSecao(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
    )
}

@Composable
private fun LinhaSwitch(titulo: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = titulo,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAmarelo,
                checkedTrackColor = Amarelo,
                checkedBorderColor = Amarelo
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipsLinha(
    opcoes: List<String>,
    selecionada: String,
    onSelecionar: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
    ) {
        opcoes.forEach { op ->
            FilterChip(
                selected = selecionada == op,
                onClick = { onSelecionar(op) },
                label = { Text(op, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Amarelo,
                    selectedLabelColor = OnAmarelo
                )
            )
        }
    }
}

@Composable
private fun LinhaNumero(titulo: String, valor: String, onChange: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = titulo,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = valor,
            onValueChange = { v ->
                if (v.length <= 5 && v.all { it.isDigit() || it == ',' || it == '.' }) onChange(v)
            },
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AmareloEscuro,
                cursorColor = AmareloEscuro
            ),
            modifier = Modifier.width(92.dp)
        )
    }
}
