package com.ap.pautaa
import com.ap.pautaa.configuracoes.BaseActivity
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import java.text.SimpleDateFormat
import java.util.*
import android.text.TextWatcher
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.textfield.TextInputEditText

class Nivel : BaseActivity() {
    private lateinit var containerClasses: LinearLayout
    private lateinit var btnAdicionarClasse: FloatingActionButton
    private lateinit var btnGerarPDF: ExtendedFloatingActionButton
    private var contadorClasses = 1
    private val classes = mutableListOf<ClasseData>()
    private lateinit var toolbar: MaterialToolbar

    // SAF launcher para criar documento PDF
    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            gerarPDFParaUri(it)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_nivel)
        initializeViews()
        setupClickListeners()
        // Adicionar primeira classe automaticamente
        adicionarClasse()

        setupToolbar()
    }

    private fun initializeViews() {
        containerClasses = findViewById(R.id.containerClasses)
        btnAdicionarClasse = findViewById(R.id.btnAdicionarClasse)
        btnGerarPDF = findViewById(R.id.btnGerarPDF)
        toolbar = findViewById(R.id.toolbar)
    }

    private fun setupClickListeners() {
        btnAdicionarClasse.setOnClickListener { adicionarClasse() }
        btnGerarPDF.setOnClickListener {
            salvarTodasClasses()
            coletarDados()
            if (classes.isEmpty()) {
                Toast.makeText(this, getString(R.string.adicione_pelo_menos_uma_classe_antes_de_gerar_o_pd), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Usar SAF para escolher onde salvar o PDF
            val fileName = "AproveitamentoPedagogico_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"
            createDocumentLauncher.launch(fileName)
        }
    }

    private fun adicionarClasse() {
        val inflater = LayoutInflater.from(this)
        val classeView = inflater.inflate(R.layout.classe_form_carousel, null)

        // Configurar título da classe
        val tituloClasse = classeView.findViewById<TextView>(R.id.tituloClasse)
        tituloClasse.text = "Classe $contadorClasses"

        // Configurar carrossel interno da classe
        setupClasseCarousel(classeView, contadorClasses)


        // Adicionar botão remover se não for a primeira classe
        if (contadorClasses > 1) {
            adicionarBotaoRemover(classeView)
        }

        // Adicionar nova classe ao container
        containerClasses.addView(classeView)

        contadorClasses++

        // Inicializar classe na lista de dados
        val novaClasse = ClasseData()
        novaClasse.nome = "Classe ${classes.size + 1}"
        classes.add(novaClasse)
    }

    private fun setupClasseCarousel(classeView: View, numeroClasse: Int) {
        val carouselContainer = classeView.findViewById<LinearLayout>(R.id.carouselContainer)
        val btnPrevious = classeView.findViewById<ImageButton>(R.id.btnPrevious)
        val btnNext = classeView.findViewById<ImageButton>(R.id.btnNext)
        val indicatorContainer = classeView.findViewById<LinearLayout>(R.id.indicatorContainer)
        val currentSectionTitle = classeView.findViewById<TextView>(R.id.currentSectionTitle)
        val sectionsContainer = classeView.findViewById<LinearLayout>(R.id.sectionsContainer)

        // Criar as seções do carrossel
        val sections = createClassSections(classeView, numeroClasse)
        var currentSectionIndex = 0

        // Adicionar seções ao container
        sections.forEach { section ->
            section.visibility = View.GONE
            sectionsContainer.addView(section)
        }

        // Mostrar primeira seção
        if (sections.isNotEmpty()) {
            sections[0].visibility = View.VISIBLE
        }

        // Configurar indicadores
        updateSectionIndicators(indicatorContainer, sections.size, currentSectionIndex) { index ->
            navigateToSection(sections, currentSectionIndex, index, currentSectionTitle, btnPrevious, btnNext, indicatorContainer)
            currentSectionIndex = index
        }

        // Configurar navegação
        btnPrevious.setOnClickListener {
            if (currentSectionIndex > 0) {
                navigateToSection(sections, currentSectionIndex, currentSectionIndex - 1, currentSectionTitle, btnPrevious, btnNext, indicatorContainer)
                currentSectionIndex--
            }
        }

        btnNext.setOnClickListener {
            if (currentSectionIndex < sections.size - 1) {
                navigateToSection(sections, currentSectionIndex, currentSectionIndex + 1, currentSectionTitle, btnPrevious, btnNext, indicatorContainer)
                currentSectionIndex++
            }
        }

        // Configurar título inicial e botões
        updateSectionTitle(currentSectionTitle, currentSectionIndex)
        updateSectionNavigationButtons(btnPrevious, btnNext, currentSectionIndex, sections.size)
    }

    private fun createClassSections(classeView: View, numeroClasse: Int): List<View> {
        val inflater = LayoutInflater.from(this)
        val sections = mutableListOf<View>()

        // Seção 1: Informações Básicas
        val section1 = inflater.inflate(R.layout.section_info_basicas, null)
        val etNomeClasse = section1.findViewById<TextInputEditText>(R.id.etNomeClasse)
        etNomeClasse.hint = "Nome da Classe $numeroClasse"
        sections.add(section1)

        // Seção 2: Matrículas e Entradas
        val section2 = inflater.inflate(R.layout.section_matriculas_entradas, null)
        setupCalculationListeners(section2, classeView)
        sections.add(section2)

        // Seção 3: Saídas
        val section3 = inflater.inflate(R.layout.section_saidas, null)
        setupCalculationListeners(section3, classeView)
        sections.add(section3)

        // Seção 4: Avaliações e Resultados
        val section4 = inflater.inflate(R.layout.section_avaliacoes, null)

        // *** CONFIGURAR CAMPOS AVALIADOS COMO SOMENTE LEITURA ***
        val etAvalM = section4.findViewById<EditText>(R.id.etAvalM)
        val etAvalHM = section4.findViewById<EditText>(R.id.etAvalHM)

        // Tornar campos não editáveis
        etAvalM?.apply {
            isEnabled = false
            isFocusable = false
            isFocusableInTouchMode = false
            setBackgroundColor(ContextCompat.getColor(this@Nivel, R.color.color_primary_light))
            setTextColor(ContextCompat.getColor(this@Nivel, R.color.color_primary_light))
            hint = "Calculado automaticamente"
        }

        etAvalHM?.apply {
            isEnabled = false
            isFocusable = false
            isFocusableInTouchMode = false
            setBackgroundColor(ContextCompat.getColor(this@Nivel, R.color.color_primary_light))
            setTextColor(ContextCompat.getColor(this@Nivel, R.color.color_primary_light))
            hint = "Calculado automaticamente"
        }

        // Configurar listeners apenas para campos editáveis (posM, posHM)
        setupCalculationListeners(section4, classeView)
        sections.add(section4)

        // Seção 5: Resumo/Percentagens
        val section5 = inflater.inflate(R.layout.section_resumo, null)
        sections.add(section5)



        return sections
    }

    private fun navigateToSection(
        sections: List<View>,
        oldIndex: Int,
        newIndex: Int,
        titleView: TextView,
        btnPrevious: ImageButton,
        btnNext: ImageButton,
        indicatorContainer: LinearLayout
    ) {
        if (newIndex < 0 || newIndex >= sections.size) return

        // Ocultar seção atual
        sections[oldIndex].visibility = View.GONE

        // Mostrar nova seção
        sections[newIndex].visibility = View.VISIBLE

        // Atualizar UI
        updateSectionTitle(titleView, newIndex)
        updateSectionNavigationButtons(btnPrevious, btnNext, newIndex, sections.size)
        updateSectionIndicators(indicatorContainer, sections.size, newIndex) { index ->
            navigateToSection(sections, newIndex, index, titleView, btnPrevious, btnNext, indicatorContainer)
        }
    }

    private fun updateSectionTitle(titleView: TextView, sectionIndex: Int) {
        val titles = arrayOf(
            "Informações Básicas",
            "Matrículas e Entradas",
            "Saídas",
            "Avaliações",
            "Resumo"
        )
        titleView.text = titles.getOrNull(sectionIndex) ?: "Seção ${sectionIndex + 1}"
    }

    private fun updateSectionNavigationButtons(btnPrevious: ImageButton, btnNext: ImageButton, currentIndex: Int, totalSections: Int) {
        btnPrevious.isEnabled = currentIndex > 0
        btnNext.isEnabled = currentIndex < totalSections - 1

        btnPrevious.alpha = if (btnPrevious.isEnabled) 1.0f else 0.5f
        btnNext.alpha = if (btnNext.isEnabled) 1.0f else 0.5f
    }

    private fun updateSectionIndicators(container: LinearLayout, totalSections: Int, currentIndex: Int, onClickListener: (Int) -> Unit) {
        container.removeAllViews()

        for (i in 0 until totalSections) {
            val indicator = View(this)
            val params = LinearLayout.LayoutParams(16, 16)
            params.marginEnd = 8
            indicator.layoutParams = params

            indicator.background = ContextCompat.getDrawable(
                this,
                if (i == currentIndex) R.drawable.indicator_active else R.drawable.indicator_inactive
            )

            indicator.setOnClickListener { onClickListener(i) }
            container.addView(indicator)
        }
    }

    private fun setupCalculationListeners(sectionView: View, classeMainView: View) {
        // Lista de campos editáveis que devem disparar recálculo
        val editTextIds = listOf(
            // Matrículas e Entradas
            R.id.etMatM, R.id.etMatHM, R.id.etEntM, R.id.etEntHM,
            // Saídas
            R.id.etDesM, R.id.etDesHM, R.id.etTransM, R.id.etTransHM,
            R.id.etOutrosM, R.id.etOutrosHM,
            // Resultados Positivos (editáveis)
            R.id.etPosM, R.id.etPosHM
            // NOTA: etAvalM e etAvalHM são calculados automaticamente, não precisam de listeners
        )

        editTextIds.forEach { id ->
            val editText = sectionView.findViewById<EditText>(id)
            editText?.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    calcularTudoAutomaticamente(classeMainView)
                }
            })
        }
    }

    private fun calcularTudoAutomaticamente(classeMainView: View) {
        try {
            val sectionsContainer = classeMainView.findViewById<LinearLayout>(R.id.sectionsContainer)

            // 1. Obter valores de entrada
            val matM = getIntValueFromSections(sectionsContainer, R.id.etMatM)
            val matHM = getIntValueFromSections(sectionsContainer, R.id.etMatHM) // Total inicial (H+M)
            val entM = getIntValueFromSections(sectionsContainer, R.id.etEntM)
            val entHM = getIntValueFromSections(sectionsContainer, R.id.etEntHM) // Entradas de homens

            // 2. Obter valores de saída
            val desM = getIntValueFromSections(sectionsContainer, R.id.etDesM)
            val desHM = getIntValueFromSections(sectionsContainer, R.id.etDesHM) // Desistências de homens
            val transM = getIntValueFromSections(sectionsContainer, R.id.etTransM)
            val transHM = getIntValueFromSections(sectionsContainer, R.id.etTransHM) // Transferências de homens
            val outrosM = getIntValueFromSections(sectionsContainer, R.id.etOutrosM)
            val outrosHM = getIntValueFromSections(sectionsContainer, R.id.etOutrosHM) // Outras saídas de homens

            // 3. Obter resultados positivos (editáveis)
            val posM = getIntValueFromSections(sectionsContainer, R.id.etPosM)
            val posHM = getIntValueFromSections(sectionsContainer, R.id.etPosHM)

            // *** 4. CÁLCULO CORRETO DOS AVALIADOS ***
            // Mulheres avaliadas: mulheres iniciais + entradas de mulheres - saídas de mulheres
            val avalM = (matM + entM) - (desM + transM + outrosM)

            // Total avaliados (H+M): total inicial + todas as entradas - todas as saídas
            // Nota: entHM e desHM, transHM, outrosHM referem-se apenas aos homens
            // Para o total (H+M), precisamos somar as entradas de mulheres também
            val totalEntradas = if (entHM != 0) entHM else entM // entradas de mulheres + entradas de homens
            val totalSaidas =
                (if (desHM != 0) desHM else desM) +
                        (if (transHM != 0) transHM else transM) +
                        (if (outrosHM != 0) outrosHM else outrosM)
            val avalHM = matHM + totalEntradas - totalSaidas

            // 5. Garantir que os valores não sejam negativos
            val avalMFinal = maxOf(avalM, 0)
            val avalHMFinal = maxOf(avalHM, 0)

            // *** 6. ATUALIZAR OS CAMPOS CALCULADOS ***
            atualizarCampoCalculado(sectionsContainer, R.id.etAvalM, avalMFinal)
            atualizarCampoCalculado(sectionsContainer, R.id.etAvalHM, avalHMFinal)

            // 7. Calcular percentagens
            val percRelM = if (matM > 0) {
                String.format("%.1f%%", (avalMFinal.toDouble() / matM.toDouble()) * 100)
            } else "0.0%"

            val percRelHM = if (matHM > 0) {
                String.format("%.1f%%", (avalHMFinal.toDouble() / matHM.toDouble()) * 100)
            } else "0.0%"

            val percFimM = if (avalMFinal > 0) {
                String.format("%.1f%%", (posM.toDouble() / avalMFinal.toDouble()) * 100)
            } else "0.0%"

            val percFimHM = if (avalHMFinal > 0) {
                String.format("%.1f%%", (posHM.toDouble() / avalHMFinal.toDouble()) * 100)
            } else "0.0%"

            // 8. Atualizar seção de resumo
            updateResumoSection(sectionsContainer, percRelM, percRelHM, percFimM, percFimHM)

        } catch (e: Exception) {
            // Log do erro se necessário, mas continuar execução
            Log.w("CalculoAutomatico", "Erro no cálculo automático: ${e.message}")
        }
    }
    // *** MÉTODO PARA ATUALIZAR CAMPOS CALCULADOS ***
    private fun atualizarCampoCalculado(sectionsContainer: LinearLayout, fieldId: Int, valor: Int) {
        for (i in 0 until sectionsContainer.childCount) {
            val section = sectionsContainer.getChildAt(i)
            val editText = section.findViewById<EditText>(fieldId)
            if (editText != null) {
                // Atualizar valor sem disparar listeners (para evitar loops)
                editText.setText(valor.toString())
                break
            }
        }
    }

    private fun getIntValueFromSections(sectionsContainer: LinearLayout, id: Int): Int {
        for (i in 0 until sectionsContainer.childCount) {
            val section = sectionsContainer.getChildAt(i)
            val editText = section.findViewById<EditText>(id)
            if (editText != null) {
                return try {
                    val text = editText.text.toString().trim()
                    if (text.isEmpty()) 0 else text.toInt()
                } catch (e: NumberFormatException) {
                    0
                }
            }
        }
        return 0
    }

    private fun updateResumoSection(sectionsContainer: LinearLayout, percRelM: String, percRelHM: String, percFimM: String, percFimHM: String) {
        // Procurar pela seção de resumo (última seção - índice 4)
        if (sectionsContainer.childCount > 4) {
            val resumoSection = sectionsContainer.getChildAt(4)
            resumoSection.findViewById<TextView>(R.id.tvPercRelM)?.text = percRelM
            resumoSection.findViewById<TextView>(R.id.tvPercRelHM)?.text = percRelHM
            resumoSection.findViewById<TextView>(R.id.tvPercFimM)?.text = percFimM
            resumoSection.findViewById<TextView>(R.id.tvPercFimHM)?.text = percFimHM
        }
    }

    private fun adicionarBotaoRemover(classeView: View) {
        val btnRemover = Button(this)
        btnRemover.text = "Remover Classe"
        btnRemover.setBackgroundColor(resources.getColor(R.color.color_error))
        btnRemover.setTextColor(resources.getColor(R.color.color_primary_light))
        btnRemover.setOnClickListener {
            removerClasse(classeView)
        }

        // Adicionar botão após o carrossel
        val mainContainer = classeView as LinearLayout
        mainContainer.addView(btnRemover)
    }

    private fun removerClasse(classeView: View) {
        val index = containerClasses.indexOfChild(classeView)
        if (index == -1) return

        // Remover da lista e do container
        containerClasses.removeView(classeView)
        classes.removeAt(index)

        // Se não há classes, adicionar uma nova
        if (containerClasses.childCount == 0) {
            adicionarClasse()
        } else {
            reindexarClasses()
        }
    }

    private fun reindexarClasses() {
        for (i in 0 until containerClasses.childCount) {
            val classeView = containerClasses.getChildAt(i)
            val tituloClasse = classeView.findViewById<TextView>(R.id.tituloClasse)
            tituloClasse.text = "Classe ${i + 1}"
        }
        contadorClasses = containerClasses.childCount + 1
    }

    private fun salvarTodasClasses() {
        classes.clear()
        for (i in 0 until containerClasses.childCount) {
            val classeView = containerClasses.getChildAt(i)
            val classeData = salvarDadosClasse(classeView, i)
            classes.add(classeData)
        }
    }

    private fun salvarDadosClasse(classeView: View, index: Int): ClasseData {
        val classeData = ClasseData()
        val sectionsContainer = classeView.findViewById<LinearLayout>(R.id.sectionsContainer)

        // Nome da classe
        val nomeClasse = getStringValueFromSections(sectionsContainer, R.id.etNomeClasse)
        classeData.nome = nomeClasse.ifEmpty { "Classe ${index + 1}" }

        // Dados de entrada
        classeData.matM = getIntValueFromSections(sectionsContainer, R.id.etMatM)
        classeData.matHM = getIntValueFromSections(sectionsContainer, R.id.etMatHM)
        classeData.entM = getIntValueFromSections(sectionsContainer, R.id.etEntM)
        classeData.entHM = getIntValueFromSections(sectionsContainer, R.id.etEntHM)

        // Dados de saída
        classeData.desM = getIntValueFromSections(sectionsContainer, R.id.etDesM)
        classeData.desHM = getIntValueFromSections(sectionsContainer, R.id.etDesHM)
        classeData.transM = getIntValueFromSections(sectionsContainer, R.id.etTransM)
        classeData.transHM = getIntValueFromSections(sectionsContainer, R.id.etTransHM)
        classeData.outrosM = getIntValueFromSections(sectionsContainer, R.id.etOutrosM)
        classeData.outrosHM = getIntValueFromSections(sectionsContainer, R.id.etOutrosHM)

        // *** Valores calculados automaticamente ***
        classeData.avalM = getIntValueFromSections(sectionsContainer, R.id.etAvalM)
        classeData.avalHM = getIntValueFromSections(sectionsContainer, R.id.etAvalHM)

        // Resultados positivos
        classeData.posM = getIntValueFromSections(sectionsContainer, R.id.etPosM)
        classeData.posHM = getIntValueFromSections(sectionsContainer, R.id.etPosHM)

        return classeData
    }

    private fun getStringValueFromSections(sectionsContainer: LinearLayout, id: Int): String {
        for (i in 0 until sectionsContainer.childCount) {
            val section = sectionsContainer.getChildAt(i)
            val editText = section.findViewById<EditText>(id)
            if (editText != null) {
                return editText.text.toString().trim()
            }
        }
        return ""
    }

    private fun coletarDados() {
        for (classe in classes) {
            calcularTotaisEPercentagens(classe)
        }
    }

    private fun calcularTotaisEPercentagens(classe: ClasseData) {
        // Calcular totais
        classe.totalM = classe.matM + classe.entM
        classe.totalHM = classe.matHM + classe.entHM


        classe.totalSaidasM = classe.desM + classe.transM + classe.outrosM
        classe.totalSaidasHM = classe.desHM + classe.transHM + classe.outrosHM

        // Os avaliados já foram calculados corretamente no formulário
        // Não precisamos recalcular aqui

        // Calcular percentagens
        classe.percRelM = if (classe.matM > 0) {
            String.format("%.1f", (classe.avalM.toDouble() / classe.matM.toDouble()) * 100)
        } else "0.0"

        classe.percRelHM = if (classe.matHM > 0) {
            String.format("%.1f", (classe.avalHM.toDouble() / classe.matHM.toDouble()) * 100)
        } else "0.0"

        classe.percFimM = if (classe.avalM > 0) {
            String.format("%.1f", (classe.posM.toDouble() / classe.avalM.toDouble()) * 100)
        } else "0.0"

        classe.percFimHM = if (classe.avalHM > 0) {
            String.format("%.1f", (classe.posHM.toDouble() / classe.avalHM.toDouble()) * 100)
        } else "0.0"
    }



    private fun gerarPDFParaUri(uri: Uri) {
        try {
            val outputStream = contentResolver.openOutputStream(uri)
            if (outputStream == null) {
                Toast.makeText(this, getString(R.string.erro_ao_abrir_o_ficheiro_para_escrita), Toast.LENGTH_SHORT).show()
                return
            }

            // Configurar documento A4 horizontal
            val document = Document(PageSize.A4.rotate())
            document.setMargins(20f, 20f, 30f, 30f)
            val writer = PdfWriter.getInstance(document, outputStream)
            document.open()

            // Adicionar cabeçalho do documento
            adicionarCabecalhoDocumento(document)

            // Adicionar espaço
            document.add(Paragraph("\n"))

            // Criar tabela PDF com melhor formatação
            val table = PdfPTable(23) // 23 colunas (incluindo totais)
            table.widthPercentage = 100f

            // Definir larguras das colunas
            val columnWidths = floatArrayOf(
                8f,  // Nome da classe
                3f, 3f,  // Matrículas M/HM
                3f, 3f,  // Entradas M/HM
                3f, 3f,  // Total M/HM
                3f, 3f,  // Desistências M/HM
                3f, 3f,  // Transferências M/HM
                3f, 3f,  // Outros M/HM
                3f, 3f,  // Total Saídas M/HM
                3f, 3f,  // Avaliados M/HM
                3f, 3f,  // Positivos M/HM
                4f, 4f,  // Percentagens Rel M/HM
                4f, 4f   // Percentagens Fim M/HM
            )
            table.setWidths(columnWidths)
            table.spacingBefore = 10f
            table.spacingAfter = 10f

            // Adicionar cabeçalhos
            adicionarCabecalhoPDF(table)

            // Adicionar dados das classes
            for (classe in classes) {
                // Calcular totais corrigidos
                classe.totalM = classe.matM + classe.entM

                classe.totalHM = classe.matHM + if (classe.entHM != 0) classe.entHM else classe.entM
                // Calcular total de saídas
                classe.totalSaidasM = classe.desM + classe.transM + classe.outrosM
                classe.totalSaidasHM = classe.desHM + classe.transHM + classe.outrosHM

                adicionarLinhaPDF(table, classe)
            }

            val totais = calcularTotaisGerais()
            adicionarLinhaTotais(table, totais)

            document.add(table)

            // Adicionar rodapé
            adicionarRodape(document)

            document.close()
            outputStream.close()

            // Mostrar apenas mensagem de sucesso
            Toast.makeText(this, getString(R.string.pdf_gerado_com_sucesso), Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }

    private fun calcularTotaisGerais(): TotaisGerais {
        val totais = TotaisGerais()

        for (classe in classes) {
            totais.matM += classe.matM
            totais.matHM += classe.matHM
            totais.entM += classe.entM
            totais.entHM += classe.entHM

            // Calcular totais corrigidos
            totais.totalM = totais.matM+classe.entM
            totais.totalHM = totais.matHM + if (totais.entHM != 0) totais.entHM else totais.entM

            totais.desM += classe.desM
            totais.desHM += classe.desHM
            totais.transM += classe.transM
            totais.transHM += classe.transHM
            totais.outrosM += classe.outrosM
            totais.outrosHM += classe.outrosHM

            totais.avalM += classe.avalM
            totais.avalHM += classe.avalHM
            totais.posM += classe.posM
            totais.posHM += classe.posHM
        }

        // Calcular total de saídas
        totais.totalSaidasM = totais.desM + totais.transM + totais.outrosM
        totais.totalSaidasHM = totais.desHM + totais.transHM + totais.outrosHM

        // Calcular percentagens dos totais
        totais.percRelM = if (totais.matM > 0) {
            String.format("%.1f", (totais.avalM.toDouble() / totais.matM.toDouble()) * 100)
        } else "0.0"

        totais.percRelHM = if (totais.matHM > 0) {
            String.format("%.1f", (totais.avalHM.toDouble() / totais.matHM.toDouble()) * 100)
        } else "0.0"

        totais.percFimM = if (totais.avalM > 0) {
            String.format("%.1f", (totais.posM.toDouble() / totais.avalM.toDouble()) * 100)
        } else "0.0"

        totais.percFimHM = if (totais.avalHM > 0) {
            String.format("%.1f", (totais.posHM.toDouble() / totais.avalHM.toDouble()) * 100)
        } else "0.0"

        return totais
    }

    private fun adicionarCabecalhoDocumento(document: Document) {
        // Título principal
        val tituloFont = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD)
        val titulo = Paragraph("APROVEITAMENTO PEDAGÓGICO", tituloFont)
        titulo.alignment = Element.ALIGN_CENTER
        titulo.spacingAfter = 5f
        document.add(titulo)

        // Subtítulo com ano
        val subtituloFont = Font(Font.FontFamily.HELVETICA, 14f, Font.NORMAL)
        // Obtém o ano atual
        val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
        // Determina o trimestre com base no mês atual
        val calendar = Calendar.getInstance()
        val mesAtual = calendar.get(Calendar.MONTH) + 1 // Mês atual (1-12)
        val trimestre = when {
            mesAtual in 1..4 -> "1º Trimestre"
            mesAtual in 5..8 -> "2º Trimestre"
            else -> "3º Trimestre"
        }

        // Cria o subtítulo com o ano e o trimestre
        val subtitulo = Paragraph("Ano Letivo $anoAtual - $trimestre", subtituloFont)
        subtitulo.alignment = Element.ALIGN_CENTER
        subtitulo.spacingAfter = 10f
        document.add(subtitulo)

        // Linha separadora
        val linha = Paragraph("_".repeat(100))
        linha.alignment = Element.ALIGN_CENTER
        linha.spacingAfter = 10f
        document.add(linha)
    }

    private fun adicionarCabecalhoPDF(table: PdfPTable) {
        val headerFont = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD)
        val subHeaderFont = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD)

        // Primeira linha do cabeçalho (grupos principais)
        table.addCell(createPDFHeaderCell("CLASSE", headerFont, rowspan = 2))
        table.addCell(createPDFHeaderCell("MATRÍCULAS\naté 03/03", headerFont, colspan = 2))
        table.addCell(createPDFHeaderCell("ENTRADAS\ndepois de 03/03", headerFont, colspan = 2))
        table.addCell(createPDFHeaderCell("TOTAL", headerFont, colspan = 2))
        table.addCell(createPDFHeaderCell("SAÍDAS depois de 03/03", headerFont, colspan = 8))
        table.addCell(createPDFHeaderCell("AVALIADOS", headerFont, colspan = 2))
        table.addCell(createPDFHeaderCell("POSITIVOS", headerFont, colspan = 2))
        table.addCell(createPDFHeaderCell("PERCENTAGENS\nRel. 03/03\n(Aval/Mat)", headerFont, colspan = 2))
        table.addCell(createPDFHeaderCell("PERCENTAGENS\nFim\n(Pos/Aval)", headerFont, colspan = 2))

        // Segunda linha do cabeçalho (subcategorias)
        // M = Mulher, HM = Homem + Mulher (Total)
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Desist.\nM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Desist.\nHM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Transf.\nM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Transf.\nHM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Outros\nM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Outros\nHM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Total\nM", subHeaderFont))
        table.addCell(createPDFHeaderCell("Total\nHM", subHeaderFont))
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
        table.addCell(createPDFHeaderCell("M", subHeaderFont))
        table.addCell(createPDFHeaderCell("HM", subHeaderFont))
    }

    private fun createPDFHeaderCell(text: String, font: Font, colspan: Int = 1, rowspan: Int = 1): PdfPCell {
        val cell = PdfPCell(Phrase(text, font))
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.colspan = colspan
        cell.rowspan = rowspan
        cell.setPadding(4f)
        cell.backgroundColor = BaseColor(220, 220, 220)
        cell.borderWidth = 1f
        cell.borderColor = BaseColor.BLACK
        return cell
    }

    private fun adicionarLinhaPDF(table: PdfPTable, classe: ClasseData) {
        val dataFont = Font(Font.FontFamily.HELVETICA, 7f, Font.NORMAL)

        fun ajustarValores(m: Int, hm: Int): Pair<Int, Int> {
            return when {
                hm != 0 && m == 0 -> Pair(0, hm)   // só HM existe
                hm == 0 && m != 0 -> Pair(m, m)   // só M existe -> duplica no HM
                else -> Pair(m, hm)               // ambos existem ou ambos 0
            }
        }

        // Ajustar apenas os valores numéricos
        val (matM, matHM) = ajustarValores(classe.matM, classe.matHM)
        val (entM, entHM) = ajustarValores(classe.entM, classe.entHM)
        val (totalM, totalHM) = ajustarValores(classe.totalM, classe.totalHM)
        val (desM, desHM) = ajustarValores(classe.desM, classe.desHM)
        val (transM, transHM) = ajustarValores(classe.transM, classe.transHM)
        val (outrosM, outrosHM) = ajustarValores(classe.outrosM, classe.outrosHM)
        val (totalSaidasM, totalSaidasHM) = ajustarValores(classe.totalSaidasM, classe.totalSaidasHM)
        val (avalM, avalHM) = ajustarValores(classe.avalM, classe.avalHM)
        val (posM, posHM) = ajustarValores(classe.posM, classe.posHM)

        // Construir tabela
        table.addCell(createPDFDataCell(classe.nome, dataFont, Element.ALIGN_LEFT))
        table.addCell(createPDFDataCell(matM.toString(), dataFont))
        table.addCell(createPDFDataCell(matHM.toString(), dataFont))
        table.addCell(createPDFDataCell(entM.toString(), dataFont))
        table.addCell(createPDFDataCell(entHM.toString(), dataFont))
        table.addCell(createPDFDataCell(totalM.toString(), dataFont))
        table.addCell(createPDFDataCell(totalHM.toString(), dataFont))
        table.addCell(createPDFDataCell(desM.toString(), dataFont))
        table.addCell(createPDFDataCell(desHM.toString(), dataFont))
        table.addCell(createPDFDataCell(transM.toString(), dataFont))
        table.addCell(createPDFDataCell(transHM.toString(), dataFont))
        table.addCell(createPDFDataCell(outrosM.toString(), dataFont))
        table.addCell(createPDFDataCell(outrosHM.toString(), dataFont))
        table.addCell(createPDFDataCell(totalSaidasM.toString(), dataFont))
        table.addCell(createPDFDataCell(totalSaidasHM.toString(), dataFont))
        table.addCell(createPDFDataCell(avalM.toString(), dataFont))
        table.addCell(createPDFDataCell(avalHM.toString(), dataFont))
        table.addCell(createPDFDataCell(posM.toString(), dataFont))
        table.addCell(createPDFDataCell(posHM.toString(), dataFont))

        // Percentagens ficam sem mexer
        table.addCell(createPDFDataCell("${classe.percRelM}%", dataFont))
        table.addCell(createPDFDataCell("${classe.percRelHM}%", dataFont))
        table.addCell(createPDFDataCell("${classe.percFimM}%", dataFont))
        table.addCell(createPDFDataCell("${classe.percFimHM}%", dataFont))
    }

    private fun adicionarLinhaTotais(table: PdfPTable, totais: TotaisGerais) {
        val totalFont = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD)

        fun ajustarValores(m: Int, hm: Int): Pair<Int, Int> {
            return when {
                hm != 0 && m == 0 -> Pair(0, hm)   // só HM existe
                hm == 0 && m != 0 -> Pair(m, m)   // só M existe -> duplica no HM
                else -> Pair(m, hm)               // ambos existem ou ambos 0
            }
        }

        // Ajustar os totais numéricos
        val (matM, matHM) = ajustarValores(totais.matM, totais.matHM)
        val (entM, entHM) = ajustarValores(totais.entM, totais.entHM)
        val (totalM, totalHM) = ajustarValores(totais.totalM, totais.totalHM)
        val (desM, desHM) = ajustarValores(totais.desM, totais.desHM)
        val (transM, transHM) = ajustarValores(totais.transM, totais.transHM)
        val (outrosM, outrosHM) = ajustarValores(totais.outrosM, totais.outrosHM)
        val (totalSaidasM, totalSaidasHM) = ajustarValores(totais.totalSaidasM, totais.totalSaidasHM)
        val (avalM, avalHM) = ajustarValores(totais.avalM, totais.avalHM)
        val (posM, posHM) = ajustarValores(totais.posM, totais.posHM)

        // Construir linha de totais
        table.addCell(createPDFTotalCell("TOTAIS", totalFont, Element.ALIGN_CENTER))
        table.addCell(createPDFTotalCell(matM.toString(), totalFont))
        table.addCell(createPDFTotalCell(matHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(entM.toString(), totalFont))
        table.addCell(createPDFTotalCell(entHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(totalM.toString(), totalFont))
        table.addCell(createPDFTotalCell(totalHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(desM.toString(), totalFont))
        table.addCell(createPDFTotalCell(desHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(transM.toString(), totalFont))
        table.addCell(createPDFTotalCell(transHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(outrosM.toString(), totalFont))
        table.addCell(createPDFTotalCell(outrosHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(totalSaidasM.toString(), totalFont))
        table.addCell(createPDFTotalCell(totalSaidasHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(avalM.toString(), totalFont))
        table.addCell(createPDFTotalCell(avalHM.toString(), totalFont))
        table.addCell(createPDFTotalCell(posM.toString(), totalFont))
        table.addCell(createPDFTotalCell(posHM.toString(), totalFont))

        // Percentagens ficam como estão
        table.addCell(createPDFTotalCell("${totais.percRelM}%", totalFont))
        table.addCell(createPDFTotalCell("${totais.percRelHM}%", totalFont))
        table.addCell(createPDFTotalCell("${totais.percFimM}%", totalFont))
        table.addCell(createPDFTotalCell("${totais.percFimHM}%", totalFont))
    }
    private fun createPDFDataCell(text: String, font: Font, alignment: Int = Element.ALIGN_CENTER): PdfPCell {
        val cell = PdfPCell(Phrase(text, font))
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(3f)
        cell.borderWidth = 0.5f
        cell.borderColor = BaseColor.GRAY
        return cell
    }

    private fun createPDFTotalCell(text: String, font: Font, alignment: Int = Element.ALIGN_CENTER): PdfPCell {
        val cell = PdfPCell(Phrase(text, font))
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(3f)
        cell.borderWidth = 1f
        cell.borderColor = BaseColor.BLACK
        cell.backgroundColor = BaseColor(240, 240, 240) // Cinza muito claro
        return cell
    }

    private fun adicionarRodape(document: Document) {
        document.add(Paragraph("\n"))

        // Criar tabela para o rodapé (2 colunas)
        val rodapeTable = PdfPTable(2)
        rodapeTable.widthPercentage = 100f
        rodapeTable.setWidths(floatArrayOf(50f, 50f))

        val rodapeFont = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL)

        // Data à esquerda
        val calendar = Calendar.getInstance()
        val dataFormatada = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(calendar.time)
        val dataCell = PdfPCell(Phrase("Data: $dataFormatada", rodapeFont))
        dataCell.horizontalAlignment = Element.ALIGN_LEFT
        dataCell.verticalAlignment = Element.ALIGN_BOTTOM
        dataCell.border = Rectangle.NO_BORDER
        dataCell.setPadding(5f)
        rodapeTable.addCell(dataCell)

        // Linha para assinatura à direita
        val assinaturaCell = PdfPCell(Phrase("Assinatura: " + "_".repeat(30), rodapeFont))
        assinaturaCell.horizontalAlignment = Element.ALIGN_RIGHT
        assinaturaCell.verticalAlignment = Element.ALIGN_BOTTOM
        assinaturaCell.border = Rectangle.NO_BORDER
        assinaturaCell.setPadding(5f)
        rodapeTable.addCell(assinaturaCell)

        document.add(rodapeTable)
    }


    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Aproveitamento pedagógico"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener {
            finish()
        }
    }
}

// ===== DATA CLASSES =====
data class ClasseData(
    var nome: String = "",
    var matM: Int = 0,
    var matHM: Int = 0,
    var entM: Int = 0,
    var entHM: Int = 0,
    var totalM: Int = 0,
    var totalHM: Int = 0,
    var desM: Int = 0,
    var desHM: Int = 0,
    var transM: Int = 0,
    var transHM: Int = 0,
    var outrosM: Int = 0,
    var outrosHM: Int = 0,
    var totalSaidasM: Int = 0,
    var totalSaidasHM: Int = 0,
    var avalM: Int = 0,
    var avalHM: Int = 0,
    var posM: Int = 0,
    var posHM: Int = 0,
    var percRelM: String = "0.0",
    var percRelHM: String = "0.0",
    var percFimM: String = "0.0",
    var percFimHM: String = "0.0"
)

data class TotaisGerais(
    var matM: Int = 0,
    var matHM: Int = 0,
    var entM: Int = 0,
    var entHM: Int = 0,
    var totalM: Int = 0,
    var totalHM: Int = 0,
    var desM: Int = 0,
    var desHM: Int = 0,
    var transM: Int = 0,
    var transHM: Int = 0,
    var outrosM: Int = 0,
    var outrosHM: Int = 0,
    var totalSaidasM: Int = 0,
    var totalSaidasHM: Int = 0,
    var avalM: Int = 0,
    var avalHM: Int = 0,
    var posM: Int = 0,
    var posHM: Int = 0,
    var percRelM: String = "0.0",
    var percRelHM: String = "0.0",
    var percFimM: String = "0.0",
    var percFimHM: String = "0.0"
)