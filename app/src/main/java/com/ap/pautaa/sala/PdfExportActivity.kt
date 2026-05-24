package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import android.graphics.Color
import com.google.android.material.button.MaterialButton
import android.view.Window
import android.net.Uri
import android.view.View
import androidx.appcompat.widget.Toolbar
import android.os.Bundle
import android.os.Environment
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import com.itextpdf.text.*
import com.itextpdf.text.pdf.ColumnText
import android.content.res.Configuration
import com.ap.pautaa.R
import com.ap.pautaa.sala.SQL.AlunoHelper
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfPageEventHelper
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

class PdfExportActivity : BaseActivity() {

    private lateinit var btnExportarTodos: Button
    private lateinit var btnExportarHomens: Button
    private lateinit var btnExportarMulheres: Button
    private lateinit var btnBaixarCSV: Button

    private var salaId: String = ""
    private lateinit var alunoHelper: AlunoHelper
    private var salaNome: String = ""

    // Variáveis para controle do SAF
    private var filtroAtual: String = ""
    private var arquivoTemporario: File? = null

    // Cores do PDF
    private val corPrincipal = BaseColor(66, 133, 244)
    private val corSecundaria = BaseColor(219, 235, 255)
    private val corHeader = BaseColor(33, 33, 33)
    private val corZebra = BaseColor(245, 245, 245)

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            salvarPdfComSAF(uri)
        } else {
            Toast.makeText(this, getString(R.string.operacao_cancelada_pelo_usuario), Toast.LENGTH_SHORT).show()
        }
    }

    private val createCsvDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            salvarCsvComSAF(uri)
        } else {
            Toast.makeText(this, getString(R.string.operacao_cancelada_pelo_usuario), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pdf_export)

        android.util.Log.d("PdfExport", "=== ONCREATE INICIADO ===")

        alunoHelper = AlunoHelper(this)

        salaId = intent.getStringExtra("SALA_ID") ?: ""
        salaNome = intent.getStringExtra("SALA_NOME") ?: "Sala"

        android.util.Log.d("PdfExport", "SalaId recebido: '$salaId' (length: ${salaId.length})")
        android.util.Log.d("PdfExport", "SalaNome recebido: '$salaNome'")

        if (salaId.isEmpty()) {
            android.util.Log.e("PdfExport", " ERRO: SalaId está vazio!")
            Toast.makeText(this, getString(R.string.erro_id_da_sala_invalido), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        //  TESTE IMEDIATO: Buscar alunos logo após receber o salaId
        testarBuscaAlunos()

        btnExportarTodos = findViewById(R.id.btnExportarTodos)
        btnExportarHomens = findViewById(R.id.btnExportarHomens)
        btnExportarMulheres = findViewById(R.id.btnExportarMulheres)
        btnBaixarCSV = findViewById(R.id.btnVoltar)

        btnExportarTodos.setOnClickListener { openExportDialog("todos") }
        btnExportarHomens.setOnClickListener { openExportDialog("H") }
        btnExportarMulheres.setOnClickListener { openExportDialog("M") }
        btnBaixarCSV.setOnClickListener { openCsvExportDialog() }
    }

    //  MÉTODO DE TESTE: Verificar se consegue buscar alunos
    private fun testarBuscaAlunos() {
        android.util.Log.d("PdfExport", "=== TESTE DE BUSCA DE ALUNOS ===")

        try {
            val alunos = alunoHelper.getAlunosBySalaId(salaId)
            android.util.Log.d("PdfExport", " Busca executada com sucesso")
            android.util.Log.d("PdfExport", "Total de alunos encontrados: ${alunos.size}")

            if (alunos.isNotEmpty()) {
                android.util.Log.d("PdfExport", "Primeiro aluno: ${alunos[0].nome}")
                android.util.Log.d("PdfExport", "SalaId do primeiro aluno: ${alunos[0].id}") // Pode ter outro campo
            } else {
                android.util.Log.w("PdfExport", " Nenhum aluno encontrado para salaId: '$salaId'")

                //  VERIFICAR SE EXISTEM ALUNOS NO BANCO (independente da sala)
                verificarAlunosNoBanco()
            }

        } catch (e: Exception) {
            android.util.Log.e("PdfExport", " ERRO ao buscar alunos: ${e.message}")
            e.printStackTrace()
        }
    }

    //  VERIFICAR SE HÁ ALUNOS NO BANCO (qualquer sala)
    private fun verificarAlunosNoBanco() {
        android.util.Log.d("PdfExport", "=== VERIFICANDO TODOS OS ALUNOS NO BANCO ===")

        try {
            val db = alunoHelper.readableDatabase
            val cursor = db.rawQuery("SELECT COUNT(*) FROM alunos", null)

            if (cursor.moveToFirst()) {
                val totalAlunos = cursor.getInt(0)
                android.util.Log.d("PdfExport", "Total de alunos no banco (todas as salas): $totalAlunos")
            }
            cursor.close()

            //  VERIFICAR QUAIS salaIds EXISTEM
            val cursorSalas = db.rawQuery("SELECT DISTINCT salaId FROM alunos", null)
            android.util.Log.d("PdfExport", "SalaIds encontrados no banco:")

            while (cursorSalas.moveToNext()) {
                val salaIdBanco = cursorSalas.getString(0)
                android.util.Log.d("PdfExport", "  - '$salaIdBanco'")
            }
            cursorSalas.close()

            //  COMPARAR COM O salaId RECEBIDO
            android.util.Log.d("PdfExport", "SalaId que estamos buscando: '$salaId'")

        } catch (e: Exception) {
            android.util.Log.e("PdfExport", " Erro ao verificar banco: ${e.message}")
            e.printStackTrace()
        }
    }

    private fun openCsvExportDialog() {
        android.util.Log.d("PdfExport", "=== OPEN CSV EXPORT DIALOG ===")

        val todosAlunos = alunoHelper.getAlunosBySalaId(salaId)
        android.util.Log.d("PdfExport", "Alunos para CSV: ${todosAlunos.size}")

        if (todosAlunos.isEmpty()) {
            android.util.Log.w("PdfExport", " Nenhum aluno para exportar CSV")
            Toast.makeText(this, getString(R.string.nenhum_aluno_encontrado_para_exportar), Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.baixar_lista_csv))
            .setMessage("Deseja baixar a lista de alunos em formato CSV?\n\nTotal de alunos: ${todosAlunos.size}")
            .setPositiveButton("Baixar") { _, _ -> iniciarExportacaoCSV() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun iniciarExportacaoCSV() {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val nomeArquivo = "${salaNome.replace(" ", "_")}_Lista_Alunos_$timestamp.csv"
        createCsvDocumentLauncher.launch(nomeArquivo)
    }

    private fun salvarCsvComSAF(uri: Uri) {
        val todosAlunos = alunoHelper.getAlunosBySalaId(salaId)
        android.util.Log.d("PdfExport", "Gerando CSV com ${todosAlunos.size} alunos")

        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write("Nome Completo\n")

                    for (aluno in todosAlunos) {
                        val nomeEscapado = aluno.nome.replace("\"", "\"\"")
                        val nomeFormatado = if (nomeEscapado.contains(",") ||
                            nomeEscapado.contains("\n") ||
                            nomeEscapado.contains("\"")) {
                            "\"$nomeEscapado\""
                        } else {
                            nomeEscapado
                        }
                        writer.write("$nomeFormatado\n")
                    }
                }
            }

            val cursor = contentResolver.query(uri, null, null, null, null)
            var fileName = "lista_alunos.csv"
            cursor?.use {
                if (it.moveToFirst()) {
                    val displayNameIndex = it.getColumnIndex("_display_name")
                    if (displayNameIndex != -1) {
                        fileName = it.getString(displayNameIndex)
                    }
                }
            }

            Toast.makeText(this, "CSV salvo com sucesso: $fileName", Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("PdfExport", "Erro ao gerar CSV: ${e.message}")
            Toast.makeText(this, "Erro ao gerar CSV: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun openExportDialog(filtro: String) {
        val dialogTitle = when (filtro) {
            "H" -> "Exportar lista de alunos (Masculino)"
            "M" -> "Exportar lista de alunas (Feminino)"
            else -> "Exportar lista de todos os alunos"
        }

        AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setMessage(getString(R.string.deseja_exportar_a_lista_para_pdf))
            .setPositiveButton("Exportar") { _, _ -> iniciarExportacaoSAF(filtro) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun iniciarExportacaoSAF(filtro: String) {
        android.util.Log.d("PdfExport", "=== INICIAR EXPORTACAO SAF ===")
        android.util.Log.d("PdfExport", "Filtro: $filtro")

        val todosAlunos = alunoHelper.getAlunosBySalaId(salaId)
        android.util.Log.d("PdfExport", "Total de alunos no banco: ${todosAlunos.size}")

        val alunosFiltrados = when (filtro) {
            "H" -> todosAlunos.filter { it.genero.equals("H", ignoreCase = true) }
            "M" -> todosAlunos.filter { it.genero.equals("M", ignoreCase = true) }
            else -> todosAlunos
        }

        android.util.Log.d("PdfExport", "Alunos após filtro '$filtro': ${alunosFiltrados.size}")

        if (alunosFiltrados.isEmpty()) {
            Toast.makeText(this, getString(R.string.nenhum_aluno_encontrado_com_esse_filtro), Toast.LENGTH_SHORT).show()
            return
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val tipoFiltro = when (filtro) {
            "H" -> "_Masculino"
            "M" -> "_Feminino"
            else -> "_Todos"
        }

        val nomeArquivo = "${salaNome.replace(" ", "_")}${tipoFiltro}_$timestamp.pdf"
        filtroAtual = filtro
        createDocumentLauncher.launch(nomeArquivo)
    }

    private fun salvarPdfComSAF(uri: Uri) {
        val todosAlunos = alunoHelper.getAlunosBySalaId(salaId)

        val alunosFiltrados = when (filtroAtual) {
            "H" -> todosAlunos.filter { it.genero.equals("H", ignoreCase = true) }
            "M" -> todosAlunos.filter { it.genero.equals("M", ignoreCase = true) }
            else -> todosAlunos
        }

        android.util.Log.d("PdfExport", "Gerando PDF com ${alunosFiltrados.size} alunos")

        try {
            val arquivoTemp = File.createTempFile("temp_pdf", ".pdf", cacheDir)
            criarPDF(arquivoTemp, alunosFiltrados, filtroAtual)

            contentResolver.openOutputStream(uri)?.use { outputStream ->
                arquivoTemp.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            arquivoTemp.delete()

            val cursor = contentResolver.query(uri, null, null, null, null)
            var fileName = "documento.pdf"
            cursor?.use {
                if (it.moveToFirst()) {
                    val displayNameIndex = it.getColumnIndex("_display_name")
                    if (displayNameIndex != -1) {
                        fileName = it.getString(displayNameIndex)
                    }
                }
            }

            showPdfSavedDialogSAF(uri, fileName)

        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("PdfExport", "Erro ao gerar PDF: ${e.message}")
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun criarPDF(arquivo: File, alunos: List<Aluno>, filtro: String) {
        val documento = Document(PageSize.A4)
        documento.setMargins(36f, 36f, 50f, 50f)

        val writer = PdfWriter.getInstance(documento, FileOutputStream(arquivo))

        writer.setPageEvent(object : PdfPageEventHelper() {
            override fun onEndPage(writer: PdfWriter, document: Document) {
                val font = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
                val phrase = Phrase("Página ${writer.pageNumber}", font)

                val cb = writer.directContent
                ColumnText.showTextAligned(
                    cb, Element.ALIGN_CENTER, phrase,
                    (document.right() - document.left()) / 2 + document.leftMargin(),
                    document.bottom() - 10, 0f
                )
            }
        })

        documento.open()

        val tipoFiltro = when (filtro) {
            "H" -> "Masculino"
            "M" -> "Feminino"
            else -> "Todos"
        }

        adicionarCabecalho(documento, tipoFiltro)
        adicionarEstatisticas(documento, alunos)
        adicionarLegendas(documento)
        adicionarTabela(documento, alunos)
        adicionarRodape(documento)

        documento.close()
    }

    private fun showPdfSavedDialogSAF(uri: Uri, nomeArquivo: String) {
        Toast.makeText(this, "PDF salvo com sucesso: $nomeArquivo", Toast.LENGTH_LONG).show()
    }

    private fun exportarPdfLegado(filtro: String) {
        val todosAlunos = alunoHelper.getAlunosBySalaId(salaId)

        val alunosFiltrados = when (filtro) {
            "H" -> todosAlunos.filter { it.genero.equals("H", ignoreCase = true) }
            "M" -> todosAlunos.filter { it.genero.equals("M", ignoreCase = true) }
            else -> todosAlunos
        }

        if (alunosFiltrados.isEmpty()) {
            Toast.makeText(this, getString(R.string.nenhum_aluno_encontrado_com_esse_filtro), Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val diretorio = getDiretorioInterno()
            if (!diretorio.exists()) {
                diretorio.mkdirs()
            }

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val tipoFiltro = when (filtro) {
                "H" -> "_Masculino"
                "M" -> "_Feminino"
                else -> "_Todos"
            }

            val nomeArquivo = "${salaNome.replace(" ", "_")}${tipoFiltro}_$timestamp.pdf"
            val arquivo = File(diretorio, nomeArquivo)

            criarPDF(arquivo, alunosFiltrados, filtro)
            showPdfSavedDialog(arquivo, nomeArquivo)

        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("PdfExport", "Erro ao gerar PDF: ${e.message}")
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun getDiretorioInterno(): File {
        val documentsDir = File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "aproveitamento_pedagogico")
        if (!documentsDir.exists()) {
            documentsDir.mkdirs()
        }
        return documentsDir
    }

    private fun showPdfSavedDialog(arquivo: File, nomeArquivo: String) {
        Toast.makeText(this, "PDF salvo: $nomeArquivo", Toast.LENGTH_LONG).show()
    }

    private fun adicionarCabecalho(documento: Document, filtro: String) {
        val fonteTituloApp = Font(Font.FontFamily.HELVETICA, 24f, Font.BOLD, corPrincipal)
        val tituloApp = Paragraph(" LISTA DE ALUNOS : $filtro", fonteTituloApp).apply {
            alignment = Element.ALIGN_CENTER
            spacingAfter = 10f
        }
        documento.add(tituloApp)

        val dataFormatada = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault()).format(Date())
        val textoData = Paragraph(" Relatório gerado em: $dataFormatada", Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply {
            alignment = Element.ALIGN_RIGHT
            spacingAfter = 15f
        }
        documento.add(textoData)
    }

    private fun adicionarEstatisticas(documento: Document, alunos: List<Aluno>) {
        val tituloEstatisticas = Paragraph(" ESTATÍSTICAS", Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corHeader)).apply {
            spacingBefore = 10f
            spacingAfter = 10f
        }
        documento.add(tituloEstatisticas)

        val totalAlunos = alunos.size
        val homens = alunos.count { it.genero.equals("H", ignoreCase = true) }
        val mulheres = alunos.count { it.genero.equals("M", ignoreCase = true) }
        val orfaos = alunos.count { it.ehOrfao }
        val comDeficiencia = alunos.count { it.temDeficiencia }

        val tabelaEstatisticas = PdfPTable(5)
        tabelaEstatisticas.widthPercentage = 100f
        tabelaEstatisticas.setWidths(floatArrayOf(1f, 1f, 1f, 1f, 1f))
        tabelaEstatisticas.spacingAfter = 15f

        val fonteEstatHeader = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
        val fonteEstatValor = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corHeader)

        val headers = listOf(" Total", " Homens", " Mulheres", " Órfãos", " Deficiência")
        for (titulo in headers) {
            val cell = PdfPCell(Paragraph(titulo, fonteEstatHeader)).apply {
                backgroundColor = corPrincipal
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                setPadding(8f)
                borderWidth = 0f
            }
            tabelaEstatisticas.addCell(cell)
        }

        for (valor in listOf(totalAlunos, homens, mulheres, orfaos, comDeficiencia)) {
            val cell = PdfPCell(Paragraph(valor.toString(), fonteEstatValor)).apply {
                backgroundColor = corSecundaria
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                setPadding(10f)
                borderWidth = 0f
            }
            tabelaEstatisticas.addCell(cell)
        }

        documento.add(tabelaEstatisticas)
    }

    private fun adicionarLegendas(documento: Document) {
        val tituloLegendas = Paragraph(" LEGENDAS", Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corHeader)).apply {
            spacingBefore = 10f
            spacingAfter = 8f
        }
        documento.add(tituloLegendas)

        val fonteLegendasTexto = Font(Font.FontFamily.HELVETICA, 10f)

        val tabelaLegendas = PdfPTable(2)
        tabelaLegendas.widthPercentage = 60f
        tabelaLegendas.setWidths(floatArrayOf(1f, 4f))
        tabelaLegendas.horizontalAlignment = Element.ALIGN_LEFT
        tabelaLegendas.spacingAfter = 15f

        addCellLegenda(tabelaLegendas, "H", " Masculino/Homem", fonteLegendasTexto)
        addCellLegenda(tabelaLegendas, "M", " Feminino/Mulher", fonteLegendasTexto)

        documento.add(tabelaLegendas)
    }

    private fun addCellLegenda(tabela: PdfPTable, codigo: String, descricao: String, fonte: Font) {
        val cellCodigo = PdfPCell(Paragraph(codigo, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD))).apply {
            horizontalAlignment = Element.ALIGN_CENTER
            backgroundColor = corSecundaria
            setPadding(5f)
            borderWidth = 0.5f
            borderColor = BaseColor.LIGHT_GRAY
        }
        tabela.addCell(cellCodigo)

        val cellDescricao = PdfPCell(Paragraph(descricao, fonte)).apply {
            setPadding(5f)
            borderWidth = 0.5f
            borderColor = BaseColor.LIGHT_GRAY
        }
        tabela.addCell(cellDescricao)
    }

    private fun adicionarTabela(documento: Document, alunos: List<Aluno>) {
        val tituloTabela = Paragraph(" LISTA DETALHADA DE ALUNOS", Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corHeader)).apply {
            spacingBefore = 10f
            spacingAfter = 10f
        }
        documento.add(tituloTabela)

        val tabela = PdfPTable(5)
        tabela.widthPercentage = 100f
        tabela.setWidths(floatArrayOf(0.8f, 3.5f, 1f, 1f, 3f))
        tabela.spacingBefore = 5f

        val fonteHeader = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, BaseColor.WHITE)
        addCellHeader(tabela, "Nº", fonteHeader)
        addCellHeader(tabela, "Nome Completo", fonteHeader)
        addCellHeader(tabela, "Gênero", fonteHeader)
        addCellHeader(tabela, "Idade", fonteHeader)
        addCellHeader(tabela, "Observações", fonteHeader)

        val fonteNormal = Font(Font.FontFamily.HELVETICA, 9f)
        val fonteNegrito = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD)

        for ((index, aluno) in alunos.withIndex()) {
            val isZebra = index % 2 == 0
            val corFundo = if (isZebra) corZebra else BaseColor.WHITE

            addCell(tabela, (index + 1).toString(), fonteNegrito, corFundo, Element.ALIGN_CENTER)
            addCell(tabela, aluno.nome, fonteNormal, corFundo, Element.ALIGN_LEFT)

            val generoTexto = if (aluno.genero.equals("H", true)) " M" else " F"
            addCell(tabela, generoTexto, fonteNegrito, corFundo, Element.ALIGN_CENTER)

            addCell(tabela, "${aluno.idade} anos", fonteNormal, corFundo, Element.ALIGN_CENTER)

            val observacoes = StringBuilder()
            if (aluno.temDeficiencia) {
                observacoes.append(" Deficiência: ${aluno.tipoDeficiencia}")
            }
            if (aluno.ehOrfao) {
                if (observacoes.isNotEmpty()) observacoes.append("\n")
                observacoes.append(" Órfão: ${aluno.tipoOrfao}")
            }
            if (observacoes.isEmpty()) {
                observacoes.append("")
            }

            addCell(tabela, observacoes.toString(), fonteNormal, corFundo, Element.ALIGN_LEFT)
        }

        documento.add(tabela)
    }

    private fun adicionarRodape(documento: Document) {
        documento.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 10f)))

        val linha = LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -5f)
        documento.add(linha)

        val rodape = Paragraph(
            " Este documento foi gerado automaticamente pelo aplicativo PAUTA.\n© ${Calendar.getInstance().get(Calendar.YEAR)}.",
            Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
        ).apply {
            alignment = Element.ALIGN_CENTER
            spacingBefore = 8f
        }
        documento.add(rodape)
    }

    private fun addCellHeader(tabela: PdfPTable, texto: String, fonte: Font) {
        val cell = PdfPCell(Paragraph(texto, fonte)).apply {
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(8f)
            backgroundColor = corPrincipal
            borderColor = BaseColor.WHITE
            borderWidth = 1f
        }
        tabela.addCell(cell)
    }

    private fun addCell(tabela: PdfPTable, texto: String, fonte: Font, corFundo: BaseColor, alinhamento: Int) {
        val cell = PdfPCell(Paragraph(texto, fonte)).apply {
            setPadding(6f)
            backgroundColor = corFundo
            horizontalAlignment = alinhamento
            verticalAlignment = Element.ALIGN_MIDDLE
            borderColor = BaseColor.LIGHT_GRAY
            borderWidth = 0.5f
        }
        tabela.addCell(cell)
    }
}
