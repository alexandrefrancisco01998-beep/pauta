package com.ap.pautaa.sala

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.sala.AlunoActivity
import com.google.android.material.chip.Chip
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import java.io.IOException
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.*

class AlunoAdapter(
    private val context: Context,
    private val alunoList: MutableList<Aluno>,
    private val disciplinaId: Long,
    private val onAlunoDeleted: (Aluno) -> Unit,
    private val onAlunoEdit: (Aluno) -> Unit
) : RecyclerView.Adapter<AlunoAdapter.AlunoViewHolder>() {

    // ── Lista original para filtro ─────────────────────────────
    private var originalList: MutableList<Aluno> = mutableListOf<Aluno>().also { it.addAll(alunoList) }

    // ── SAF ────────────────────────────────────────────────────
    private var createDocumentLauncher: ActivityResultLauncher<String>? = null
    private var currentAlunoForPdf: Aluno? = null

    fun setCreateDocumentLauncher(launcher: ActivityResultLauncher<String>) {
        this.createDocumentLauncher = launcher
    }

    // ── Filtros ────────────────────────────────────────────────

    fun syncOriginalList() {
        originalList.clear()
        originalList.addAll(alunoList)
    }

    fun clearFilter() {
        alunoList.clear()
        alunoList.addAll(originalList)
        notifyDataSetChanged()
    }

    fun filterByName(query: String) {
        val termo = normalizar(query)
        alunoList.clear()
        if (termo.isEmpty()) {
            alunoList.addAll(originalList)
        } else {
            originalList.filterTo(alunoList) { normalizar(it.nome).contains(termo) }
        }
        notifyDataSetChanged()
    }

    private fun normalizar(texto: String): String {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .trim()
    }

    // ── RecyclerView ───────────────────────────────────────────

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlunoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_aluno_firebase, parent, false)
        return AlunoViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlunoViewHolder, position: Int) {
        val aluno = alunoList[position]
        holder.bind(aluno, position)
        holder.btnOverflow.setOnClickListener { view -> showPopupMenu(view, aluno) }
    }

    override fun getItemCount(): Int = alunoList.size

    // ── Popup menu ─────────────────────────────────────────────

    private fun showPopupMenu(view: View, aluno: Aluno) {
        val isNightMode = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        val popupMenu = if (isNightMode) {
            PopupMenu(ContextThemeWrapper(context, R.style.PopupMenuDarkTheme), view)
        } else {
            PopupMenu(context, view)
        }

        popupMenu.menuInflater.inflate(R.menu.menu_disciplinas, popupMenu.menu)

        try {
            val popup = PopupMenu::class.java.getDeclaredField("mPopup")
            popup.isAccessible = true
            val helper = popup.get(popupMenu)
            helper.javaClass.getDeclaredMethod("setForceShowIcon", Boolean::class.java)
                .invoke(helper, true)
        } catch (_: Exception) {}

        popupMenu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_show_code -> { showAlunoCodigoDialog(aluno); true }
                R.id.action_edit      -> { onAlunoEdit(aluno); true }
                R.id.action_delete    -> { showDeleteDialog(aluno); true }
                R.id.action_print     -> { exportToPdfWithSAF(aluno); true }
                else                  -> false
            }
        }

        popupMenu.show()
    }

    // ── Código único ───────────────────────────────────────────

    private fun showAlunoCodigoDialog(aluno: Aluno) {
        val loadingDialog = AlertDialog.Builder(context)
            .setTitle("Buscando Código")
            .setMessage("Aguarde, consultando backup...")
            .setCancelable(false)
            .create()
        loadingDialog.show()

        buscarCodigoAlunoNoFirebase(aluno) { codigoUnico ->
            loadingDialog.dismiss()

            if (codigoUnico.isNullOrEmpty()) {
                AlertDialog.Builder(context)
                    .setTitle("Código Indisponível")
                    .setMessage(
                        "Este aluno ainda não possui um código único.\n\n" +
                                "O código é gerado automaticamente ao fazer backup da turma.\n\n" +
                                "Aluno: ${aluno.nome}\nNúmero: ${aluno.numero}"
                    )
                    .setPositiveButton("Entendi") { d, _ -> d.dismiss() }
                    .show()
                return@buscarCodigoAlunoNoFirebase
            }

            val codigoFormatado = if (codigoUnico.contains("-")) codigoUnico
            else codigoUnico.chunked(4).joinToString("-")

            val mensagem = buildString {
                append("Aluno: ${aluno.nome}\n")
                append("Número: ${aluno.numero ?: "N/A"}\n\n")
                append("Código Único:\n$codigoFormatado\n\n")
                append("ℹ Este código pode ser usado pelos encarregados de educação para acessar as informações do aluno.")
            }

            AlertDialog.Builder(context)
                .setTitle("Código do Aluno")
                .setMessage(mensagem)
                .setPositiveButton("Copiar Código") { d, _ ->
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Código do Aluno", codigoFormatado))
                    Toast.makeText(context, "Código copiado!", Toast.LENGTH_SHORT).show()
                    d.dismiss()
                }
                .setNegativeButton("Fechar") { d, _ -> d.dismiss() }
                .show()
        }
    }

    private fun buscarCodigoAlunoNoFirebase(aluno: Aluno, callback: (String?) -> Unit) {
        FirebaseDatabase.getInstance().getReference("alunos_codigo")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val codigo = snapshot.children.firstOrNull { snap ->
                        val nome   = snap.child("alunoNome").value as? String
                        val numero = (snap.child("alunoNumero").value as? Long)?.toInt()
                        nome?.trim().equals(aluno.nome?.trim(), ignoreCase = true) == true &&
                                numero == aluno.numero
                    }?.key
                    callback(codigo)
                }
                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(context, "Erro ao buscar código: ${error.message}", Toast.LENGTH_SHORT).show()
                    callback(null)
                }
            })
    }

    // ── Navegação para sub-ecrãs (delega à Activity) ──────────
    // Os métodos abaixo são chamados pelos botões fora do RecyclerView,
    // via SalaAlunosListaFragment → SalaAlunoActivity.
    // O adapter já não lança Activities directamente.

    fun openTotalsActivity() {
        (context as? AlunoActivity)?.openTotals()
    }

    fun openOrfaosActivity() {
        (context as? AlunoActivity)?.openOrfaos()
    }

    fun openDeficienciaActivity() {
        (context as? AlunoActivity)?.openDeficiencia()
    }

    fun openPdfExportActivity() {
        val intent = Intent(context, com.ap.pautaa.PdfExportActivity::class.java).apply {
            putExtra("SALA_ID", disciplinaId.toString())
        }
        context.startActivity(intent)
    }

    // ── PDF individual ─────────────────────────────────────────

    private fun exportToPdfWithSAF(aluno: Aluno) {
        if (createDocumentLauncher == null) {
            Toast.makeText(context, "Erro: Launcher não configurado", Toast.LENGTH_SHORT).show()
            return
        }
        currentAlunoForPdf = aluno
        val filename = "ficha_${aluno.nome.replace(" ", "")}" +
                "${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.pdf"
        createDocumentLauncher?.launch(filename)
    }

    fun handleSafResult(uri: Uri?) {
        if (uri != null && currentAlunoForPdf != null) {
            createBeautifulPdf(currentAlunoForPdf!!, uri)
        } else {
            Toast.makeText(context, "Operação cancelada", Toast.LENGTH_SHORT).show()
        }
        currentAlunoForPdf = null
    }

    private fun createBeautifulPdf(aluno: Aluno, uri: Uri) {
        try {
            val document     = Document(PageSize.A4, 50f, 50f, 50f, 50f)
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Não foi possível abrir o arquivo para escrita")
            val writer = PdfWriter.getInstance(document, outputStream)

            writer.pageEvent = object : PdfPageEventHelper() {
                override fun onEndPage(writer: PdfWriter, document: Document) {
                    val footerTable = PdfPTable(1).apply { totalWidth = document.pageSize.width - 100f }
                    val footerText  = "Documento gerado em ${
                        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())
                    }"
                    val footerCell = PdfPCell(
                        Phrase(footerText, FontFactory.getFont(FontFactory.HELVETICA, 8f, BaseColor.GRAY))
                    ).apply {
                        border              = Rectangle.NO_BORDER
                        horizontalAlignment = Element.ALIGN_CENTER
                    }
                    footerTable.addCell(footerCell)
                    footerTable.writeSelectedRows(0, -1, 50f, 50f, writer.directContent)
                }
            }

            document.open()

            val primaryColor   = BaseColor(0, 123, 255)
            val secondaryColor = BaseColor(108, 117, 125)
            val accentColor    = BaseColor(40, 167, 69)
            val dangerColor    = BaseColor(220, 53, 69)
            val warningColor   = BaseColor(255, 193, 7)

            val titleFont   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 24f, primaryColor)
            val sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, primaryColor)
            val labelFont   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
            val textFont    = FontFactory.getFont(FontFactory.HELVETICA, 12f, BaseColor.BLACK)
            val smallFont   = FontFactory.getFont(FontFactory.HELVETICA, 10f, secondaryColor)

            // Cabeçalho
            val headerTable = PdfPTable(1).apply {
                widthPercentage = 100f; spacingAfter = 20f
            }
            headerTable.addCell(PdfPCell(Phrase("FICHA DO ALUNO", titleFont)).apply {
                horizontalAlignment = Element.ALIGN_CENTER
                border              = Rectangle.NO_BORDER
                paddingBottom       = 15f
            })
            headerTable.addCell(PdfPCell().apply {
                border             = Rectangle.NO_BORDER
                borderWidthBottom  = 2f
                borderColorBottom  = primaryColor
                fixedHeight        = 5f
            })
            document.add(headerTable)

            // Dados pessoais
            document.add(createSectionWithHeader("DADOS PESSOAIS", sectionFont, primaryColor))
            val personalTable = PdfPTable(2).apply {
                widthPercentage = 100f
                setWidths(floatArrayOf(1f, 2f))
                spacingBefore = 10f; spacingAfter = 20f
            }
            addStyledRow(personalTable, "Nome:", aluno.nome, labelFont, textFont)
            addStyledRow(personalTable, "Género:", if (aluno.genero == "H") "Homem" else "Mulher", labelFont, textFont)
            addStyledRow(personalTable, "Idade:", "${aluno.idade} anos", labelFont, textFont)
            if (!aluno.codigoUnicoAluno.isNullOrEmpty()) {
                val cod = if (aluno.codigoUnicoAluno.contains("-")) aluno.codigoUnicoAluno
                else aluno.codigoUnicoAluno.chunked(4).joinToString("-")
                addStyledRow(personalTable, "Código Único:", cod, labelFont, textFont)
            }
            document.add(personalTable)

            // Informações especiais
            if (aluno.temDeficiencia || aluno.ehOrfao) {
                document.add(createSectionWithHeader("INFORMACOES ESPECIAIS", sectionFont, warningColor))
                val specialTable = PdfPTable(2).apply {
                    widthPercentage = 100f
                    setWidths(floatArrayOf(1f, 2f))
                    spacingBefore = 10f; spacingAfter = 20f
                }
                if (aluno.temDeficiencia)
                    addStyledRow(specialTable, "Deficiência:", aluno.tipoDeficiencia, labelFont, textFont, warningColor)
                if (aluno.ehOrfao)
                    addStyledRow(specialTable, "Situação familiar:", "Órfão de ${aluno.tipoOrfao}", labelFont, textFont, dangerColor)
                document.add(specialTable)
            }

            // Resumo
            document.add(createSectionWithHeader("RESUMO", sectionFont, accentColor))
            val statsTable = PdfPTable(3).apply {
                widthPercentage = 100f; spacingBefore = 10f; spacingAfter = 20f
            }
            addStatsCard(statsTable, "Idade",  "${aluno.idade}", "anos", primaryColor)
            addStatsCard(statsTable, "Status",
                if (aluno.temDeficiencia || aluno.ehOrfao) "Especial" else "Regular", "",
                if (aluno.temDeficiencia || aluno.ehOrfao) warningColor else accentColor)
            addStatsCard(statsTable, "Género", if (aluno.genero == "H") "M" else "F", "", primaryColor)
            document.add(statsTable)

            // Observações
            document.add(createSectionWithHeader("OBSERVACOES", sectionFont, secondaryColor))
            val obsTable = PdfPTable(1).apply { widthPercentage = 100f; spacingBefore = 10f }
            repeat(6) {
                obsTable.addCell(PdfPCell(Phrase("", textFont)).apply {
                    fixedHeight  = 25f
                    borderColor  = BaseColor.LIGHT_GRAY
                    paddingLeft  = 10f
                    paddingTop   = 8f
                })
            }
            document.add(obsTable)

            // Assinaturas
            document.add(Chunk.NEWLINE)
            document.add(Chunk.NEWLINE)
            val signTable = PdfPTable(2).apply { widthPercentage = 100f; spacingBefore = 30f }
            signTable.addCell(PdfPCell(Phrase("${"_".repeat(30)}\nResponsável", smallFont)).apply {
                border = Rectangle.NO_BORDER; horizontalAlignment = Element.ALIGN_CENTER
            })
            signTable.addCell(PdfPCell(Phrase("${"_".repeat(30)}\nData: ____/____/____", smallFont)).apply {
                border = Rectangle.NO_BORDER; horizontalAlignment = Element.ALIGN_CENTER
            })
            document.add(signTable)

            document.close()
            outputStream.close()

            Toast.makeText(context, "PDF criado com sucesso!", Toast.LENGTH_SHORT).show()
            openPdfWithUri(uri)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Erro ao criar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun createSectionWithHeader(title: String, font: Font, color: BaseColor): PdfPTable {
        return PdfPTable(1).apply {
            widthPercentage = 100f; spacingBefore = 15f
            addCell(PdfPCell(Phrase(title, font)).apply {
                backgroundColor = BaseColor(color.red, color.green, color.blue, 30)
                border          = Rectangle.NO_BORDER
                paddingLeft     = 15f; paddingTop = 8f; paddingBottom = 8f
            })
        }
    }

    private fun addStyledRow(
        table: PdfPTable, label: String, value: String,
        labelFont: Font, valueFont: Font, accentColor: BaseColor? = null
    ) {
        table.addCell(PdfPCell(Phrase(label, labelFont)).apply {
            border          = Rectangle.NO_BORDER
            paddingLeft     = 15f; paddingTop = 8f; paddingBottom = 8f
            backgroundColor = BaseColor(248, 249, 250)
        })
        table.addCell(PdfPCell(Phrase(value, valueFont)).apply {
            border      = Rectangle.NO_BORDER
            paddingLeft = 15f; paddingTop = 8f; paddingBottom = 8f
            if (accentColor != null)
                backgroundColor = BaseColor(accentColor.red, accentColor.green, accentColor.blue, 20)
        })
    }

    private fun addStatsCard(table: PdfPTable, title: String, value: String, unit: String, color: BaseColor) {
        table.addCell(PdfPCell(
            Phrase("$title\n$value $unit", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, color))
        ).apply {
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            backgroundColor     = BaseColor(color.red, color.green, color.blue, 15)
            border              = Rectangle.NO_BORDER
            paddingTop          = 15f; paddingBottom = 15f
        })
    }

    private fun openPdfWithUri(uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
            }
            context.startActivity(Intent.createChooser(intent, "Abrir PDF com..."))
        } catch (_: Exception) {
            Toast.makeText(context, "PDF salvo com sucesso!", Toast.LENGTH_SHORT).show()
        }
    }

    // ── Dialog apagar ──────────────────────────────────────────

    private fun showDeleteDialog(aluno: Aluno) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.apagaraluno, null)
        val dialog = AlertDialog.Builder(context)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialogView.findViewById<ImageView>(R.id.dialogIcon).setImageResource(R.drawable.logo)
        dialogView.findViewById<TextView>(R.id.dialogTitle).text   = "Confirmar Exclusão"
        dialogView.findViewById<TextView>(R.id.dialogMessage).text = "Deseja excluir o aluno ${aluno.nome}?"

        dialogView.findViewById<TextView>(R.id.dialogConfirm).setOnClickListener {
            onAlunoDeleted(aluno)
            dialog.dismiss()
        }
        dialogView.findViewById<TextView>(R.id.dialogCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    // ── ViewHolder ─────────────────────────────────────────────

    inner class AlunoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val imgGenero:   ImageView       = view.findViewById(R.id.img_genero)
        private val txtNome:     TextView        = view.findViewById(R.id.txt_nome)
        private val chipIdade:   Chip            = view.findViewById(R.id.chip_idade)
        val     btnOverflow:     ImageButton     = view.findViewById(R.id.btn_overflow)
        private val alunoLayout: ConstraintLayout = view.findViewById(R.id.aluno)

        fun bind(aluno: Aluno, position: Int) {
            txtNome.text   = "${position + 1}. ${aluno.nome}"
            chipIdade.text = "${aluno.idade} anos"
            imgGenero.setImageResource(
                if (aluno.genero == "H") R.drawable.ic_male else R.drawable.ic_female
            )
            chipIdade.chipBackgroundColor =
                ContextCompat.getColorStateList(context, R.color.cardes)
        }
    }
}

