package com.ap.pautaa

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
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.itextpdf.text.*
import com.itextpdf.text.factories.GreekAlphabetFactory.getString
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

    // Lista original para restaurar após filtro de pesquisa
    private val alunoListOriginal: MutableList<Aluno> = mutableListOf<Aluno>().apply { addAll(alunoList) }

    // Launcher para SAF - inicializado pela Activity/Fragment
    private var createDocumentLauncher: ActivityResultLauncher<String>? = null
    private var currentAlunoForPdf: Aluno? = null

    fun setCreateDocumentLauncher(launcher: ActivityResultLauncher<String>) {
        this.createDocumentLauncher = launcher
    }

    //
    // RecyclerView
    //

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlunoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_aluno, parent, false)
        return AlunoViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlunoViewHolder, position: Int) {
        val aluno = alunoList[position]
        holder.bind(aluno, position)
        holder.btnOverflow.setOnClickListener { view -> showPopupMenu(view, aluno) }
    }

    override fun getItemCount(): Int = alunoList.size

    //
    // Filtros — chamados pela AlunoActivity via chips e pesquisa
    //

    /**
     * Pesquisa em tempo real pelo nome do aluno.
     * Uma query vazia restaura a lista completa.
     */
    fun filterByName(query: String) {
        alunoList.clear()
        if (query.isEmpty()) {
            alunoList.addAll(alunoListOriginal)
        } else {
            val q = query.lowercase()
            alunoList.addAll(alunoListOriginal.filter { it.nome.lowercase().contains(q) })
        }
        notifyDataSetChanged()
    }

    /**
     * Remove qualquer filtro activo e mostra todos os alunos.
     * Chamado pelo chip "Todos".
     */
    fun clearFilter() {
        alunoList.clear()
        alunoList.addAll(alunoListOriginal)
        notifyDataSetChanged()
    }

    /**
     * Sincroniza a lista original sempre que o Fragment adiciona/remove alunos.
     * Deve ser chamado após qualquer alteração à lista principal.
     */
    fun syncOriginalList() {
        alunoListOriginal.clear()
        alunoListOriginal.addAll(alunoList)
    }

    //
    // Popup menu
    //

    private fun showPopupMenu(view: View, aluno: Aluno) {
        val isNightMode = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        val popupMenu = if (isNightMode) {
            PopupMenu(ContextThemeWrapper(context, R.style.PopupMenuDarkTheme), view)
        } else {
            PopupMenu(context, view)
        }

        popupMenu.menuInflater.inflate(R.menu.menu_disciplinas, popupMenu.menu)

        // Forçar ícones visíveis no popup (API reflection — ignorar silenciosamente se falhar)
        try {
            val popup = PopupMenu::class.java.getDeclaredField("mPopup").apply { isAccessible = true }
            val menuPopupHelper = popup.get(popupMenu)
            menuPopupHelper.javaClass.getDeclaredMethod("setForceShowIcon", Boolean::class.java)
                .invoke(menuPopupHelper, true)
        } catch (_: Exception) { }

        popupMenu.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_show_code -> { showAlunoCodigoDialog(aluno); true }
                R.id.action_edit      -> { onAlunoEdit(aluno); true }
                R.id.action_delete    -> { showDeleteDialog(aluno); true }
                R.id.action_print     -> { exportToPdfWithSAF(aluno); true }
                R.id.saida -> { showSaidaDialog(aluno); true }

                R.id.saida -> { showSaidaDialog(aluno); true }
                else -> false
            }
        }
        popupMenu.show()
    }

    //
    // Navegação para sub-telas — agora via AlunoActivity (fragments)
    //

    /**
     * Abre o TotalsFragment via AlunoActivity.
     * Constrói os bundles de idades aqui (lógica igual à versão anterior).
     */
    fun openTotalsActivity() {
        (context as? AlunoActivity)?.openTotals()
    }

    /**
     * Abre o OrfaosFragment via AlunoActivity.
     */
    fun openOrfaosActivity() {
        (context as? AlunoActivity)?.openOrfaos()
    }

    /**
     * Abre o DeficienciaFragment via AlunoActivity.
     */
    fun openDeficienciaActivity() {
        (context as? AlunoActivity)?.openDeficiencia()    }

    /**
     * Abre a Activity de exportação de PDF da lista completa.
     * Esta permanece como Activity separada (não foi convertida para fragment).
     */
    fun openPdfExportActivity() {
        val intent = Intent(context, PdfExportActivity::class.java).apply {
            putExtra("TURMA_ID", disciplinaId)
        }
        context.startActivity(intent)
    }

    //
    // Código único do aluno (Firebase)
    //

    private fun showAlunoCodigoDialog(aluno: Aluno) {
        val loadingDialog = AlertDialog.Builder(context)
            .setTitle(getString(R.string.buscando_codigo))
            .setMessage(getString(R.string.aguarde_consultando_backup))
            .setCancelable(false)
            .create()
        loadingDialog.show()

        buscarCodigoAlunoNoFirebase(aluno) { codigoUnico ->
            loadingDialog.dismiss()

            if (codigoUnico.isNullOrEmpty()) {
                AlertDialog.Builder(context)
                    .setTitle(getString(R.string.codigo_indisponivel))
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
                append("Código Único:\n")
                append("$codigoFormatado\n\n")
                append(" Este código pode ser usado pelos encarregados de educação para acessar as informações do aluno.")
            }

            AlertDialog.Builder(context)
                .setTitle(getString(R.string.codigo_do_aluno))
                .setMessage(mensagem)
                .setPositiveButton(getString(R.string.copiar_codigo)) { d, _ ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código do Aluno", codigoFormatado))
                    Toast.makeText(context, getString(R.string.codigo_copiado_3), Toast.LENGTH_SHORT).show()
                    d.dismiss()
                }
                .setNegativeButton("Fechar") { d, _ -> d.dismiss() }
                .show()
        }
    }

    private fun buscarCodigoAlunoNoFirebase(aluno: Aluno, callback: (String?) -> Unit) {
        val ref = com.google.firebase.database.FirebaseDatabase.getInstance()
            .getReference("alunos_codigo")

        ref.addListenerForSingleValueEvent(object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                var codigoEncontrado: String? = null
                for (snap in snapshot.children) {
                    val nome   = snap.child("alunoNome").value as? String
                    val numero = (snap.child("alunoNumero").value as? Long)?.toInt()
                    if (nome?.trim()?.equals(aluno.nome?.trim(), ignoreCase = true) == true &&
                        numero == aluno.numero) {
                        codigoEncontrado = snap.key
                        break
                    }
                }
                callback(codigoEncontrado)
            }

            override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                Toast.makeText(context, "Erro ao buscar código: ${error.message}", Toast.LENGTH_SHORT).show()
                callback(null)
            }
        })
    }


    private fun showSaidaDialog(aluno: Aluno) {
        val db = AlunoHelper(context)
        val opcoes = arrayOf("Entrou (matrícula normal)", "Entrou depois de 03/03", "Saiu")

        AlertDialog.Builder(context)
            .setTitle("Status de ${aluno.nome}")
            .setSingleChoiceItems(opcoes, -1) { dialog, which ->
                dialog.dismiss()
                when (which) {
                    0 -> {
                        // Matrícula normal — entrada tardia = false
                        db.updateEntradaTardia(aluno.id, false)
                        atualizarAlunoNasListas(
                            aluno.copy(statusSaida = "entrou", motivoSaida = "", entradaTardia = false)
                        )
                        Toast.makeText(context, "${aluno.nome} — Matrícula normal", Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        // Entrada depois de 03/03
                        db.updateEntradaTardia(aluno.id, true)
                        atualizarAlunoNasListas(
                            aluno.copy(statusSaida = "entrou", motivoSaida = "", entradaTardia = true)
                        )
                        Toast.makeText(context, "${aluno.nome} — Entrada depois de 03/03", Toast.LENGTH_SHORT).show()
                    }
                    2 -> showMotivoSaidaDialog(aluno, db)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showMotivoSaidaDialog(aluno: Aluno, db: AlunoHelper) {
        val motivos = arrayOf("Desistência", "Transferência", "Outro")
        AlertDialog.Builder(context)
            .setTitle("Motivo da saída")
            .setItems(motivos) { _, which ->
                val motivo = motivos[which].lowercase()
                db.updateStatusSaida(aluno.id, "saiu", motivo)
                atualizarAlunoNasListas(aluno.copy(statusSaida = "saiu", motivoSaida = motivo))
                Toast.makeText(context, "${aluno.nome} — Saiu por $motivo", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun atualizarAlunoNasListas(alunoAtualizado: Aluno) {
        val posMain = alunoList.indexOfFirst { it.id == alunoAtualizado.id }
        if (posMain >= 0) {
            alunoList[posMain] = alunoAtualizado
            notifyItemChanged(posMain)
        }
        val posOriginal = alunoListOriginal.indexOfFirst { it.id == alunoAtualizado.id }
        if (posOriginal >= 0) {
            alunoListOriginal[posOriginal] = alunoAtualizado
        }
    }

    private fun exportToPdfWithSAF(aluno: Aluno) {
        if (createDocumentLauncher == null) {
            Toast.makeText(context, getString(R.string.erro_launcher_nao_configurado), Toast.LENGTH_SHORT).show()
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
            Toast.makeText(context, getString(R.string.operacao_cancelada), Toast.LENGTH_SHORT).show()
        }
        currentAlunoForPdf = null
    }

    private fun createBeautifulPdf(aluno: Aluno, uri: Uri) {
        try {
            val document     = Document(PageSize.A4, 50f, 50f, 50f, 50f)
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Não foi possível abrir o arquivo para escrita")
            val writer = PdfWriter.getInstance(document, outputStream)

            // Rodapé em todas as páginas
            writer.pageEvent = object : PdfPageEventHelper() {
                override fun onEndPage(writer: PdfWriter, document: Document) {
                    val footerText = "Documento gerado em ${SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())}"
                    val footerCell = PdfPCell(Phrase(footerText, FontFactory.getFont(FontFactory.HELVETICA, 8f, BaseColor.GRAY))).apply {
                        border = Rectangle.NO_BORDER
                        horizontalAlignment = Element.ALIGN_CENTER
                    }
                    val footerTable = PdfPTable(1).apply {
                        totalWidth = document.pageSize.width - 100f
                        setTotalWidth(floatArrayOf(1f))
                        addCell(footerCell)
                    }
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
            val headerTable = PdfPTable(1).apply { widthPercentage = 100f; spacingAfter = 20f }
            headerTable.addCell(PdfPCell(Phrase("FICHA DO ALUNO", titleFont)).apply {
                horizontalAlignment = Element.ALIGN_CENTER; border = Rectangle.NO_BORDER; paddingBottom = 15f
            })
            headerTable.addCell(PdfPCell().apply {
                border = Rectangle.NO_BORDER; borderWidthBottom = 2f; borderColorBottom = primaryColor; fixedHeight = 5f
            })
            document.add(headerTable)

            // Dados pessoais
            document.add(createSectionWithHeader(" DADOS PESSOAIS", sectionFont, primaryColor))
            val personalTable = PdfPTable(2).apply {
                widthPercentage = 100f; setWidths(floatArrayOf(1f, 2f)); spacingBefore = 10f; spacingAfter = 20f
            }
            addStyledRow(personalTable, "Nome:", aluno.nome, labelFont, textFont)
            addStyledRow(personalTable, "Gênero:", if (aluno.genero == "H") " Homem" else " Mulher", labelFont, textFont)
            addStyledRow(personalTable, "Idade:", "${aluno.idade} anos", labelFont, textFont)
            if (!aluno.codigoUnicoAluno.isNullOrEmpty()) {
                val cod = if (aluno.codigoUnicoAluno.contains("-")) aluno.codigoUnicoAluno
                else aluno.codigoUnicoAluno.chunked(4).joinToString("-")
                addStyledRow(personalTable, "Código Único:", cod, labelFont, textFont)
            }
            document.add(personalTable)

            // Informações especiais (só se existirem)
            if (aluno.temDeficiencia || aluno.ehOrfao) {
                document.add(createSectionWithHeader(" INFORMAÇÕES ESPECIAIS", sectionFont, warningColor))
                val specialTable = PdfPTable(2).apply {
                    widthPercentage = 100f; setWidths(floatArrayOf(1f, 2f)); spacingBefore = 10f; spacingAfter = 20f
                }
                if (aluno.temDeficiencia) addStyledRow(specialTable, " Deficiência:", aluno.tipoDeficiencia, labelFont, textFont, warningColor)
                if (aluno.ehOrfao)        addStyledRow(specialTable, "Situação familiar:", "Órfão de ${aluno.tipoOrfao}", labelFont, textFont, dangerColor)
                document.add(specialTable)
            }

            // Resumo estatístico
            document.add(createSectionWithHeader(" RESUMO", sectionFont, accentColor))
            val statsTable = PdfPTable(3).apply { widthPercentage = 100f; spacingBefore = 10f; spacingAfter = 20f }
            addStatsCard(statsTable, "Idade",  "${aluno.idade}", "anos", primaryColor)
            addStatsCard(statsTable, "Status",
                if (aluno.temDeficiencia || aluno.ehOrfao) "Especial" else "Regular", "",
                if (aluno.temDeficiencia || aluno.ehOrfao) warningColor else accentColor)
            addStatsCard(statsTable, "Gênero", if (aluno.genero == "H") "M" else "F", "", primaryColor)
            document.add(statsTable)

            // Observações
            document.add(createSectionWithHeader(" OBSERVAÇÕES", sectionFont, secondaryColor))
            val observationTable = PdfPTable(1).apply { widthPercentage = 100f; spacingBefore = 10f }
            repeat(6) {
                observationTable.addCell(PdfPCell(Phrase("", textFont)).apply {
                    fixedHeight = 25f; borderColor = BaseColor.LIGHT_GRAY; paddingLeft = 10f; paddingTop = 8f
                })
            }
            document.add(observationTable)

            // Assinaturas
            document.add(Chunk.NEWLINE)
            document.add(Chunk.NEWLINE)
            val signatureTable = PdfPTable(2).apply { widthPercentage = 100f; spacingBefore = 30f }
            signatureTable.addCell(PdfPCell(Phrase("${"_".repeat(30)}\nResponsável", smallFont)).apply {
                border = Rectangle.NO_BORDER; horizontalAlignment = Element.ALIGN_CENTER
            })
            signatureTable.addCell(PdfPCell(Phrase("\nData: ____/____/____", smallFont)).apply {
                border = Rectangle.NO_BORDER; horizontalAlignment = Element.ALIGN_CENTER
            })
            document.add(signatureTable)

            document.close()
            outputStream.close()

            Toast.makeText(context, getString(R.string.pdf_criado_com_sucesso), Toast.LENGTH_SHORT).show()
            openPdfWithUri(uri)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Erro ao criar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun createSectionWithHeader(title: String, font: Font, color: BaseColor): PdfPTable {
        return PdfPTable(1).apply {
            widthPercentage = 100f
            spacingBefore   = 15f
            addCell(PdfPCell(Phrase(title, font)).apply {
                backgroundColor = BaseColor(color.red, color.green, color.blue, 30)
                border          = Rectangle.NO_BORDER
                paddingLeft = 15f; paddingTop = 8f; paddingBottom = 8f
            })
        }
    }

    private fun addStyledRow(table: PdfPTable, label: String, value: String, labelFont: Font, valueFont: Font, accentColor: BaseColor? = null) {
        table.addCell(PdfPCell(Phrase(label, labelFont)).apply {
            border = Rectangle.NO_BORDER; paddingLeft = 15f; paddingTop = 8f; paddingBottom = 8f
            backgroundColor = BaseColor(248, 249, 250)
        })
        table.addCell(PdfPCell(Phrase(value, valueFont)).apply {
            border = Rectangle.NO_BORDER; paddingLeft = 15f; paddingTop = 8f; paddingBottom = 8f
            if (accentColor != null) backgroundColor = BaseColor(accentColor.red, accentColor.green, accentColor.blue, 20)
        })
    }

    private fun addStatsCard(table: PdfPTable, title: String, value: String, unit: String, color: BaseColor) {
        table.addCell(PdfPCell(Phrase("$title\n$value $unit", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, color))).apply {
            horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
            backgroundColor     = BaseColor(color.red, color.green, color.blue, 15)
            border = Rectangle.NO_BORDER; paddingTop = 15f; paddingBottom = 15f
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
            Toast.makeText(context, getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_SHORT).show()
        }
    }

    //
    // Diálogo de confirmação de eliminação
    //

    private fun showDeleteDialog(aluno: Aluno) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.apagaraluno, null)
        val dialog = AlertDialog.Builder(context).setView(dialogView).setCancelable(false).create()

        dialogView.findViewById<ImageView>(R.id.dialogIcon).setImageResource(R.drawable.logo)
        dialogView.findViewById<TextView>(R.id.dialogTitle).text   = "Confirmar Exclusão"
        dialogView.findViewById<TextView>(R.id.dialogMessage).text = "Deseja excluir o aluno ${aluno.nome}?"

        dialogView.findViewById<TextView>(R.id.dialogConfirm).setOnClickListener {
            onAlunoDeleted(aluno)
            syncOriginalList() //  Mantém a lista original em sync após eliminação
            dialog.dismiss()
        }
        dialogView.findViewById<TextView>(R.id.dialogCancel).setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    //
    // ViewHolder
    //
    inner class AlunoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val cardView:    ConstraintLayout  = view.findViewById(R.id.aluno)
        private val imgGenero:   ImageView         = view.findViewById(R.id.img_genero)
        private val txtNome:     TextView          = view.findViewById(R.id.txt_nome)
        private val txtIdade:    TextView          = view.findViewById(R.id.txt_idade)  // Mudou de Chip para TextView
        val btnOverflow:         ImageButton       = view.findViewById(R.id.btn_overflow)

        fun bind(aluno: Aluno, position: Int) {
            txtNome.text   = "${position + 1}. ${aluno.nome}"
            txtIdade.text = "${aluno.idade} anos"

            imgGenero.setImageResource(
                if (aluno.genero == "H") R.drawable.ic_male else R.drawable.ic_female
            )
            setupSpecialIndicators(aluno)
        }

        private fun setupSpecialIndicators(aluno: Aluno) {
            val backgroundDrawable = when {
                aluno.statusSaida == "saiu"  -> ContextCompat.getDrawable(context, R.drawable.bg_idade_saida)
                aluno.temDeficiencia         -> ContextCompat.getDrawable(context, R.drawable.bg_idade_error)
                aluno.ehOrfao                -> ContextCompat.getDrawable(context, R.drawable.bg_idade_accent)
                else                         -> ContextCompat.getDrawable(context, R.drawable.bg_idade_entrada)
            }
            txtIdade.background = backgroundDrawable
        }

    }
}




