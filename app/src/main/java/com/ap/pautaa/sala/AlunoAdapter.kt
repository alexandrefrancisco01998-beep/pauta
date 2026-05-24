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
import com.ap.pautaa.DeficienciaActivity
import com.ap.pautaa.OrfaosActivity
import com.ap.pautaa.PdfExportActivity
import com.ap.pautaa.R
import com.ap.pautaa.TotalsActivity
import com.google.android.material.chip.Chip
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class AlunoAdapter(
    private val context: Context,
    private val alunoList: MutableList<Aluno>,
    private val disciplinaId: Long,
    private val onAlunoDeleted: (Aluno) -> Unit,
    private val onAlunoEdit: (Aluno) -> Unit
) : RecyclerView.Adapter<AlunoAdapter.AlunoViewHolder>() {

    // Launcher para SAF - deve ser inicializado pela Activity
    private var createDocumentLauncher: ActivityResultLauncher<String>? = null
    private var currentAlunoForPdf: Aluno? = null

    fun setCreateDocumentLauncher(launcher: ActivityResultLauncher<String>) {
        this.createDocumentLauncher = launcher
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlunoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_aluno_firebase, parent, false)
        return AlunoViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlunoViewHolder, position: Int) {
        val aluno = alunoList[position]
        holder.bind(aluno, position)

        // Configurar menu de opções
        holder.btnOverflow.setOnClickListener { view ->
            showPopupMenu(view, aluno)
        }
    }

    override fun getItemCount(): Int = alunoList.size

    private fun showPopupMenu(view: View, aluno: Aluno) {
        val isNightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        val popupMenu = if (isNightMode) {
            val wrapper = ContextThemeWrapper(context, R.style.PopupMenuDarkTheme)
            PopupMenu(wrapper, view)
        } else {
            PopupMenu(context, view)
        }

        popupMenu.menuInflater.inflate(R.menu.menu_disciplinas, popupMenu.menu)

        try {
            val popup = PopupMenu::class.java.getDeclaredField("mPopup")
            popup.isAccessible = true
            val menuPopupHelper = popup.get(popupMenu)
            val setForceShowIcon = menuPopupHelper.javaClass.getDeclaredMethod("setForceShowIcon", Boolean::class.java)
            setForceShowIcon.invoke(menuPopupHelper, true)
        } catch (e: Exception) {
            // Ignorar se não conseguir forçar os ícones
        }

        popupMenu.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_show_code -> {
                    showAlunoCodigoDialog(aluno)
                    true
                }
                R.id.action_edit -> {
                    onAlunoEdit(aluno)
                    true
                }
                R.id.action_delete -> {
                    showDeleteDialog(aluno)
                    true
                }
                R.id.action_print -> {
                    exportToPdfWithSAF(aluno)
                    true
                }
                else -> false
            }
        }

        popupMenu.show()
    }

    /**
     * Exibe o código único do aluno buscando do Firebase
     */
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
                    .setMessage("Este aluno ainda não possui um código único.\n\nO código é gerado automaticamente ao fazer backup da turma.\n\nAluno: ${aluno.nome}\nNúmero: ${aluno.numero}")
                    .setPositiveButton("Entendi") { dialog, _ ->
                        dialog.dismiss()
                    }
                    .show()
                return@buscarCodigoAlunoNoFirebase
            }

            val codigoFormatado = if (codigoUnico.contains("-")) {
                codigoUnico
            } else {
                codigoUnico.chunked(4).joinToString("-")
            }

            val mensagem = buildString {
                append("Aluno: ${aluno.nome}\n")
                append("Número: ${aluno.numero ?: "N/A"}\n\n")
                append("Código Único:\n")
                append("$codigoFormatado\n\n")
                append("ℹ Este código pode ser usado pelos encarregados de educação para acessar as informações do aluno.")
            }

            AlertDialog.Builder(context)
                .setTitle("Código do Aluno")
                .setMessage(mensagem)
                .setPositiveButton("Copiar Código") { dialog, _ ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("Código do Aluno", codigoFormatado)
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(context, "Código copiado!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
                .setNegativeButton("Fechar") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }
    }

    /**
     * Busca o código único do aluno no Firebase
     */
    private fun buscarCodigoAlunoNoFirebase(aluno: Aluno, callback: (String?) -> Unit) {
        val firebaseDb = FirebaseDatabase.getInstance()
        val alunosCodigoRef = firebaseDb.getReference("alunos_codigo")

        alunosCodigoRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var codigoEncontrado: String? = null

                for (codigoSnapshot in snapshot.children) {
                    val alunoNome = codigoSnapshot.child("alunoNome").value as? String
                    val alunoNumero = (codigoSnapshot.child("alunoNumero").value as? Long)?.toInt()

                    if (alunoNome?.trim()?.equals(aluno.nome?.trim(), ignoreCase = true) == true &&
                        alunoNumero == aluno.numero) {
                        codigoEncontrado = codigoSnapshot.key
                        break
                    }
                }

                callback(codigoEncontrado)
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(context, "Erro ao buscar código: ${error.message}", Toast.LENGTH_SHORT).show()
                callback(null)
            }
        })
    }

    /**
     * Abre a Activity de Totais com estatísticas detalhadas
     */
    fun openTotalsActivity() {
        val idadesBundle = Bundle()
        val idadesGeneroBundle = Bundle()
        val totalHomens = alunoList.count { it.genero == "H" }
        val totalMulheres = alunoList.count { it.genero != "H" }

        val idadesHomens = mutableMapOf<Int, Int>()
        val idadesMulheres = mutableMapOf<Int, Int>()

        for (i in 5..60) {
            idadesHomens[i] = 0
            idadesMulheres[i] = 0
        }

        alunoList.forEach { aluno ->
            val idade = aluno.idade
            if (idade in 5..60) {
                val totalIdade = idadesBundle.getInt(idade.toString(), 0) + 1
                idadesBundle.putInt(idade.toString(), totalIdade)

                if (aluno.genero == "H") {
                    idadesHomens[idade] = idadesHomens[idade]!! + 1
                } else {
                    idadesMulheres[idade] = idadesMulheres[idade]!! + 1
                }
            }
        }

        for (i in 5..60) {
            if (idadesHomens[i]!! > 0) {
                idadesGeneroBundle.putInt("${i}_H", idadesHomens[i]!!)
            }
            if (idadesMulheres[i]!! > 0) {
                idadesGeneroBundle.putInt("${i}_M", idadesMulheres[i]!!)
            }
        }

        val intent = Intent(context, TotalsActivity::class.java).apply {
            putExtra("TURMA_ID", disciplinaId)
            putExtra("TOTAL_HOMENS", totalHomens)
            putExtra("TOTAL_MULHERES", totalMulheres)
            putExtra("TOTAL_ALUNOS", totalHomens + totalMulheres)
            putExtra("IDADES_BUNDLE", idadesBundle)
            putExtra("IDADES_GENERO_BUNDLE", idadesGeneroBundle)
        }

        context.startActivity(intent)
    }

    /**
     * Abre a Activity de Órfãos por gênero
     */
    fun openOrfaosActivity() {
        val orfaosHomens = alunoList.filter { it.ehOrfao && it.genero == "H" }
        val orfaosMulheres = alunoList.filter { it.ehOrfao && it.genero != "H" }

        val orfaosHomensIds = orfaosHomens.map { it.id }.toLongArray()
        val orfaosMulheresIds = orfaosMulheres.map { it.id }.toLongArray()

        val intent = Intent(context, OrfaosActivity::class.java).apply {
            putExtra("TURMA_ID", disciplinaId)
            putExtra("ORFAOS_HOMENS_IDS", orfaosHomensIds)
            putExtra("ORFAOS_MULHERES_IDS", orfaosMulheresIds)
            putExtra("TOTAL_ORFAOS_HOMENS", orfaosHomens.size)
            putExtra("TOTAL_ORFAOS_MULHERES", orfaosMulheres.size)
        }

        context.startActivity(intent)
    }

    /**
     * Abre a Activity de Deficiências
     */
    fun openDeficienciaActivity() {
        val intent = Intent(context, DeficienciaActivity::class.java).apply {
            putExtra("TURMA_ID", disciplinaId)
        }
        context.startActivity(intent)
    }

    /**
     * Abre a Activity de Exportação de PDF
     */
    fun openPdfExportActivity() {
        val intent = Intent(context, PdfExportActivity::class.java).apply {
            putExtra("SALA_ID", disciplinaId)
        }
        context.startActivity(intent)
    }

    private fun exportToPdfWithSAF(aluno: Aluno) {
        if (createDocumentLauncher == null) {
            Toast.makeText(context, "Erro: Launcher não configurado", Toast.LENGTH_SHORT).show()
            return
        }

        currentAlunoForPdf = aluno
        val filename = "ficha_${aluno.nome.replace(" ", "")}${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.pdf"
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
            val document = Document(PageSize.A4, 50f, 50f, 50f, 50f)
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Não foi possível abrir o arquivo para escrita")

            val writer = PdfWriter.getInstance(document, outputStream)

            writer.pageEvent = object : PdfPageEventHelper() {
                override fun onEndPage(writer: PdfWriter, document: Document) {
                    val footerTable = PdfPTable(1)
                    footerTable.totalWidth = document.pageSize.width - 100f
                    footerTable.setTotalWidth(floatArrayOf(1f))

                    val footerText = "Documento gerado em ${SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())}"
                    val footerCell = PdfPCell(Phrase(footerText, FontFactory.getFont(FontFactory.HELVETICA, 8f, BaseColor.GRAY)))
                    footerCell.border = Rectangle.NO_BORDER
                    footerCell.horizontalAlignment = Element.ALIGN_CENTER
                    footerTable.addCell(footerCell)

                    footerTable.writeSelectedRows(0, -1, 50f, 50f, writer.directContent)
                }
            }

            document.open()

            val primaryColor = BaseColor(0, 123, 255)
            val secondaryColor = BaseColor(108, 117, 125)
            val accentColor = BaseColor(40, 167, 69)
            val dangerColor = BaseColor(220, 53, 69)
            val warningColor = BaseColor(255, 193, 7)

            val titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 24f, primaryColor)
            val sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, primaryColor)
            val labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
            val textFont = FontFactory.getFont(FontFactory.HELVETICA, 12f, BaseColor.BLACK)
            val smallFont = FontFactory.getFont(FontFactory.HELVETICA, 10f, secondaryColor)

            val headerTable = PdfPTable(1)
            headerTable.widthPercentage = 100f
            headerTable.spacingAfter = 20f

            val titleCell = PdfPCell(Phrase("FICHA DO ALUNO", titleFont))
            titleCell.horizontalAlignment = Element.ALIGN_CENTER
            titleCell.border = Rectangle.NO_BORDER
            titleCell.paddingBottom = 15f
            headerTable.addCell(titleCell)

            val lineCell = PdfPCell()
            lineCell.border = Rectangle.NO_BORDER
            lineCell.borderWidthBottom = 2f
            lineCell.borderColorBottom = primaryColor
            lineCell.fixedHeight = 5f
            headerTable.addCell(lineCell)

            document.add(headerTable)

            val personalDataSection = createSectionWithHeader("👤 DADOS PESSOAIS", sectionFont, primaryColor)
            document.add(personalDataSection)

            val personalTable = PdfPTable(2)
            personalTable.widthPercentage = 100f
            personalTable.setWidths(floatArrayOf(1f, 2f))
            personalTable.spacingBefore = 10f
            personalTable.spacingAfter = 20f

            addStyledRow(personalTable, "Nome:", aluno.nome, labelFont, textFont)

            val genderText = if (aluno.genero == "H") "👨 Homem" else "👩 Mulher"
            addStyledRow(personalTable, "Gênero:", genderText, labelFont, textFont)

            addStyledRow(personalTable, "Idade:", "${aluno.idade} anos", labelFont, textFont)

            if (!aluno.codigoUnicoAluno.isNullOrEmpty()) {
                val codigoFormatado = if (aluno.codigoUnicoAluno.contains("-")) {
                    aluno.codigoUnicoAluno
                } else {
                    aluno.codigoUnicoAluno.chunked(4).joinToString("-")
                }
                addStyledRow(personalTable, "Código Único:", codigoFormatado, labelFont, textFont)
            }

            document.add(personalTable)

            if (aluno.temDeficiencia || aluno.ehOrfao) {
                val specialSection = createSectionWithHeader("⚠ INFORMAÇÕES ESPECIAIS", sectionFont, warningColor)
                document.add(specialSection)

                val specialTable = PdfPTable(2)
                specialTable.widthPercentage = 100f
                specialTable.setWidths(floatArrayOf(1f, 2f))
                specialTable.spacingBefore = 10f
                specialTable.spacingAfter = 20f

                if (aluno.temDeficiencia) {
                    addStyledRow(specialTable, "♿ Deficiência:", aluno.tipoDeficiencia, labelFont, textFont, warningColor)
                }

                if (aluno.ehOrfao) {
                    addStyledRow(specialTable, "🏠 Situação familiar:", "Órfão de ${aluno.tipoOrfao}", labelFont, textFont, dangerColor)
                }

                document.add(specialTable)
            }

            val statsSection = createSectionWithHeader("📊 RESUMO", sectionFont, accentColor)
            document.add(statsSection)

            val statsTable = PdfPTable(3)
            statsTable.widthPercentage = 100f
            statsTable.spacingBefore = 10f
            statsTable.spacingAfter = 20f

            addStatsCard(statsTable, "Idade", "${aluno.idade}", "anos", primaryColor)
            addStatsCard(statsTable, "Status", if (aluno.temDeficiencia || aluno.ehOrfao) "Especial" else "Regular", "", if (aluno.temDeficiencia || aluno.ehOrfao) warningColor else accentColor)
            addStatsCard(statsTable, "Gênero", if (aluno.genero == "H") "M" else "F", "", primaryColor)

            document.add(statsTable)

            val observationsSection = createSectionWithHeader("📝 OBSERVAÇÕES", sectionFont, secondaryColor)
            document.add(observationsSection)

            val observationTable = PdfPTable(1)
            observationTable.widthPercentage = 100f
            observationTable.spacingBefore = 10f

            for (i in 1..6) {
                val observationCell = PdfPCell(Phrase("", textFont))
                observationCell.fixedHeight = 25f
                observationCell.borderColor = BaseColor.LIGHT_GRAY
                observationCell.paddingLeft = 10f
                observationCell.paddingTop = 8f
                observationTable.addCell(observationCell)
            }

            document.add(observationTable)

            document.add(Chunk.NEWLINE)
            document.add(Chunk.NEWLINE)

            val signatureTable = PdfPTable(2)
            signatureTable.widthPercentage = 100f
            signatureTable.spacingBefore = 30f

            val leftSignature = PdfPCell(Phrase("_".repeat(30) + "\nResponsável", smallFont))
            leftSignature.border = Rectangle.NO_BORDER
            leftSignature.horizontalAlignment = Element.ALIGN_CENTER

            val rightSignature = PdfPCell(Phrase("_".repeat(30) + "\nData: ____/____/____", smallFont))
            rightSignature.border = Rectangle.NO_BORDER
            rightSignature.horizontalAlignment = Element.ALIGN_CENTER

            signatureTable.addCell(leftSignature)
            signatureTable.addCell(rightSignature)

            document.add(signatureTable)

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
        val sectionTable = PdfPTable(1)
        sectionTable.widthPercentage = 100f
        sectionTable.spacingBefore = 15f

        val headerCell = PdfPCell(Phrase(title, font))
        headerCell.backgroundColor = BaseColor(color.red, color.green, color.blue, 30)
        headerCell.border = Rectangle.NO_BORDER
        headerCell.paddingLeft = 15f
        headerCell.paddingTop = 8f
        headerCell.paddingBottom = 8f

        sectionTable.addCell(headerCell)
        return sectionTable
    }

    private fun addStyledRow(table: PdfPTable, label: String, value: String, labelFont: Font, valueFont: Font, accentColor: BaseColor? = null) {
        val labelCell = PdfPCell(Phrase(label, labelFont))
        labelCell.border = Rectangle.NO_BORDER
        labelCell.paddingLeft = 15f
        labelCell.paddingTop = 8f
        labelCell.paddingBottom = 8f
        labelCell.backgroundColor = BaseColor(248, 249, 250)

        val valueCell = PdfPCell(Phrase(value, valueFont))
        valueCell.border = Rectangle.NO_BORDER
        valueCell.paddingLeft = 15f
        valueCell.paddingTop = 8f
        valueCell.paddingBottom = 8f

        if (accentColor != null) {
            valueCell.backgroundColor = BaseColor(accentColor.red, accentColor.green, accentColor.blue, 20)
        }

        table.addCell(labelCell)
        table.addCell(valueCell)
    }

    private fun addStatsCard(table: PdfPTable, title: String, value: String, unit: String, color: BaseColor) {
        val cardContent = "$title\n$value $unit"
        val cardFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, color)

        val cardCell = PdfPCell(Phrase(cardContent, cardFont))
        cardCell.horizontalAlignment = Element.ALIGN_CENTER
        cardCell.verticalAlignment = Element.ALIGN_MIDDLE
        cardCell.backgroundColor = BaseColor(color.red, color.green, color.blue, 15)
        cardCell.border = Rectangle.NO_BORDER
        cardCell.paddingTop = 15f
        cardCell.paddingBottom = 15f

        table.addCell(cardCell)
    }

    private fun openPdfWithUri(uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
            }

            val chooser = Intent.createChooser(intent, "Abrir PDF com...")

            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(chooser)
            } else {
                Toast.makeText(context, "PDF salvo com sucesso!", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "PDF salvo com sucesso!", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }

    private fun showDeleteDialog(aluno: Aluno) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.apagaraluno, null)

        val dialog = AlertDialog.Builder(context)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        val confirmButton: TextView = dialogView.findViewById(R.id.dialogConfirm)
        val cancelButton: TextView = dialogView.findViewById(R.id.dialogCancel)
        val dialogIcon: ImageView = dialogView.findViewById(R.id.dialogIcon)
        val dialogTitle: TextView = dialogView.findViewById(R.id.dialogTitle)
        val dialogMessage: TextView = dialogView.findViewById(R.id.dialogMessage)

        dialogIcon.setImageResource(R.drawable.logo)
        dialogTitle.text = "Confirmar Exclusão"
        dialogMessage.text = "Deseja excluir o aluno ${aluno.nome}?"

        confirmButton.setOnClickListener {
            onAlunoDeleted(aluno)
            dialog.dismiss()
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    // ===================== VIEW HOLDER =====================
    inner class AlunoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        // REMOVIDO: cardView - não existe no XML
        private val imgGenero: ImageView = view.findViewById(R.id.img_genero)
        private val txtNome: TextView = view.findViewById(R.id.txt_nome)
        private val chipIdade: Chip = view.findViewById(R.id.chip_idade)
        val btnOverflow: ImageButton = view.findViewById(R.id.btn_overflow)
        private val alunoLayout: ConstraintLayout = view.findViewById(R.id.aluno)

        fun bind(aluno: Aluno, position: Int) {
            txtNome.text = "${position + 1}. ${aluno.nome}"
            chipIdade.text = "${aluno.idade} anos"

            if (aluno.genero == "H") {
                imgGenero.setImageResource(R.drawable.ic_male)
            } else {
                imgGenero.setImageResource(R.drawable.ic_female)
            }

            setupSpecialIndicators(aluno)
        }

        private fun setupSpecialIndicators(aluno: Aluno) {
            when {
                aluno.temDeficiencia -> {
                    chipIdade.chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.cardes)
                }
                aluno.ehOrfao -> {
                    chipIdade.chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.cardes)
                }
                else -> {
                    chipIdade.chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.cardes)
                }
            }
        }
    }
}