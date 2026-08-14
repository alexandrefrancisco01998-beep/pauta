package com.ap.pautaa.main.ui.pauta

import android.view.View
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * PautaEditorState
 *
 * Estado + lógica do editor de pauta em branco. Substitui os campos privados
 * e os métodos [gerarPDF]/[resetar] que existiam em `PautaEditorFragment`.
 * Um mesmo `PautaEditorState` é criado (via `remember`) em [PautaScreen] e
 * passado tanto para [PautaEditorContent] como para os botões da toolbar
 * (Baixar PDF / Resetar), tal como antes a Activity chamava
 * `editorFragmentRef?.gerarPDF()` / `.resetar()`.
 */
class PautaEditorState(
    nomeEscolaInicial: String,
    private val onGerarPdf: (dados: PautaBrancoPdfGenerator.DadosPauta, fileName: String) -> Unit
) {
    data class Disciplina(var nome: String = "", var temExame: Boolean = false)

    companion object {
        val LIMITE_ALUNOS = mapOf("A1" to 500, "A2" to 250, "A3" to 150, "A4" to 50, "A5" to 25)
        val LIMITE_DISC = mapOf("A1" to 20, "A2" to 15, "A3" to 12, "A4" to 10, "A5" to 8)
        val FORMATOS = listOf("A1", "A2", "A3", "A4", "A5")
        const val TAB_TURMA = 0
        const val TAB_ESCOLA = 1
        const val TAB_DISC = 2
        const val TAB_EXAMES = 3
        const val TAB_PAPEL = 4
    }

    private val nomeEscolaInicial = nomeEscolaInicial

    var numAlunos by mutableStateOf(0)
    var nomeTurma by mutableStateOf("")
    var classe by mutableStateOf("")
    var nomeEscola by mutableStateOf(nomeEscolaInicial)
    var anoLetivo by mutableStateOf("")
    var formato by mutableStateOf("A4")
    var temExames by mutableStateOf(false)
    var numComExame by mutableStateOf(0)
    var numSemExame by mutableStateOf(0)
    var numDisc by mutableStateOf(0)
    val disciplinas = mutableStateListOf<Disciplina>()
    var tabAtual by mutableStateOf(-1)

    fun definirNumDisc(v: Int) {
        numDisc = v
        while (disciplinas.size < numDisc) disciplinas.add(Disciplina())
        if (disciplinas.size > numDisc) {
            while (disciplinas.size > numDisc) disciplinas.removeAt(disciplinas.lastIndex)
        }
    }

    /** Gera o HTML de pré-visualização da pauta (igual à lógica original). */
    fun construirHtml(): String {
        val sb = StringBuilder()
        sb.append(
            """
<!DOCTYPE html><html><head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <style>
        body  { margin:0; padding:4px; background:#fff; font-family:sans-serif; }
        table { border-collapse:collapse; white-space:nowrap; }
        th, td {
            border: 1px solid #BDD7EE;
            padding: 3px 5px;
            font-size: 9px;
            text-align: center;
            vertical-align: middle;
        }
        .h1  { background:#1F3864; color:#fff; font-weight:bold; font-size:8px; }
        .h2  { background:#2C4E8A; color:#fff; font-weight:bold; font-size:7px; }
        .h1v {
            background:#1F3864; color:#fff; font-weight:bold; font-size:7px;
            writing-mode:vertical-rl;
            transform:rotate(180deg);
            white-space:nowrap;
            height:52px; width:20px;
        }
        .comp { background:#375623; color:#fff; font-weight:bold; font-size:8px; }
        .mg   { background:#7F6000; color:#fff; font-weight:bold; font-size:8px; }
        .res  { background:#1F3864; color:#fff; font-weight:bold; font-size:8px; }
        .num  { color:#595959; font-weight:bold; font-size:8px; min-width:22px; }
        .nome { text-align:left; min-width:110px; }
        .par  { background:#DCE6F1; }
        .imp  { background:#ffffff; }
        .d-comp { background:#E2EFDA; min-width:26px; }
        .d-mg   { background:#FFF2CC; min-width:18px; }
        .d-res  { background:#DDEEF7; min-width:36px; }
    </style></head><body>
    <table>
        """.trimIndent()
        )

        if (temExames) htmlComExames(sb) else htmlSimples(sb)

        sb.append("</table></body></html>")
        return sb.toString()
    }

    private fun htmlSimples(sb: StringBuilder) {
        sb.append("<tr>")
        sb.append("""<th class="h1" rowspan="2">N°</th>""")
        sb.append("""<th class="h1" rowspan="2" style="text-align:left">NOME COMPLETO</th>""")
        for (i in 0 until numDisc) {
            val nome = disciplinas.getOrNull(i)?.nome?.ifEmpty { "D${i + 1}" }?.uppercase() ?: "D${i + 1}"
            sb.append("""<th class="h1" colspan="4">${nome.esc()}</th>""")
        }
        sb.append("""<th class="comp" rowspan="2">MG</th>""")
        sb.append("""<th class="res"  rowspan="2">RESULTADO</th>""")
        sb.append("</tr>")

        sb.append("<tr>")
        repeat(numDisc) {
            listOf("1°T", "2°T", "3°T", "NF").forEach { t ->
                sb.append("""<th class="h2">$t</th>""")
            }
        }
        sb.append("</tr>")

        for (r in 1..numAlunos) {
            val rc = if (r % 2 == 0) "par" else "imp"
            sb.append("""<tr class="$rc">""")
            sb.append("""<td class="num">$r</td>""")
            sb.append("""<td class="nome"></td>""")
            repeat(numDisc) { repeat(4) { sb.append("<td></td>") } }
            sb.append("""<td class="d-comp"></td>""")
            sb.append("""<td class="d-res"></td>""")
            sb.append("</tr>")
        }
    }

    private fun htmlComExames(sb: StringBuilder) {
        sb.append("<tr>")
        sb.append("""<th class="h1" rowspan="3">N°</th>""")
        sb.append("""<th class="h1" rowspan="3" style="text-align:left">NOME COMPLETO</th>""")
        repeat(numComExame) { i ->
            val nome = disciplinas.getOrNull(i)?.nome?.ifEmpty { "D${i + 1}" }?.uppercase() ?: "D${i + 1}"
            sb.append("""<th class="h1" colspan="4">${nome.esc()}</th>""")
        }
        for (j in numComExame until numComExame + numSemExame) {
            val nome = disciplinas.getOrNull(j)?.nome?.ifEmpty { "D${j + 1}" }?.uppercase() ?: "D${j + 1}"
            sb.append("""<th class="h1v" rowspan="3">${nome.esc()}</th>""")
        }
        sb.append("""<th class="comp" rowspan="3">COMP.</th>""")
        sb.append("""<th class="mg"   rowspan="3">MG</th>""")
        sb.append("""<th class="res"  rowspan="3">RESULTADO</th>""")
        sb.append("</tr>")

        sb.append("<tr>")
        repeat(numComExame) {
            sb.append("""<th class="h2" rowspan="2">Freq</th>""")
            sb.append("""<th class="h2" colspan="2">Exame</th>""")
            sb.append("""<th class="h2" rowspan="2">M</th>""")
        }
        sb.append("</tr>")

        sb.append("<tr>")
        repeat(numComExame) {
            sb.append("""<th class="h2">1ªCh</th>""")
            sb.append("""<th class="h2">2ªCh</th>""")
        }
        sb.append("</tr>")

        for (r in 1..numAlunos) {
            val rc = if (r % 2 == 0) "par" else "imp"
            sb.append("""<tr class="$rc">""")
            sb.append("""<td class="num">$r</td>""")
            sb.append("""<td class="nome"></td>""")
            repeat(numComExame) { repeat(4) { sb.append("<td></td>") } }
            repeat(numSemExame) { sb.append("<td></td>") }
            sb.append("""<td class="d-comp"></td>""")
            sb.append("""<td class="d-mg"></td>""")
            sb.append("""<td class="d-res"></td>""")
            sb.append("</tr>")
        }
    }

    private fun String.esc() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    /** Chamado pelo botão "Baixar PDF" da toolbar em [PautaScreen]. */
    fun gerarPDF(context: android.content.Context) {
        if (numAlunos == 0 || numDisc == 0) {
            Toast.makeText(context, "Preencha o número de alunos e disciplinas", Toast.LENGTH_SHORT).show()
            return
        }
        val dados = PautaBrancoPdfGenerator.DadosPauta(
            numAlunos = numAlunos,
            numDisciplinas = numDisc,
            nomeTurmaCustom = nomeTurma.ifEmpty { "TURMA" },
            classe = classe.ifEmpty { "1ª CLASSE" },
            formato = formato,
            temExames = temExames,
            numDisciplinasComExame = numComExame,
            numDisciplinasSemExame = numSemExame
        )
        val fileName = "pauta_${formato}_${dados.classe.replace(" ", "")}" +
            "_${dados.nomeTurmaCustom}_${numAlunos}al_${System.currentTimeMillis()}.pdf"

        onGerarPdf(dados, fileName)
    }

    /** Chamado pelo botão "Resetar" da toolbar em [PautaScreen]. */
    fun resetar(context: android.content.Context) {
        numAlunos = 0; nomeTurma = ""; classe = ""
        nomeEscola = nomeEscolaInicial
        anoLetivo = ""; formato = "A4"
        temExames = false; numComExame = 0; numSemExame = 0
        numDisc = 0; disciplinas.clear()
        tabAtual = -1
        Toast.makeText(context, "Reiniciado", Toast.LENGTH_SHORT).show()
    }
}

/**
 * PautaEditorContent
 *
 * UI do editor de pauta em branco — substitui `activity_pauta_editor.xml` +
 * os chips XML (`chip_stepper.xml`, `chip_text_input.xml`, `chip_disc_pill.xml`).
 * A pré-visualização da tabela continua a ser feita com um WebView (mesma
 * lógica de HTML/CSS de antes), mas criado programaticamente via
 * [AndroidView] — não precisa de nenhum layout XML.
 */
@Composable
fun PautaEditorContent(state: PautaEditorState, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        // ---------- Pré-visualização ----------
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.numAlunos == 0 && state.numDisc == 0) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Defina o número de alunos e disciplinas para pré-visualizar a pauta",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(32.dp)
                    )
                }
            } else {
                val html = state.construirHtml()
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = false
                            isHorizontalScrollBarEnabled = true
                            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                        }
                    },
                    update = { webView ->
                        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                    }
                )
            }
        }

        // ---------- Chip tray (campos do separador ativo) ----------
        if (state.tabAtual != -1) {
            Surface(tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (state.tabAtual) {
                        PautaEditorState.TAB_TURMA -> ChipsTurma(state)
                        PautaEditorState.TAB_ESCOLA -> ChipsEscola(state)
                        PautaEditorState.TAB_DISC -> ChipsDisciplinas(state)
                        PautaEditorState.TAB_EXAMES -> ChipsExames(state)
                        PautaEditorState.TAB_PAPEL -> ChipsPapel(state)
                    }
                }
            }
        }

        // ---------- Navegação inferior ----------
        NavigationBar {
            NavItem(state, PautaEditorState.TAB_TURMA, "Turma")
            NavItem(state, PautaEditorState.TAB_ESCOLA, "Escola")
            NavItem(state, PautaEditorState.TAB_DISC, "Disc.")
            NavItem(state, PautaEditorState.TAB_EXAMES, "Exames")
            NavItem(state, PautaEditorState.TAB_PAPEL, "Papel")
        }
    }
}

@Composable
private fun RowScope.NavItem(state: PautaEditorState, tab: Int, label: String) {
    val selecionado = state.tabAtual == tab
    NavigationBarItem(
        selected = selecionado,
        onClick = { state.tabAtual = if (selecionado) -1 else tab },
        icon = {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        if (selecionado) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = androidx.compose.foundation.shape.CircleShape
                    )
            )
        },
        label = { Text(label) }
    )
}

@Composable
private fun ChipsTurma(state: PautaEditorState) {
    StepperChip(
        valor = state.numAlunos,
        label = "alunos",
        min = 1,
        max = PautaEditorState.LIMITE_ALUNOS[state.formato] ?: 50,
        onChange = { state.numAlunos = it }
    )
    Spacer(Modifier.width(8.dp))
    TextChip(valor = state.nomeTurma, hint = "Turma A", maxLen = 10) { state.nomeTurma = it }
    Spacer(Modifier.width(8.dp))
    TextChip(valor = state.classe, hint = "8ª Classe", maxLen = 14) { state.classe = it }
}

@Composable
private fun ChipsEscola(state: PautaEditorState) {
    TextChip(valor = state.nomeEscola, hint = "Nome da escola", maxLen = 40) { state.nomeEscola = it }
    Spacer(Modifier.width(8.dp))
    TextChip(
        valor = state.anoLetivo, hint = "Ano letivo", maxLen = 4,
        teclado = KeyboardType.Number
    ) { state.anoLetivo = it }
}

@Composable
private fun ChipsDisciplinas(state: PautaEditorState) {
    StepperChip(
        valor = state.numDisc,
        label = "disc.",
        min = 1,
        max = PautaEditorState.LIMITE_DISC[state.formato] ?: 10,
        onChange = { state.definirNumDisc(it) }
    )
    Spacer(Modifier.width(8.dp))
    for (i in 0 until state.numDisc) {
        DiscPillChip(state, i)
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun ChipsExames(state: PautaEditorState) {
    ToggleChip(isOn = state.temExames, label = "Com Exames") { state.temExames = it }
    if (state.temExames) {
        Spacer(Modifier.width(8.dp))
        StepperChip(valor = state.numComExame, label = "c/ exame", min = 0, max = state.numDisc) {
            state.numComExame = it
        }
        Spacer(Modifier.width(8.dp))
        StepperChip(valor = state.numSemExame, label = "s/ exame", min = 0, max = state.numDisc) {
            state.numSemExame = it
        }
    }
}

@Composable
private fun ChipsPapel(state: PautaEditorState) {
    var menuAberto by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { menuAberto = true },
            label = { Text("Formato: ${state.formato}") }
        )
        DropdownMenu(expanded = menuAberto, onDismissRequest = { menuAberto = false }) {
            PautaEditorState.FORMATOS.forEach { fmt ->
                DropdownMenuItem(text = { Text(fmt) }, onClick = { state.formato = fmt; menuAberto = false })
            }
        }
    }
}

@Composable
private fun StepperChip(valor: Int, label: String, min: Int, max: Int, onChange: (Int) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, tonalElevation = 1.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            IconButton(onClick = { if (valor > min) onChange(valor - 1) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "Diminuir")
            }
            Text("$valor", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = { if (valor < max) onChange(valor + 1) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Aumentar")
            }
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun TextChip(
    valor: String,
    hint: String,
    maxLen: Int,
    teclado: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = valor,
        onValueChange = { if (it.length <= maxLen) onChange(it) },
        placeholder = { Text(hint) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        modifier = Modifier.width(140.dp)
    )
}

@Composable
private fun DiscPillChip(state: PautaEditorState, index: Int) {
    val disc = state.disciplinas.getOrNull(index) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${index + 1}", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(4.dp))
        OutlinedTextField(
            value = disc.nome,
            onValueChange = { novo ->
                state.disciplinas[index] = disc.copy(nome = novo)
            },
            placeholder = { Text("Disc ${index + 1}") },
            singleLine = true,
            modifier = Modifier.width(120.dp)
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clickable {
                    state.disciplinas[index] = disc.copy(temExame = !disc.temExame)
                }
                .background(
                    if (disc.temExame) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = androidx.compose.foundation.shape.CircleShape
                )
        )
    }
}

@Composable
private fun ToggleChip(isOn: Boolean, label: String, onToggle: (Boolean) -> Unit) {
    FilterChip(selected = isOn, onClick = { onToggle(!isOn) }, label = { Text(label) })
}
