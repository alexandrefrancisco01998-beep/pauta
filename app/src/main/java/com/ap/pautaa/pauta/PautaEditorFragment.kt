package com.ap.pautaa.pauta

import com.ap.pautaa.configuracoes.BaseFragment
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.ap.pautaa.databinding.ActivityPautaEditorBinding
import com.ap.pautaa.databinding.ChipDiscPillBinding
import com.ap.pautaa.databinding.ChipStepperBinding
import com.ap.pautaa.databinding.ChipTextInputBinding

/**
 * PautaEditorFragment
 *
 * Editor de pauta em branco.
 * Ao clicar em "Baixar PDF" (botão na toolbar da Activity pai),
 * [onGerarPdf] é invocado com os [PautaBrancoPdfGenerator.DadosPauta]
 * e o nome de ficheiro sugerido — a Activity trata de lançar o SAF ZIP.
 *
 * Sem cabeçalho interno (headerPauta removido).
 * Sem botões na toolbar do fragment — botões vivem na Activity pai.
 */
class PautaEditorFragment : BaseFragment() {

    //  Callback injetado pela Activity pai 
    var onGerarPdf: ((PautaBrancoPdfGenerator.DadosPauta, String) -> Unit)? = null

    private var _binding: ActivityPautaEditorBinding? = null
    private val binding get() = _binding!!

    //  Estado da pauta 
    private var numAlunos   = 0
    private var nomeTurma   = ""
    private var classe      = ""
    private var nomeEscola  = ""
    private var anoLetivo   = ""
    private var formato     = "A4"
    private var temExames   = false
    private var numComExame = 0
    private var numSemExame = 0

    data class Disciplina(var nome: String = "", var temExame: Boolean = false)
    private val disciplinas = mutableListOf<Disciplina>()
    private var numDisc = 0

    //  Nav 
    private var tabAtual = -1

    companion object {
        const val TAB_TURMA      = 0
        const val TAB_ESCOLA     = 1
        const val TAB_DISC       = 2
        const val TAB_EXAMES     = 3
        const val TAB_PAPEL      = 4
        const val TRAY_HEIGHT_DP = 52

        fun newInstance(nomeEscola: String = ""): PautaEditorFragment {
            return PautaEditorFragment().apply {
                arguments = Bundle().apply {
                    putString("NOME_ESCOLA", nomeEscola)
                }
            }
        }
    }

    private val limAlunos = mapOf("A1" to 500, "A2" to 250, "A3" to 150, "A4" to 50,  "A5" to 25)
    private val limDisc   = mapOf("A1" to 20,  "A2" to 15,  "A3" to 12,  "A4" to 10,  "A5" to 8)

    // =========================================================================
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = ActivityPautaEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        nomeEscola = arguments?.getString("NOME_ESCOLA") ?: ""

        // Botão voltar na toolbar do fragment
        binding.toolbar.setNavigationOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.webViewPauta.settings.apply {
            javaScriptEnabled    = false
            useWideViewPort      = true
            loadWithOverviewMode = false
        }
        binding.webViewPauta.isHorizontalScrollBarEnabled = true
        binding.webViewPauta.scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY

        // Não há setupToolbarButtons() — botões vivem na Activity pai
        setupBottomNav()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    //  Bottom Nav 
    private fun setupBottomNav() {
        listOf(
            binding.navTurma  to TAB_TURMA,
            binding.navEscola to TAB_ESCOLA,
            binding.navDisc   to TAB_DISC,
            binding.navExames to TAB_EXAMES,
            binding.navPapel  to TAB_PAPEL
        ).forEach { (view, tab) -> view.setOnClickListener { selectTab(tab) } }
    }

    private fun selectTab(tab: Int) {
        val mesmoTab = tabAtual == tab
        tabAtual = if (mesmoTab) -1 else tab
        atualizarIndicadores()
        if (tabAtual == -1) fecharTray() else abrirTray(tabAtual)
    }

    private fun atualizarIndicadores() {
        val ctx = requireContext()
        val indicators = listOf(binding.indicatorTurma, binding.indicatorEscola,
            binding.indicatorDisc, binding.indicatorExames, binding.indicatorPapel)
        val icons = listOf(binding.iconTurma, binding.iconEscola,
            binding.iconDisc, binding.iconExames, binding.iconPapel)
        indicators.forEachIndexed { i, view ->
            val sel = i == tabAtual
            view.isVisible = sel
            icons[i].setColorFilter(ContextCompat.getColor(ctx,
                if (sel) R.color.color_accent else R.color.color_text_secondary))
        }
    }

    //  Tray 
    private fun abrirTray(tab: Int) {
        val tray      = binding.chipTray
        val container = binding.chipContainer
        val px        = (TRAY_HEIGHT_DP * resources.displayMetrics.density).toInt()
        tray.layoutParams.height = px
        tray.isVisible = true
        tray.requestLayout()
        container.removeAllViews()
        buildChips(tab, container)
        esconderTeclado()
    }

    private fun fecharTray() {
        binding.chipTray.isVisible = false
        esconderTeclado()
    }

    //  Build Chips 
    private fun buildChips(tab: Int, container: LinearLayout) {
        when (tab) {
            TAB_TURMA  -> buildTurmaChips(container)
            TAB_ESCOLA -> buildEscolaChips(container)
            TAB_DISC   -> buildDiscChips(container)
            TAB_EXAMES -> buildExamesChips(container)
            TAB_PAPEL  -> buildPapelChips(container)
        }
    }

    private fun buildTurmaChips(c: LinearLayout) {
        addStepper(c, numAlunos, "alunos", 1, limAlunos[formato] ?: 50) { v ->
            numAlunos = v; renderTabela()
        }
        addTextChip(c, "T", "Turma A",   nomeTurma, 10) { nomeTurma = it; renderTabela() }
        addTextChip(c, "C", "8ª Classe", classe,    14) { classe    = it; renderTabela() }
    }

    private fun buildEscolaChips(c: LinearLayout) {
        addTextChip(c, "E", "Nome da escola", nomeEscola, 40) { nomeEscola = it; renderTabela() }
        addTextChip(c, "A", "Ano letivo", anoLetivo, 4,
            InputType.TYPE_CLASS_NUMBER) { anoLetivo = it; renderTabela() }
    }

    private fun buildDiscChips(c: LinearLayout) {
        addStepper(c, numDisc, "disc.", 1, limDisc[formato] ?: 10) { v ->
            numDisc = v
            while (disciplinas.size < numDisc) disciplinas.add(Disciplina())
            if (disciplinas.size > numDisc) disciplinas.subList(numDisc, disciplinas.size).clear()
            c.removeAllViews(); buildDiscChips(c); renderTabela()
        }
        for (i in 0 until numDisc) addDiscPill(c, i)
    }

    private fun buildExamesChips(c: LinearLayout) {
        c.addView(inflateToggle(c, temExames, "Com Exames") { on ->
            temExames = on; c.removeAllViews(); buildExamesChips(c); renderTabela()
        })
        if (temExames) {
            addStepper(c, numComExame, "c/ exame", 0, numDisc) { v -> numComExame = v; renderTabela() }
            addStepper(c, numSemExame, "s/ exame", 0, numDisc) { v -> numSemExame = v; renderTabela() }
        }
    }

    private fun buildPapelChips(c: LinearLayout) {
        val ctx = requireContext()
        val formatos = arrayOf("A1", "A2", "A3", "A4", "A5")
        val chip = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background  = ContextCompat.getDrawable(ctx, R.drawable.bg_chip_focus)
            setPadding(dp(8), 0, dp(12), 0)
            layoutParams = LinearLayout.LayoutParams(WRAP, MATCH).also { it.marginEnd = dp(8) }
        }
        chip.addView(TextView(ctx).apply {
            text = "A"; textSize = 13f
            layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).also { it.marginEnd = dp(5) }
        })
        chip.addView(Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_item, formatos)
                .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            setSelection(formatos.indexOf(formato).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    formato = formatos[pos]; renderTabela()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
            setPopupBackgroundResource(R.color.color_surface)
        })
        c.addView(chip)
    }

    //  Helpers de chip 
    private fun addStepper(
        parent: LinearLayout, initialValue: Int, label: String,
        min: Int, max: Int, onChange: (Int) -> Unit
    ) {
        val b = ChipStepperBinding.inflate(layoutInflater, parent, false)
        var value = initialValue
        b.tvValue.text = value.toString(); b.tvLabel.text = label
        b.btnMinus.setOnClickListener {
            if (value > min) { value--; b.tvValue.text = value.toString(); onChange(value) }
        }
        b.btnPlus.setOnClickListener {
            if (value < max) { value++; b.tvValue.text = value.toString(); onChange(value) }
        }
        parent.addView(b.root)
    }

    private fun addTextChip(
        parent: LinearLayout, emoji: String, hint: String,
        currentValue: String, maxLen: Int,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        onChange: (String) -> Unit
    ) {
        val b = ChipTextInputBinding.inflate(layoutInflater, parent, false)
        b.tvEmoji.text = emoji; b.etChipInput.hint = hint
        b.etChipInput.setText(currentValue); b.etChipInput.inputType = inputType
        b.etChipInput.filters = arrayOf(android.text.InputFilter.LengthFilter(maxLen))
        b.etChipInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { onChange(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b2: Int, c: Int) {}
        })
        parent.addView(b.root)
    }

    private fun addDiscPill(parent: LinearLayout, index: Int) {
        val disc = disciplinas[index]
        val b    = ChipDiscPillBinding.inflate(layoutInflater, parent, false)
        b.tvDiscNum.text = "${index + 1}"; b.etDiscName.hint = "Disc ${index + 1}"
        b.etDiscName.setText(disc.nome); b.dotExame.isActivated = disc.temExame
        b.etDiscName.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                disciplinas[index].nome = s?.toString() ?: ""; renderTabela()
            }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b2: Int, c: Int) {}
        })
        b.dotExame.setOnClickListener {
            disciplinas[index].temExame = !disciplinas[index].temExame
            b.dotExame.isActivated = disciplinas[index].temExame; renderTabela()
        }
        parent.addView(b.root)
    }

    private fun inflateToggle(
        parent: LinearLayout, isOn: Boolean, label: String,
        onToggle: (Boolean) -> Unit
    ): View {
        val ctx = requireContext()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background  = ContextCompat.getDrawable(ctx,
                if (isOn) R.drawable.bg_toggle_on else R.drawable.bg_toggle_off)
            setPadding(dp(10), 0, dp(12), 0)
            layoutParams = LinearLayout.LayoutParams(WRAP, MATCH).also { it.marginEnd = dp(8) }
            isClickable = true; isFocusable = true
        }
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(14)).also { it.marginEnd = dp(7) }
            background   = ContextCompat.getDrawable(ctx, R.drawable.bg_dot)
            isActivated  = isOn
        })
        root.addView(TextView(ctx).apply {
            text = label; textSize = 11f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx,
                if (isOn) R.color.color_primary else R.color.color_text_secondary))
        })
        root.setOnClickListener { onToggle(!isOn) }
        return root
    }

    // =========================================================================
    //  Render Tabela 
    // =========================================================================

    private fun renderTabela() {
        val semDados = numAlunos == 0 && numDisc == 0
        binding.emptyState.isVisible   = semDados
        binding.webViewPauta.isVisible = !semDados
        if (semDados) { binding.webViewPauta.loadData("", "text/html", "utf-8"); return }

        binding.webViewPauta.loadDataWithBaseURL(null, construirHtml(), "text/html", "utf-8", null)
        binding.tvMaisLinhas.isVisible = false
    }

    // =========================================================================
    //  HTML da tabela 
    // =========================================================================

    private fun construirHtml(): String {
        val sb = StringBuilder()
        sb.append("""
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
        """.trimIndent())

        if (temExames) htmlComExames(sb) else htmlSimples(sb)

        sb.append("</table></body></html>")
        return sb.toString()
    }

    private fun htmlSimples(sb: StringBuilder) {
        sb.append("<tr>")
        sb.append("""<th class="h1" rowspan="2">N°</th>""")
        sb.append("""<th class="h1" rowspan="2" style="text-align:left">NOME COMPLETO</th>""")
        for (i in 0 until numDisc) {
            val nome = disciplinas.getOrNull(i)?.nome?.ifEmpty { "D${i+1}" }?.uppercase() ?: "D${i+1}"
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
            val nome = disciplinas.getOrNull(i)?.nome?.ifEmpty { "D${i+1}" }?.uppercase() ?: "D${i+1}"
            sb.append("""<th class="h1" colspan="4">${nome.esc()}</th>""")
        }
        for (j in numComExame until numComExame + numSemExame) {
            val nome = disciplinas.getOrNull(j)?.nome?.ifEmpty { "D${j+1}" }?.uppercase() ?: "D${j+1}"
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

    //  PDF — chamado pela Activity pai via botão Baixar PDF 
    fun gerarPDF() {
        if (numAlunos == 0 || numDisc == 0) {
            Toast.makeText(requireContext(), getString(R.string.preencha_alunos_e_disciplinas), Toast.LENGTH_SHORT).show()
            return
        }
        val dados = PautaBrancoPdfGenerator.DadosPauta(
            numAlunos              = numAlunos,
            numDisciplinas         = numDisc,
            nomeTurmaCustom        = nomeTurma.ifEmpty { "TURMA" },
            classe                 = classe.ifEmpty { "1ª CLASSE" },
            formato                = formato,
            temExames              = temExames,
            numDisciplinasComExame = numComExame,
            numDisciplinasSemExame = numSemExame
        )
        val fileName = "pauta_${formato}_${dados.classe.replace(" ", "")}" +
                "_${dados.nomeTurmaCustom}_${numAlunos}al_${System.currentTimeMillis()}.pdf"

        onGerarPdf?.invoke(dados, fileName)
    }

    //  Reset — chamado pela Activity pai via botão Resetar 
    fun resetar() {
        numAlunos = 0; nomeTurma = ""; classe = ""
        nomeEscola = arguments?.getString("NOME_ESCOLA") ?: ""
        anoLetivo = ""; formato = "A4"
        temExames = false; numComExame = 0; numSemExame = 0
        numDisc = 0; disciplinas.clear()
        tabAtual = -1
        atualizarIndicadores(); fecharTray(); renderTabela()
        Toast.makeText(requireContext(), "Reiniciado", Toast.LENGTH_SHORT).show()
    }

    //  Utils 
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun esconderTeclado() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        activity?.currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    private val WRAP  = ViewGroup.LayoutParams.WRAP_CONTENT
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
}