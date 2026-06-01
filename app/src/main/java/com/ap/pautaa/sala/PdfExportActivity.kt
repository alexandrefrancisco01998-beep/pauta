package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.widget.TextView
import android.graphics.Color
import com.google.android.material.button.MaterialButton
import android.view.Window
import android.net.Uri
import android.view.View
import androidx.appcompat.widget.Toolbar
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import com.itextpdf.text.*
import com.itextpdf.text.pdf.ColumnText
import com.ap.pautaa.R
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class PdfExportActivity : BaseActivity() {

    private lateinit var btnExportarTodos: Button
    private lateinit var btnExportarHomens: Button
    private lateinit var btnExportarMulheres: Button
    private lateinit var btnBaixarCSV: Button
    private lateinit var txtStatus: TextView

    private var salaId: String = ""
    private var salaNome: String = ""

    // Cache de alunos carregados do Firestore
    private var alunosCache: List<Aluno> = emptyList()

    // Controlo do filtro actual para o SAF
    private var filtroAtual: String = ""
    private var arquivoTemporario: File? = null

    // Firebase
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Cores do PDF
    private val corPrincipal  = BaseColor(66, 133, 244)
    private val corSecundaria = BaseColor(219, 235, 255)
    private val corHeader     = BaseColor(33, 33, 33)
    private val corZebra      = BaseColor(245, 245, 245)

    // ── SAF launchers ──────────────────────────────────────────

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) salvarPdfComSAF(uri)
        else Toast.makeText(this, getString(R.string.operacao_cancelada_pelo_usuario), Toast.LENGTH_SHORT).show()
    }

    private val createCsvDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) salvarCsvComSAF(uri)
        else Toast.makeText(this, getString(R.string.operacao_cancelada_pelo_usuario), Toast.LENGTH_SHORT).show()
    }

    // ── Ciclo de vida ──────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pdf_export)

        salaId   = intent.getStringExtra("SALA_ID")   ?: ""
        salaNome = intent.getStringExtra("SALA_NOME") ?: "Sala"

        if (salaId.isEmpty()) {
            Toast.makeText(this, getString(R.string.erro_id_da_sala_invalido), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initViews()
        setBotoesHabilitados(false)
        carregarAlunosDoFirestore()
    }

    // ── Views ──────────────────────────────────────────────────

    private fun initViews() {
        btnExportarTodos   = findViewById(R.id.btnExportarTodos)
        btnExportarHomens  = findViewById(R.id.btnExportarHomens)
        btnExportarMulheres = findViewById(R.id.btnExportarMulheres)
        btnBaixarCSV       = findViewById(R.id.btnVoltar)
        txtStatus          = findViewById<TextView?>(R.id.txtStatus)?.also {
            it.visibility = View.VISIBLE
            it.text = getString(R.string.carregando_notas)
        } ?: TextView(this) // fallback silencioso se a view não existir no layout

        btnExportarTodos.setOnClickListener    { openExportDialog("todos") }
        btnExportarHomens.setOnClickListener   { openExportDialog("H") }
        btnExportarMulheres.setOnClickListener { openExportDialog("M") }
        btnBaixarCSV.setOnClickListener        { openCsvExportDialog() }
    }

    private fun setBotoesHabilitados(enabled: Boolean) {
        btnExportarTodos.isEnabled    = enabled
        btnExportarHomens.isEnabled   = enabled
        btnExportarMulheres.isEnabled = enabled
        btnBaixarCSV.isEnabled        = enabled
    }

    // ── Firestore ──────────────────────────────────────────────

    private fun carregarAlunosDoFirestore() {
        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .orderBy("nome")
            .get()
            .addOnSuccessListener { snapshot ->
                alunosCache = snapshot.documents.mapNotNull { doc ->
                    val nome = doc.getString("nome") ?: return@mapNotNull null
                    Aluno(
                        id               = doc.id.hashCode().toLong(),
                        nome             = nome,
                        idade            = doc.getLong("idade")?.toInt() ?: 0,
                        genero           = doc.getString("genero") ?: "M",
                        disciplinaId     = 0L,
                        turmaId          = 0L,
                        numero           = 0,
                        temDeficiencia   = doc.getBoolean("temDeficiencia") ?: false,
                        tipoDeficiencia  = doc.getString("tipoDeficiencia") ?: "",
                        ehOrfao          = doc.getBoolean("ehOrfao") ?: false,
                        tipoOrfao        = doc.getString("tipoOrfao") ?: "",
                        media            = 0.0,
                        notas            = MutableList(12) { null },
                        codigoUnicoAluno = null,
                        firestoreId      = doc.id
                    )
                }

                txtStatus.visibility = View.GONE
                setBotoesHabilitados(true)

                if (alunosCache.isEmpty()) {
                    Toast.makeText(
                        this,
                        getString(R.string.nenhum_aluno_encontrado_para_exportar),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .addOnFailureListener { e ->
                txtStatus.text = getString(R.string.erro_ao_criar_arquivo)
                Toast.makeText(
                    this,
                    "Erro ao carregar alunos: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // ── Diálogos de exportação ─────────────────────────────────

    private fun openExportDialog(filtro: String) {
        val alunos = filtrarAlunos(filtro)

        if (alunos.isEmpty()) {
            Toast.makeText(
                this,
                getString(R.string.nenhum_aluno_encontrado_para_exportar),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val descricaoFiltro = when (filtro) {
            "H"   -> "Masculino (${alunos.size})"
            "M"   -> "Feminino (${alunos.size})"
            else  -> "Todos (${alunos.size})"
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.export_pdf_description))
            .setMessage("Exportar lista — $descricaoFiltro alunos?")
            .setPositiveButton(getString(R.string.export_all_students)) { _, _ ->
                filtroAtual = filtro
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                createDocumentLauncher.launch("lista_alunos_${filtro}_$timestamp.pdf")
            }
            .setNegativeButton(getString(R.string.cancelar), null)
            .show()
    }

    private fun openCsvExportDialog() {
        if (alunosCache.isEmpty()) {
            Toast.makeText(
                this,
                getString(R.string.nenhum_aluno_encontrado_para_exportar),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.baixar_lista_csv))
            .setMessage("Deseja baixar a lista de alunos em formato CSV?\n\nTotal de alunos: ${alunosCache.size}")
            .setPositiveButton("Baixar") { _, _ -> iniciarExportacaoCSV() }
            .setNegativeButton(getString(R.string.cancelar), null)
            .show()
    }

    // ── Exportação PDF via SAF ─────────────────────────────────

    private fun salvarPdfComSAF(uri: Uri) {
        val alunos = filtrarAlunos(filtroAtual)

        if (alunos.isEmpty()) {
            Toast.makeText(
                this,
                getString(R.string.nenhum_aluno_encontrado_para_exportar),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                gerarPdf(outputStream, alunos, filtroAtual)
            }
            Toast.makeText(this, getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }

    private fun gerarPdf(
        outputStream: java.io.OutputStream,
        alunos: List<Aluno>,
        filtro: String
    ) {
        val document = Document(PageSize.A4, 36f, 36f, 54f, 36f)
        val writer   = PdfWriter.getInstance(document, outputStream)
        writer.pageEvent = RodapeEvento(salaNome)
        document.open()

        // Título
        val fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, corPrincipal)
        val titulo = when (filtro) {
            "H"  -> "Lista de Alunos — Masculino"
            "M"  -> "Lista de Alunas — Feminino"
            else -> "Lista de Alunos — Todos"
        }
        document.add(Paragraph(titulo, fontTitulo).also { it.spacingAfter = 4f })

        // Sub-título
        val fontSub = FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.GRAY)
        document.add(Paragraph("$salaNome  •  Total: ${alunos.size}", fontSub).also { it.spacingAfter = 12f })
        document.add(LineSeparator(1f, 100f, corPrincipal, Element.ALIGN_LEFT, -2f))

        // Tabela
        val tabela = PdfPTable(floatArrayOf(0.5f, 3f, 1f, 1.2f, 1.2f, 1.2f)).also {
            it.widthPercentage    = 100f
            it.spacingBefore      = 12f
            it.headerRows         = 1
        }

        // Cabeçalho
        listOf("Nº", "Nome", "Género", "Def.", "Orfão", "Idade").forEach { texto ->
            tabela.addCell(celulaHeader(texto))
        }

        // Linhas
        alunos.forEachIndexed { index, aluno ->
            val fundo = if (index % 2 == 0) BaseColor.WHITE else corZebra
            tabela.addCell(celula("${index + 1}", fundo, Element.ALIGN_CENTER))
            tabela.addCell(celula(aluno.nome, fundo, Element.ALIGN_LEFT))
            tabela.addCell(celula(if (aluno.genero == "H") "Masc." else "Fem.", fundo, Element.ALIGN_CENTER))
            tabela.addCell(celula(if (aluno.temDeficiencia) "Sim" else "—", fundo, Element.ALIGN_CENTER))
            tabela.addCell(celula(if (aluno.ehOrfao) "Sim" else "—", fundo, Element.ALIGN_CENTER))
            tabela.addCell(celula(if (aluno.idade > 0) "${aluno.idade}" else "—", fundo, Element.ALIGN_CENTER))
        }

        document.add(tabela)
        document.close()
    }

    private fun celulaHeader(texto: String): PdfPCell {
        val font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, BaseColor.WHITE)
        return PdfPCell(Phrase(texto, font)).also {
            it.backgroundColor  = corHeader
            it.paddingTop        = 6f
            it.paddingBottom     = 6f
            it.horizontalAlignment = Element.ALIGN_CENTER
            it.borderColor       = BaseColor.WHITE
        }
    }

    private fun celula(texto: String, fundo: BaseColor, alinhamento: Int): PdfPCell {
        val font = FontFactory.getFont(FontFactory.HELVETICA, 9f, BaseColor.DARK_GRAY)
        return PdfPCell(Phrase(texto, font)).also {
            it.backgroundColor     = fundo
            it.paddingTop           = 5f
            it.paddingBottom        = 5f
            it.paddingLeft          = 4f
            it.paddingRight         = 4f
            it.horizontalAlignment  = alinhamento
            it.borderColor          = BaseColor(220, 220, 220)
        }
    }

    // ── Exportação CSV via SAF ─────────────────────────────────

    private fun iniciarExportacaoCSV() {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        createCsvDocumentLauncher.launch("lista_alunos_$timestamp.csv")
    }

    private fun salvarCsvComSAF(uri: Uri) {
        if (alunosCache.isEmpty()) return

        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                val writer = OutputStreamWriter(outputStream, StandardCharsets.UTF_8)
                writer.write("\uFEFF") // BOM para Excel
                writer.write("Nº,Nome,Género,Deficiência,Orfão,Idade\n")

                alunosCache.forEachIndexed { index, aluno ->
                    val genero    = if (aluno.genero == "H") "Masculino" else "Feminino"
                    val def       = if (aluno.temDeficiencia) "Sim" else "Não"
                    val orfao     = if (aluno.ehOrfao) "Sim" else "Não"
                    val idade     = if (aluno.idade > 0) "${aluno.idade}" else ""
                    val nomeEsc   = "\"${aluno.nome.replace("\"", "\"\"")}\""
                    writer.write("${index + 1},$nomeEsc,$genero,$def,$orfao,$idade\n")
                }

                writer.flush()
            }
            Toast.makeText(this, "CSV exportado com sucesso!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Erro ao gerar CSV: ${e.message}", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }

    // ── Utilitários ────────────────────────────────────────────

    private fun filtrarAlunos(filtro: String): List<Aluno> = when (filtro) {
        "H"  -> alunosCache.filter { it.genero == "H" }
        "M"  -> alunosCache.filter { it.genero != "H" }
        else -> alunosCache
    }

    // ── Rodapé do PDF ──────────────────────────────────────────

    inner class RodapeEvento(private val nomeSala: String) : PdfPageEventHelper() {
        private val fontRodape = FontFactory.getFont(FontFactory.HELVETICA, 7f, BaseColor.GRAY)

        override fun onEndPage(writer: PdfWriter, document: Document) {
            val cb    = writer.directContent
            val texto = Phrase("$nomeSala  •  Página ${writer.pageNumber}  •  Gerado por Pautaa", fontRodape)
            ColumnText.showTextAligned(
                cb,
                Element.ALIGN_CENTER,
                texto,
                (document.left() + document.right()) / 2,
                document.bottom() - 10,
                0f
            )
        }
    }
}