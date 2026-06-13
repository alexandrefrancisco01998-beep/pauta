package com.ap.pautaa.presenca

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.DatePickerDialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.AppCompatButton
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.R
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.*

class B : BaseActivity() {

    private lateinit var rvAlunos: RecyclerView
    private lateinit var tvTurmaNome: TextView
    private lateinit var tvDataAtual: TextView
    private lateinit var btnIniciarChamada: AppCompatButton
    private lateinit var fabGerarPdf: ExtendedFloatingActionButton

    private lateinit var alunoHelper: AlunoHelper
    private lateinit var presencaHelper: PresencaHelper

    private var turmaId: Long = -1
    private var turmaNome: String = ""

    private var diaSelecionado: Calendar? = null
    private var dataInicioSelecionada: Calendar? = null
    private var dataFimSelecionada: Calendar? = null

    //  Collator — ignora maiúsculas/minúsculas e acentos
    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply {
        strength = Collator.PRIMARY
    }

    private fun ordenarAlunos(lista: List<Aluno>): List<Aluno> {
        return lista.sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
    }

    private val criarPdfLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { gerarPdfPresenca(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_b)

        turmaId   = intent.getLongExtra("TURMA_ID", -1)
        turmaNome = intent.getStringExtra("TURMA_NOME") ?: "Turma"

        initViews()
        initHelpers()
        setupRecyclerView()

        diaSelecionado = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        atualizarDataAtual()
        loadData()
    }

    private fun initViews() {
        rvAlunos         = findViewById(R.id.rvAlunos)
        tvTurmaNome      = findViewById(R.id.tvTurmaNome)
        tvDataAtual      = findViewById(R.id.tvDataAtual)
        btnIniciarChamada = findViewById(R.id.btnIniciarChamada)
        fabGerarPdf      = findViewById(R.id.fabGerarPdf)

        tvTurmaNome.text = turmaNome
        atualizarDataAtual()

        btnIniciarChamada.setOnClickListener { mostrarDialogoOpcoesChamada() }
        fabGerarPdf.setOnClickListener       { mostrarDialogoSelecaoPeriodoPdf() }
    }

    private fun initHelpers() {
        alunoHelper    = AlunoHelper(this)
        presencaHelper = PresencaHelper(this)
    }

    private fun setupRecyclerView() {
        rvAlunos.layoutManager = LinearLayoutManager(this)
    }

    private fun atualizarDataAtual() {
        val dateFormat = SimpleDateFormat("dd/MM/yyyy - EEEE", Locale("pt", "BR"))
        val data = diaSelecionado?.time ?: Date()
        tvDataAtual.text = dateFormat.format(data)
    }

    private fun loadData() {
        val alunos = ordenarAlunos(alunoHelper.getAlunosByTurma(turmaId))

        if (alunos.isEmpty()) {
            Toast.makeText(this, getString(R.string.nenhum_aluno_encontrado_nesta_turma), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        rvAlunos.adapter = PresencaAdapter(alunos)
    }

    private fun mostrarDialogoOpcoesChamada() {
        val opcoes = arrayOf("Chamada de Hoje", "Outro Dia")
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.iniciar_chamada))
            .setItems(opcoes) { _, which ->
                when (which) {
                    0 -> fazerChamadaHoje()
                    1 -> mostrarDialogoSelecaoDiaChamada()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun fazerChamadaHoje() {
        diaSelecionado = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        atualizarDataAtual()
        loadData()
    }

    private fun mostrarDialogoSelecaoDiaChamada() {
        val calendario = diaSelecionado ?: Calendar.getInstance()
        DatePickerDialog(this, { _, ano, mes, dia ->
            diaSelecionado = Calendar.getInstance().apply {
                set(ano, mes, dia, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            atualizarDataAtual()
            loadData()
        }, calendario.get(Calendar.YEAR), calendario.get(Calendar.MONTH), calendario.get(Calendar.DAY_OF_MONTH))
            .show()
    }

    private fun mostrarDialogoSelecaoPeriodoPdf() {
        val calendario = Calendar.getInstance()

        DatePickerDialog(this, { _, ano1, mes1, dia1 ->
            dataInicioSelecionada = Calendar.getInstance().apply {
                set(ano1, mes1, dia1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }

            DatePickerDialog(this, { _, ano2, mes2, dia2 ->
                dataFimSelecionada = Calendar.getInstance().apply {
                    set(ano2, mes2, dia2, 23, 59, 59)
                    set(Calendar.MILLISECOND, 999)
                }

                if (dataFimSelecionada!!.before(dataInicioSelecionada)) {
                    Toast.makeText(this, getString(R.string.data_final_nao_pode_ser_anterior_a_inicial), Toast.LENGTH_SHORT).show()
                    dataInicioSelecionada = null
                    dataFimSelecionada    = null
                    return@DatePickerDialog
                }

                val diffMillis = dataFimSelecionada!!.timeInMillis - dataInicioSelecionada!!.timeInMillis
                val diffDias   = (diffMillis / (1000 * 60 * 60 * 24)).toInt() + 1

                if (diffDias > 31) {
                    Toast.makeText(this, "Período não pode exceder 31 dias! ($diffDias dias selecionados)", Toast.LENGTH_LONG).show()
                    dataInicioSelecionada = null
                    dataFimSelecionada    = null
                } else {
                    solicitarLocalSalvamentoPdf()
                }
            }, calendario.get(Calendar.YEAR), calendario.get(Calendar.MONTH), calendario.get(Calendar.DAY_OF_MONTH))
                .show()

        }, calendario.get(Calendar.YEAR), calendario.get(Calendar.MONTH), calendario.get(Calendar.DAY_OF_MONTH))
            .show()
    }

    private fun solicitarLocalSalvamentoPdf() {
        val sdf        = SimpleDateFormat("dd-MM-yyyy", Locale("pt", "BR"))
        val dataInicio = sdf.format(dataInicioSelecionada!!.time)
        val dataFim    = sdf.format(dataFimSelecionada!!.time)
        val nomeArquivo = "Presenca_${turmaNome.replace(" ", "")}_${dataInicio}_a_${dataFim}.pdf"
        criarPdfLauncher.launch(nomeArquivo)
    }

    private fun gerarPdfPresenca(uri: android.net.Uri) {
        try {
            val alunos = ordenarAlunos(alunoHelper.getAlunosByTurma(turmaId))

            val listaDias = mutableListOf<Calendar>()
            val diaAtual  = Calendar.getInstance()
            diaAtual.timeInMillis = dataInicioSelecionada!!.timeInMillis
            while (diaAtual.timeInMillis <= dataFimSelecionada!!.timeInMillis) {
                listaDias.add(diaAtual.clone() as Calendar)
                diaAtual.add(Calendar.DAY_OF_MONTH, 1)
            }

            val sdf          = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
            val sdfDiaSemana = SimpleDateFormat("EEE", Locale("pt", "BR"))
            val dataInicio   = sdf.format(dataInicioSelecionada!!.time)
            val dataFim      = sdf.format(dataFimSelecionada!!.time)

            val outputStream = contentResolver.openOutputStream(uri) ?: run {
                Toast.makeText(this, getString(R.string.erro_ao_abrir_local_de_salvamento), Toast.LENGTH_SHORT).show()
                return
            }

            val documento = Document(PageSize.A4.rotate(), 20f, 20f, 30f, 20f)
            PdfWriter.getInstance(documento, outputStream)
            documento.open()

            val corPrimaria       = BaseColor(66, 133, 244)
            val corTexto          = BaseColor(60, 64, 67)
            val corBordaCabecalho = BaseColor(180, 180, 180)
            val corCabecalho      = BaseColor(242, 242, 242)
            val corVermelhaFalta  = BaseColor(255, 230, 230)
            val corFundoBranco    = BaseColor.WHITE
            val corBordaLeve      = BaseColor(218, 220, 224)

            val fonteTitulo    = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD,   corPrimaria)
            val fonteSubtitulo = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, corTexto)
            val fonteCabecalho = Font(Font.FontFamily.HELVETICA, 7f,  Font.BOLD,   corTexto)
            val fonteTexto     = Font(Font.FontFamily.HELVETICA, 7f,  Font.NORMAL, corTexto)

            val numColunas = 2 + 1 + listaDias.size + 3
            val tabela     = PdfPTable(numColunas)
            tabela.widthPercentage = 100f

            val larguras = FloatArray(numColunas)
            larguras[0] = 0.5f
            larguras[1] = 3f
            larguras[2] = 0.05f
            for (i in 3 until 3 + listaDias.size) larguras[i] = 0.6f
            larguras[numColunas - 3] = 0.8f
            larguras[numColunas - 2] = 0.8f
            larguras[numColunas - 1] = 0.8f
            tabela.setWidths(larguras)

            // Título
            PdfPCell(Phrase("Relatório de Presença", fonteTitulo)).apply {
                colspan = numColunas; backgroundColor = corFundoBranco
                horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                setPadding(12f); border = Rectangle.BOX; borderColor = corBordaLeve; borderWidth = 1f
                tabela.addCell(this)
            }

            // Subtítulo
            PdfPCell(Phrase("$turmaNome\nPeríodo: $dataInicio a $dataFim", fonteSubtitulo)).apply {
                colspan = numColunas; backgroundColor = corFundoBranco
                horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                setPadding(10f); border = Rectangle.BOX; borderColor = corBordaLeve; borderWidth = 1f
                tabela.addCell(this)
            }

            fun cabCell(texto: String, rowspan: Int = 1, corFundo: BaseColor = corCabecalho): PdfPCell =
                PdfPCell(Phrase(texto, fonteCabecalho)).apply {
                    backgroundColor = corFundo
                    horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                    setPadding(6f); border = Rectangle.BOX; borderColor = corBordaCabecalho; borderWidth = 1f
                    this.rowspan = rowspan
                }

            tabela.addCell(cabCell("Nº", rowspan = 2))
            tabela.addCell(cabCell("Nome do Aluno", rowspan = 2))
            PdfPCell(Phrase("")).apply {
                backgroundColor = corFundoBranco; border = Rectangle.NO_BORDER; rowspan = 2
                tabela.addCell(this)
            }

            listaDias.forEach { dia ->
                val ehFDS = dia.get(Calendar.DAY_OF_WEEK).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
                val letra = sdfDiaSemana.format(dia.time).substring(0, 1).uppercase()
                tabela.addCell(cabCell(letra, corFundo = if (ehFDS) corVermelhaFalta else corCabecalho))
            }

            tabela.addCell(cabCell("Total P", rowspan = 2))
            tabela.addCell(cabCell("Total F", rowspan = 2))
            tabela.addCell(cabCell("%", rowspan = 2))

            listaDias.forEach { dia ->
                val ehFDS = dia.get(Calendar.DAY_OF_WEEK).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
                tabela.addCell(cabCell(dia.get(Calendar.DAY_OF_MONTH).toString(), corFundo = if (ehFDS) corVermelhaFalta else corCabecalho))
            }

            // Dados dos alunos — número é a posição alfabética (index + 1)
            alunos.forEachIndexed { index, aluno ->
                val corLinha = if (index % 2 == 0) corFundoBranco else BaseColor(250, 250, 250)

                adicionarCelulaTexto(tabela, (index + 1).toString(), fonteTexto, corLinha, Element.ALIGN_CENTER, corBordaLeve)
                adicionarCelulaTexto(tabela, aluno.nome, fonteTexto, corLinha, Element.ALIGN_LEFT, corBordaLeve)

                PdfPCell(Phrase("")).apply {
                    backgroundColor = corFundoBranco; border = Rectangle.NO_BORDER
                    tabela.addCell(this)
                }

                var totalPresencas = 0
                var totalFaltas    = 0

                listaDias.forEach { dia ->
                    val estado = presencaHelper.getPresencaDia(aluno.id, turmaId, dia.timeInMillis)
                    val ehFDS  = dia.get(Calendar.DAY_OF_WEEK).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
                    val (texto, corCelula) = when {
                        estado == null -> "" to if (ehFDS) corVermelhaFalta else corLinha
                        estado        -> { totalPresencas++; "P" to if (ehFDS) corVermelhaFalta else corLinha }
                        else          -> { totalFaltas++;    "F" to corVermelhaFalta }
                    }
                    adicionarCelulaTexto(tabela, texto, fonteTexto, corCelula, Element.ALIGN_CENTER, corBordaLeve)
                }

                adicionarCelulaTexto(tabela, totalPresencas.toString(), fonteTexto, corLinha, Element.ALIGN_CENTER, corBordaLeve)
                adicionarCelulaTexto(tabela, totalFaltas.toString(),    fonteTexto, corLinha, Element.ALIGN_CENTER, corBordaLeve)
                val total = totalPresencas + totalFaltas
                val taxa  = if (total > 0) (totalPresencas * 100f / total) else 0f
                adicionarCelulaTexto(tabela, String.format("%.0f%%", taxa), fonteTexto, corLinha, Element.ALIGN_CENTER, corBordaLeve)
            }

            documento.add(tabela)
            documento.add(Paragraph("\n"))

            Paragraph(
                "Legenda: P = Presente  |  F = Falta (vermelho)  |  Célula vazia = Não marcado  |  Vermelho = Fim de semana / Falta",
                Font(Font.FontFamily.HELVETICA, 7f, Font.NORMAL, BaseColor.GRAY)
            ).apply { alignment = Element.ALIGN_LEFT; documento.add(this) }

            Paragraph(
                "Documento gerado em ${SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())}",
                Font(Font.FontFamily.HELVETICA, 7f, Font.ITALIC, BaseColor.GRAY)
            ).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 10f; documento.add(this) }

            documento.close()
            outputStream.close()
            Toast.makeText(this, getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun adicionarCelulaTexto(
        tabela: PdfPTable,
        texto: String,
        fonte: Font,
        corFundo: BaseColor = BaseColor.WHITE,
        alinhamento: Int = Element.ALIGN_LEFT,
        corBorda: BaseColor = BaseColor(200, 200, 200)
    ) {
        PdfPCell(Phrase(texto, fonte)).apply {
            backgroundColor = corFundo
            horizontalAlignment = alinhamento; verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(4f); border = Rectangle.BOX; borderColor = corBorda; borderWidth = 0.5f
            tabela.addCell(this)
        }
    }

    // ===== ADAPTER =====
    inner class PresencaAdapter(
        private val alunos: List<Aluno>
    ) : RecyclerView.Adapter<PresencaAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNumero: TextView       = view.findViewById(R.id.tvNumero)
            val tvNomeAluno: TextView    = view.findViewById(R.id.tvNomeAluno)
            val tvEstatisticas: TextView = view.findViewById(R.id.tvEstatisticas)
            val btnPresenca: TextView    = view.findViewById(R.id.btnPresenca)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_presenca_aluno, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val aluno = alunos[position]

            // Número é a posição alfabética (index + 1)
            holder.tvNumero.text    = (position + 1).toString()
            holder.tvNomeAluno.text = aluno.nome

            val (totalPresente, totalFalta) = presencaHelper.getTotalPresencaPorAluno(aluno.id)
            holder.tvEstatisticas.text = "P: $totalPresente  F: $totalFalta"

            var estadoDia = presencaHelper.getPresencaDia(aluno.id, turmaId, diaSelecionado!!.timeInMillis)
            atualizarBotao(holder.btnPresenca, estadoDia)

            holder.btnPresenca.setOnClickListener {
                val novoEstado = when (estadoDia) {
                    null  -> true
                    true  -> false
                    false -> true
                }

                presencaHelper.marcarPresenca(aluno.id, turmaId, diaSelecionado!!.timeInMillis, novoEstado)
                estadoDia = novoEstado
                atualizarBotao(holder.btnPresenca, novoEstado)

                val (novoPresente, novoFalta) = presencaHelper.getTotalPresencaPorAluno(aluno.id)
                holder.tvEstatisticas.text = "P: $novoPresente  F: $novoFalta"
            }
        }

        private fun atualizarBotao(button: TextView, presente: Boolean?) {
            when (presente) {
                null -> {
                    button.text = "Marcar"
                    button.setTextColor(Color.parseColor("#9E9E9E"))
                }
                true -> {
                    button.text = "Presente"
                    button.setTextColor(Color.parseColor("#81C784"))
                }
                false -> {
                    button.text = "Faltou"
                    button.setTextColor(Color.parseColor("#E57373"))
                }
            }
        }

        override fun getItemCount() = alunos.size
    }
}



