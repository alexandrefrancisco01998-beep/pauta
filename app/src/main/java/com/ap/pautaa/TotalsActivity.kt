package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.Activity
import android.app.ProgressDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
// Import the necessary iText libraries
import com.itextpdf.text.pdf.PdfWriter
import android.net.Uri
import android.view.Gravity
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import java.util.*
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TotalsActivity : BaseActivity() {

    private lateinit var tableLayout: TableLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_totals)

        // Configurar a barra de ações
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Estatísticas da Turma"


        // Receber os dados da Intent
        val totalHomens = intent.getIntExtra("TOTAL_HOMENS", 0)
        val totalMulheres = intent.getIntExtra("TOTAL_MULHERES", 0)
        val totalAlunos = intent.getIntExtra("TOTAL_ALUNOS", 0)
        val disciplinaId = intent.getLongExtra("DISCIPLINA_ID", 0)
        val idadesBundle = intent.getBundleExtra("IDADES_BUNDLE")
        val idadesGeneroBundle = intent.getBundleExtra("IDADES_GENERO_BUNDLE")

        // Encontrar as views
        val tvTotalHomens = findViewById<TextView>(R.id.tv_total_homens)
        val tvTotalMulheres = findViewById<TextView>(R.id.tv_total_mulheres)
        val toolbartotal = findViewById<MaterialToolbar>(R.id.toolbartotal)
        tableLayout = findViewById<TableLayout>(R.id.idade_table)
        val btnVoltar = findViewById<ImageView>(R.id.btn_voltar)
        val btnGerarPDF = findViewById<ImageView>(R.id.btn_exportar_pdf) // Novo botão para gerar PDF
        // Mostrar os totais
        toolbartotal.title = "Alunos Matriculados: $totalAlunos"
        tvTotalHomens.text = "$totalHomens"
        tvTotalMulheres.text = "$totalMulheres"

        // Preencher a tabela de distribuição de idades
        if (idadesBundle != null && idadesGeneroBundle != null) {
            preencherTabelaIdades(tableLayout, idadesBundle, idadesGeneroBundle)
        }

        // Configurar o botão voltar
        btnVoltar.setOnClickListener {
            finish()
        }

        // Configurar o botão para gerar PDF
        btnGerarPDF.setOnClickListener {
            gerarPDF()
        }

        // Detectar o tema atual e ajustar as cores
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO

        changeStatusBarColor(isLightMode)
    }

    private fun preencherTabelaIdades(tableLayout: TableLayout, idadesBundle: Bundle, idadesGeneroBundle: Bundle) {
        // Remover o spacing entre células da tabela
        tableLayout.setStretchAllColumns(true)
        tableLayout.setPadding(1, 1, 1, 1)
        tableLayout.setBackgroundColor(ContextCompat.getColor(this, R.color.color_surface)) // Cor da borda externa

        // Coletar todas as idades com pelo menos um aluno
        val idadesComAlunos = mutableListOf<Int>()
        for (i in 5..60) {
            if (idadesBundle.getInt(i.toString(), 0) > 0) {
                idadesComAlunos.add(i)
            }
        }
        idadesComAlunos.sort() // Ordenar idades

        // Se não houver idades com alunos, não fazer nada
        if (idadesComAlunos.isEmpty()) return

        // Agrupar idades em categorias (para o cabeçalho da tabela)
        val categorias = agrupamentoIdades(idadesComAlunos)

        // Criar cabeçalho principal
        criarCabecalhoPrincipal(tableLayout, categorias)

        // Criar cabeçalho secundário (H/M para cada categoria)
        criarCabecalhoHM(tableLayout, categorias)

        // Criar linha para os valores
        val dadosRow = TableRow(this)
        dadosRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        // Adicionar célula de classe
        val classeCell = TextView(this)
        classeCell.text = "ALUNOS"
        classeCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        classeCell.setPadding(16, 16, 16, 16)
        classeCell.gravity = android.view.Gravity.CENTER
        classeCell.background = createCellBackground(R.color.color_surface)
        dadosRow.addView(classeCell)

        // Adicionar dados para cada categoria e gênero
        for (categoria in categorias) {
            // Homens
            adicionarCelulaDados(
                dadosRow,
                idadesGeneroBundle.getInt("${categoria}_H", 0).toString(),
                R.color.color_primary_dark
            )

            // Mulheres
            adicionarCelulaDados(
                dadosRow,
                idadesGeneroBundle.getInt("${categoria}_M", 0).toString(),
                R.color.color_error
            )
        }

        tableLayout.addView(dadosRow)

        // Criar linha de totais por idade
        val totaisRow = TableRow(this)
        totaisRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        // Adicionar célula de total
        val totalCell = TextView(this)
        totalCell.text = "TOTAL"
        totalCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        totalCell.setPadding(16, 16, 16, 16)
        totalCell.gravity = android.view.Gravity.CENTER
        totalCell.background = createCellBackground(R.color.color_text_secondary)
        totalCell.setTypeface(null, android.graphics.Typeface.BOLD)
        totaisRow.addView(totalCell)

        // Adicionar totais para cada categoria (H+M)
        for (categoria in categorias) {
            val totalH = idadesGeneroBundle.getInt("${categoria}_H", 0)
            val totalM = idadesGeneroBundle.getInt("${categoria}_M", 0)
            val total = totalH + totalM

            val totalCategoriaCell = TextView(this)
            totalCategoriaCell.text = total.toString()
            totalCategoriaCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            totalCategoriaCell.setPadding(16, 16, 16, 16)
            totalCategoriaCell.gravity = android.view.Gravity.CENTER
            totalCategoriaCell.background = createCellBackground(R.color.color_text_secondary)
            totalCategoriaCell.setTypeface(null, android.graphics.Typeface.BOLD)
            totalCategoriaCell.layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.WRAP_CONTENT,
                TableRow.LayoutParams.WRAP_CONTENT
            ).apply {
                span = 2 // Ocupa duas colunas (H e M)
            }

            totaisRow.addView(totalCategoriaCell)
        }

        tableLayout.addView(totaisRow)

        // Linha para total geral
        val totalGeralRow = TableRow(this)
        totalGeralRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        // Célula "Total Geral"
        val totalGeralCell = TextView(this)
        totalGeralCell.text = "TOTAL GERAL"
        totalGeralCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        totalGeralCell.setPadding(16, 16, 16, 16)
        totalGeralCell.gravity = android.view.Gravity.CENTER
        totalGeralCell.background = createCellBackground(R.color.color_text_secondary)
        totalGeralCell.setTypeface(null, android.graphics.Typeface.BOLD)
        totalGeralRow.addView(totalGeralCell)

        // Célula com o valor do total geral
        val totalGeralValorCell = TextView(this)
        val totalGeral = intent.getIntExtra("TOTAL_ALUNOS", 0)
        totalGeralValorCell.text = totalGeral.toString()
        totalGeralValorCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        totalGeralValorCell.setPadding(16, 16, 16, 16)
        totalGeralValorCell.gravity = android.view.Gravity.CENTER
        totalGeralValorCell.background = createCellBackground(R.color.color_text_secondary)
        totalGeralValorCell.setTypeface(null, android.graphics.Typeface.BOLD)

        // Definir span para ocupar todas as colunas de dados (2 por categoria)
        totalGeralValorCell.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.WRAP_CONTENT,
            TableRow.LayoutParams.WRAP_CONTENT
        ).apply {
            span = categorias.size * 2 // 2 colunas (H e M) para cada categoria
        }

        totalGeralRow.addView(totalGeralValorCell)

        tableLayout.addView(totalGeralRow)
    }

    // Criação de um drawable com bordas para as células
    private fun createCellBackground(colorResId: Int): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.setColor(ContextCompat.getColor(this, colorResId))
        drawable.setStroke(1, ContextCompat.getColor(this, R.color.color_surface)) // Espessura e cor da borda
        return drawable
    }

    // Criação de um drawable com bordas para células de cabeçalho
    private fun createHeaderCellBackground(): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.setColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        drawable.setStroke(1, ContextCompat.getColor(this, R.color.color_text_secondary)) // Espessura e cor da borda
        return drawable
    }

    private fun cabeca(): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.setColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        drawable.setStroke(1, ContextCompat.getColor(this, R.color.color_text_secondary)) // Espessura e cor da borda
        return drawable
    }

    private fun agrupamentoIdades(idades: List<Int>): List<Int> {
        return idades
    }

    private fun criarCabecalhoPrincipal(tableLayout: TableLayout, categorias: List<Int>) {
        val headerRow = TableRow(this)
        headerRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        // Célula "CLASSE"
        val classeCell = TextView(this)
        classeCell.text = " "
        classeCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        classeCell.setPadding(16, 16, 16, 16)
        classeCell.gravity = android.view.Gravity.CENTER
        classeCell.background = cabeca()
        headerRow.addView(classeCell)

        // Célula "IDADE DOS ALUNOS EM ANOS"
        val idadesCell = TextView(this)
        idadesCell.text = "IDADE DOS ALUNOS EM ANOS"
        idadesCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        idadesCell.setPadding(16, 16, 16, 16)
        idadesCell.gravity = android.view.Gravity.CENTER
        idadesCell.background = createHeaderCellBackground()

        idadesCell.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.WRAP_CONTENT,
            TableRow.LayoutParams.WRAP_CONTENT
        ).apply {
            span = categorias.size * 2
        }

        headerRow.addView(idadesCell)
        tableLayout.addView(headerRow)

        val idadesRow = TableRow(this)
        idadesRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        val espacoCell = TextView(this)
        espacoCell.text = "CLASSE\n"
        espacoCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        espacoCell.setPadding(16, 16, 16, 16)
        espacoCell.background = cabeca()
        espacoCell.gravity = Gravity.CENTER
        idadesRow.addView(espacoCell)

        for (categoria in categorias) {
            val idadeCell = TextView(this)
            idadeCell.text = if (categoria <= 9) {
                "0$categoria anos"
            } else {
                "$categoria anos"
            }
            idadeCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            idadeCell.setPadding(16, 16, 16, 16)
            idadeCell.gravity = android.view.Gravity.CENTER
            idadeCell.background = createHeaderCellBackground()

            idadeCell.layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.WRAP_CONTENT,
                TableRow.LayoutParams.WRAP_CONTENT
            ).apply {
                span = 2
            }

            idadesRow.addView(idadeCell)
        }

        tableLayout.addView(idadesRow)
    }

    private fun criarCabecalhoHM(tableLayout: TableLayout, categorias: List<Int>) {
        val hmRow = TableRow(this)
        hmRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        val espacoCell = TextView(this)
        espacoCell.text = ""
        espacoCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        espacoCell.setPadding(16, 16, 16, 16)
        espacoCell.background = cabeca()
        hmRow.addView(espacoCell)

        for (i in categorias.indices) {
            val hCell = TextView(this)
            hCell.text = "H"
            hCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            hCell.setPadding(16, 16, 16, 16)
            hCell.gravity = android.view.Gravity.CENTER
            hCell.background = createHeaderCellBackground()
            hmRow.addView(hCell)

            val mCell = TextView(this)
            mCell.text = "M"
            mCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            mCell.setPadding(16, 16, 16, 16)
            mCell.gravity = android.view.Gravity.CENTER
            mCell.background = createHeaderCellBackground()
            hmRow.addView(mCell)
        }

        tableLayout.addView(hmRow)

        val hmCombinadoRow = TableRow(this)
        hmCombinadoRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        val espacoCell2 = TextView(this)
        espacoCell2.text = ""
        espacoCell2.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        espacoCell2.setPadding(16, 16, 16, 16)
        espacoCell2.background = cabeca()
        hmCombinadoRow.addView(espacoCell2)

        for (i in categorias.indices) {
            val hmCell = TextView(this)
            hmCell.text = "HM"
            hmCell.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            hmCell.setPadding(16, 16, 16, 16)
            hmCell.gravity = android.view.Gravity.CENTER
            hmCell.background = createHeaderCellBackground()

            hmCell.layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.WRAP_CONTENT,
                TableRow.LayoutParams.WRAP_CONTENT
            ).apply {
                span = 2
            }

            hmCombinadoRow.addView(hmCell)
        }

        tableLayout.addView(hmCombinadoRow)
    }

    private fun adicionarCelulaDados(row: TableRow, text: String, colorResId: Int) {
        val cell = TextView(this)
        cell.text = text
        cell.setTextColor(ContextCompat.getColor(this, colorResId))
        cell.setPadding(16, 16, 16, 16)
        cell.gravity = android.view.Gravity.CENTER
        cell.background = createCellBackground(R.color.color_surface)
        row.addView(cell)
    }

    private fun changeStatusBarColor(isLightMode: Boolean) {
        val window: Window = window
        val bgtotais = findViewById<LinearLayout>(R.id.bgtotais)
        val mulhe = findViewById<LinearLayout>(R.id.mulhe)
        val home = findViewById<LinearLayout>(R.id.home)
        val toolbartotal = findViewById<MaterialToolbar>(R.id.toolbartotal)
        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_accent)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            bgtotais.setBackgroundColor(ContextCompat.getColor(this, R.color.color_surface))
            toolbartotal.setBackgroundColor(ContextCompat.getColor(this, R.color.color_accent))
            mulhe.setBackgroundResource(R.drawable.circular_gradient_overlay)
            home.setBackgroundResource(R.drawable.percentage_card)
        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary_dark)
            window.decorView.systemUiVisibility = 0
            bgtotais.setBackgroundColor(ContextCompat.getColor(this, R.color.color_primary_dark))
            toolbartotal.setBackgroundColor(ContextCompat.getColor(this, R.color.color_primary_dark))
            mulhe.setBackgroundResource(R.drawable.digas)
            home.setBackgroundResource(R.drawable.gradient_profile_bg)
        }
    }

    private fun gerarPDF() {
        try {
            val fileName = "estatisticas_turma_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"

            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE, fileName)
            }

            startActivityForResult(intent, CREATE_PDF_REQUEST_CODE)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao iniciar criação do PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val CREATE_PDF_REQUEST_CODE = 1001
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == CREATE_PDF_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri ->
                criarPDFNoUri(uri)
            }
        }
    }

    private fun criarPDFNoUri(uri: Uri) {
        try {
            val totalHomens = intent.getIntExtra("TOTAL_HOMENS", 0)
            val totalMulheres = intent.getIntExtra("TOTAL_MULHERES", 0)
            val totalAlunos = intent.getIntExtra("TOTAL_ALUNOS", 0)
            val idadesBundle = intent.getBundleExtra("IDADES_BUNDLE")
            val idadesGeneroBundle = intent.getBundleExtra("IDADES_GENERO_BUNDLE")

            val fonteTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20f, BaseColor.DARK_GRAY)
            val fonteSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 14f, BaseColor.GRAY)
            val fonteNormal = FontFactory.getFont(FontFactory.HELVETICA, 12f)
            val fonteBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f)
            val fonteTabela = FontFactory.getFont(FontFactory.HELVETICA, 10f)
            val fonteTabelaHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BaseColor.WHITE)

            val document = Document(PageSize.A4.rotate())
            val outputStream = contentResolver.openOutputStream(uri)

            if (outputStream != null) {
                PdfWriter.getInstance(document, outputStream)

                criarConteudoDocumento(
                    document, fonteTitulo, fonteSubtitulo, fonteNormal,
                    fonteBold, fonteTabela, fonteTabelaHeader,
                    totalHomens, totalMulheres, totalAlunos,
                    idadesBundle, idadesGeneroBundle
                )

                outputStream.close()
                Toast.makeText(this, getString(R.string.pdf_salvo_com_sucesso_no_local_escolhido), Toast.LENGTH_LONG).show()

            } else {
                Toast.makeText(this, getString(R.string.erro_nao_foi_possivel_abrir_o_local_para_escrita), Toast.LENGTH_LONG).show()
            }

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun gerarPDFComCoroutine() {
        try {
            val fileName = "estatisticas_turma_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"

            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE, fileName)
            }

            startActivityForResult(intent, CREATE_PDF_REQUEST_CODE)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao iniciar criação do PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun criarPDFNoUriComCoroutine(uri: Uri) {
        val progressDialog = ProgressDialog(this).apply {
            setTitle("Criando PDF")
            setMessage("Por favor, aguarde...")
            setCancelable(false)
            show()
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val totalHomens = intent.getIntExtra("TOTAL_HOMENS", 0)
                val totalMulheres = intent.getIntExtra("TOTAL_MULHERES", 0)
                val totalAlunos = intent.getIntExtra("TOTAL_ALUNOS", 0)
                val idadesBundle = intent.getBundleExtra("IDADES_BUNDLE")
                val idadesGeneroBundle = intent.getBundleExtra("IDADES_GENERO_BUNDLE")

                val fonteTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20f, BaseColor.DARK_GRAY)
                val fonteSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 14f, BaseColor.GRAY)
                val fonteNormal = FontFactory.getFont(FontFactory.HELVETICA, 12f)
                val fonteBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f)
                val fonteTabela = FontFactory.getFont(FontFactory.HELVETICA, 10f)
                val fonteTabelaHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BaseColor.WHITE)

                val document = Document(PageSize.A4)
                val outputStream = contentResolver.openOutputStream(uri)

                if (outputStream != null) {
                    PdfWriter.getInstance(document, outputStream)

                    criarConteudoDocumento(
                        document, fonteTitulo, fonteSubtitulo, fonteNormal,
                        fonteBold, fonteTabela, fonteTabelaHeader,
                        totalHomens, totalMulheres, totalAlunos,
                        idadesBundle, idadesGeneroBundle
                    )

                    outputStream.close()

                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        Toast.makeText(this@TotalsActivity, getString(R.string.pdf_salvo_com_sucesso_no_local_escolhido), Toast.LENGTH_LONG).show()
                    }

                } else {
                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        Toast.makeText(this@TotalsActivity, getString(R.string.erro_nao_foi_possivel_abrir_o_local_para_escrita), Toast.LENGTH_LONG).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(this@TotalsActivity, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ============================================================
    // GERAÇÃO DO PDF — SEM RESUMO, SEM BACKGROUND, APENAS BORDAS
    // ============================================================
    private fun criarConteudoDocumento(
        document: Document,
        fonteTitulo: Font,
        fonteSubtitulo: Font,
        fonteNormal: Font,
        fonteBold: Font,
        fonteTabela: Font,
        fonteTabelaHeader: Font,
        totalHomens: Int,
        totalMulheres: Int,
        totalAlunos: Int,
        idadesBundle: Bundle?,
        idadesGeneroBundle: Bundle?
    ) {
        // Margens 2 cm (1 cm = 28.35 pontos)
        val margin2cm = 56.7f
        document.setMargins(margin2cm, margin2cm, margin2cm, margin2cm)

        // Cores
        val BLACK  = BaseColor.BLACK
        val GRAY   = BaseColor(100, 100, 100)
        val BORDER = BaseColor.BLACK
        val WHITE  = BaseColor.WHITE

        // Fontes
        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, BLACK)
        val fData   = FontFactory.getFont(FontFactory.HELVETICA,       9f, GRAY)
        val fSecao  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BLACK)
        val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD,  8f, BLACK)
        val fDado   = FontFactory.getFont(FontFactory.HELVETICA,       8f, BLACK)
        val fRodape = FontFactory.getFont(FontFactory.HELVETICA,       7f, GRAY)

        // Metadados
        document.addAuthor("Caderneta")
        document.addCreator("Caderneta")
        document.addTitle("Estatísticas da Turma")
        document.addSubject("Relatório de distribuição de alunos por idade e género")
        document.addCreationDate()

        document.open()

        // ----------------------------------------------------------
        // TÍTULO + DATA
        // ----------------------------------------------------------
        val titulo = Paragraph("Estatísticas da Turma", fTitulo)
        titulo.alignment    = Element.ALIGN_LEFT
        titulo.spacingAfter = 3f
        document.add(titulo)

        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
        val dataP = Paragraph("Gerado em $dataAtual", fData)
        dataP.alignment    = Element.ALIGN_LEFT
        dataP.spacingAfter = 12f
        document.add(dataP)

        // Separador
        val linhaSep = LineSeparator(0.5f, 100f, BORDER, Element.ALIGN_CENTER, -2f)
        document.add(Chunk(linhaSep))
        document.add(Paragraph(" ", fDado))

        // ----------------------------------------------------------
        // VERIFICAÇÃO DE DADOS
        // ----------------------------------------------------------
        if (idadesBundle == null || idadesGeneroBundle == null) {
            document.close()
            return
        }

        val idadesComAlunos = (5..60)
            .filter { idadesBundle.getInt(it.toString(), 0) > 0 }
            .sorted()

        if (idadesComAlunos.isEmpty()) {
            document.close()
            return
        }

        // ----------------------------------------------------------
        // TÍTULO DA SECÇÃO
        // ----------------------------------------------------------
        val tituloDistrib = Paragraph("Distribuição por Idade e Género", fSecao)
        tituloDistrib.spacingBefore = 8f
        tituloDistrib.spacingAfter  = 5f
        document.add(tituloDistrib)

        // ----------------------------------------------------------
        // TABELA: CLASSE | [H, M por cada idade] | TOTAL H | TOTAL M | TOTAL HM
        // ----------------------------------------------------------
        val numIdades  = idadesComAlunos.size
        val numColunas = 1 + numIdades * 2 + 3

        val tblIdades = PdfPTable(numColunas)
        tblIdades.widthPercentage = 100f

        val widths = FloatArray(numColunas)
        widths[0] = 2.0f
        for (i in 1..(numIdades * 2)) widths[i] = 0.85f
        widths[numColunas - 3] = 1.1f
        widths[numColunas - 2] = 1.1f
        widths[numColunas - 1] = 1.2f
        tblIdades.setWidths(widths)

        // Helpers — fundo sempre branco, apenas bordas pretas
        fun celulaHeader(texto: String, colspan: Int = 1, rowspan: Int = 1): PdfPCell {
            val c = PdfPCell(Phrase(texto, fBold))
            c.backgroundColor     = WHITE
            c.horizontalAlignment = Element.ALIGN_CENTER
            c.verticalAlignment   = Element.ALIGN_MIDDLE
            c.borderColor         = BORDER
            c.borderWidth         = 0.5f
            c.setPadding(5f)
            if (colspan > 1) c.colspan = colspan
            if (rowspan > 1) c.rowspan = rowspan
            return c
        }

        fun celulaDado(texto: String, negrito: Boolean = false, colspan: Int = 1, rowspan: Int = 1): PdfPCell {
            val fonte = if (negrito) fBold else fDado
            val c = PdfPCell(Phrase(texto, fonte))
            c.backgroundColor     = WHITE
            c.horizontalAlignment = Element.ALIGN_CENTER
            c.verticalAlignment   = Element.ALIGN_MIDDLE
            c.borderColor         = BORDER
            c.borderWidth         = 0.5f
            c.setPadding(5f)
            if (colspan > 1) c.colspan = colspan
            if (rowspan > 1) c.rowspan = rowspan
            return c
        }

        // ---- LINHA 1: "CLASSE" | "IDADE DOS ALUNOS EM ANOS" | "TOTAL" ----
        tblIdades.addCell(celulaHeader("CLASSE", rowspan = 3))
        tblIdades.addCell(celulaHeader("IDADE DOS ALUNOS EM ANOS", colspan = numIdades * 2))
        tblIdades.addCell(celulaHeader("TOTAL", colspan = 3))

        // ---- LINHA 2: idades específicas (colspan=2 por idade) ----
        for (idade in idadesComAlunos) {
            val label = if (idade <= 9) "0$idade anos" else "$idade anos"
            tblIdades.addCell(celulaHeader(label, colspan = 2))
        }
        tblIdades.addCell(celulaHeader("H"))
        tblIdades.addCell(celulaHeader("M"))
        tblIdades.addCell(celulaHeader("HM"))

        // ---- LINHA 3: H e M por cada idade ----
        for (i in idadesComAlunos.indices) {
            tblIdades.addCell(celulaHeader("H"))
            tblIdades.addCell(celulaHeader("M"))
        }
        // Células alinhamento para as colunas de totais (já declaradas em linha 2)
        tblIdades.addCell(celulaHeader(""))
        tblIdades.addCell(celulaHeader(""))
        tblIdades.addCell(celulaHeader(""))

        // ---- LINHA DE DADOS: valores H e M individuais por idade ----
        // rowspan=2 para abranger linha de H/M e linha de subtotais HM
        tblIdades.addCell(celulaDado("ALUNOS", negrito = true, rowspan = 2))

        var somaH = 0
        var somaM = 0
        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            somaH += h
            somaM += m
            tblIdades.addCell(celulaDado(h.toString()))
            tblIdades.addCell(celulaDado(m.toString()))
        }
        // Totais gerais H | M | HM
        tblIdades.addCell(celulaDado(somaH.toString(), negrito = true))
        tblIdades.addCell(celulaDado(somaM.toString(), negrito = true))
        tblIdades.addCell(celulaDado((somaH + somaM).toString(), negrito = true))

        // ---- LINHA DE SUBTOTAIS HM por idade (colspan=2) ----
        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            tblIdades.addCell(celulaDado((h + m).toString(), negrito = true, colspan = 2))
        }
        // Total absoluto final (colspan=3)
        tblIdades.addCell(celulaDado(totalAlunos.toString(), negrito = true, colspan = 3))

        document.add(tblIdades)

        // ----------------------------------------------------------
        // RODAPÉ
        // ----------------------------------------------------------
        document.add(Paragraph(" ", fDado))
        document.add(Chunk(linhaSep))

        val rodape = Paragraph("APPauta  •  Documento gerado automaticamente", fRodape)
        rodape.alignment    = Element.ALIGN_CENTER
        rodape.spacingBefore = 4f
        document.add(rodape)

        document.close()
    }

    // Método auxiliar
    private fun addCellToTable(table: PdfPTable, label: String, value: String, fonteLabel: Font, fonteValue: Font) {
        var cell = PdfPCell(Phrase(label, fonteLabel))
        cell.backgroundColor = BaseColor.WHITE
        cell.horizontalAlignment = Element.ALIGN_LEFT
        cell.borderColor = BaseColor.LIGHT_GRAY
        cell.setPadding(8f)
        table.addCell(cell)

        cell = PdfPCell(Phrase(value, fonteValue))
        cell.backgroundColor = BaseColor.WHITE
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.borderColor = BaseColor.LIGHT_GRAY
        cell.setPadding(8f)
        table.addCell(cell)
    }

}