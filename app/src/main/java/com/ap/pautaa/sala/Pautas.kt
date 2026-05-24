package com.ap.pautaa.sala
import com.ap.pautaa.configuracoes.BaseActivity
import kotlin.math.round


import android.util.Base64
import androidx.lifecycle.lifecycleScope
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.View
import android.net.Uri
import android.text.InputType
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import com.google.android.material.card.MaterialCardView


import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.ExameHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.main.TopProfessoresLoader
import com.ap.pautaa.repositorio.TodosProfessoresActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class Pautas : BaseActivity() {

    private lateinit var btnGerarPdf: LinearLayout
    private lateinit var   pautaexame1 :LinearLayout
    private lateinit var   pautaexam :LinearLayout
    private lateinit var embraco: LinearLayout
    private var progressDialog: android.app.ProgressDialog? = null
    private lateinit var firestore: FirebaseFirestore
    companion object {
        private const val TAG = "PautasActivity"
    }



// ==================== IMPORTS NECESSÁRIOS ====================

    // ==================== VARIÁVEIS GLOBAIS ====================
    private var preferenciasGerarPorJuri = false
    private var preferenciasAlunosPorJuri = 0
    private var preferenciasEdFisica = false // false = qualidades, true = notas
    private var preferenciasComportamento = false // false = não mostrar, true = mostrar
    private var preferenciasFaltou = true // true = a) e FALTOU, false = calcular e REPROVADO

    private lateinit var gerarBilhetinhoResultados: LinearLayout

    private lateinit var alunoHelper: AlunoHelper
    private lateinit var disciplinaHelper: DisciplinaHelper
    private lateinit var mtHelper: MTHelper
    private var turmaId: String = ""
    private var nomeTurma: String = ""
    private var classeNumer: String = ""
    private lateinit var escolaHelper: EscolaHelper
    private lateinit var containerTopProfessores: LinearLayout
    private lateinit var imgAvatar1: ImageView
    private lateinit var imgAvatar2: ImageView
    private lateinit var imgAvatar3: ImageView
    private lateinit var txtTotalProfessores: TextView

    private lateinit var topProfessoresLoader: TopProfessoresLoader



    private var nomeEscola: String = ""
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_pautas)


        alunoHelper = AlunoHelper(this)
        disciplinaHelper = DisciplinaHelper(this)
        mtHelper = MTHelper(this)

// 2. No onCreate, lê como String
        turmaId = intent.getStringExtra("SALA_ID")
            ?: intent.getStringExtra("TURMA_ID")
                    ?: ""

        nomeTurma = intent.getStringExtra("SALA_NOME")
            ?: intent.getStringExtra("TURMA_NOME")
                    ?: "Turma"

        classeNumer = intent.getStringExtra("TURMA_CLASSE") ?: ""
        btnGerarPdf = findViewById(R.id.btnGerarPdf)
        btnGerarPdf.setOnClickListener {
                A4Pdf()


        }
        escolaHelper = EscolaHelper(this)
        nomeEscola = escolaHelper.getNomeEscola() ?: "ESCOLA PRIMÁRIA COMPLETA"



        initViews()
        setupTopProfessores()


        // Inicializar Firestore
        firestore = FirebaseFirestore.getInstance()
    }


    private fun initViews() {
        containerTopProfessores = findViewById(R.id.container_top_professores)
        imgAvatar1 = findViewById(R.id.img_avatar_1)
        imgAvatar2 = findViewById(R.id.img_avatar_2)
        imgAvatar3 = findViewById(R.id.img_avatar_3)
        txtTotalProfessores = findViewById(R.id.txt_total_professores)

        // Ao clicar em qualquer parte do container, abre TodosProfessoresActivity
        containerTopProfessores.setOnClickListener {
            val intent = Intent(this, TodosProfessoresActivity::class.java)
            startActivity(intent)
        }
    }

    private fun setupTopProfessores() {
        topProfessoresLoader = TopProfessoresLoader(
            imgAvatar1,
            imgAvatar2,
            imgAvatar3,
            txtTotalProfessores
        )

        topProfessoresLoader.load()
    }
    private fun checkPermission(): Boolean {
        val result = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return result == PackageManager.PERMISSION_GRANTED
    }






    private fun drawableToImage(drawableId: Int): Image? {
        return try {
            val drawable: Drawable = ContextCompat.getDrawable(this, drawableId) ?: return null

            val bitmap = Bitmap.createBitmap(
                drawable.intrinsicWidth,
                drawable.intrinsicHeight,
                Bitmap.Config.ARGB_8888
            )

            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)

            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            val byteArray = stream.toByteArray()

            Image.getInstance(byteArray)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Função para arredondar notas (12.45 = 12, 12.65 = 13)
    private fun arredondarNota(nota: Float?): String {
        return if (nota == null) {
            ""
        } else {
            nota.roundToInt().toString()
        }
    }

    // Função para formatar notas dos trimestres (sem arredondamento)
    private fun formatarNotaTrimestre(nota: Float?): String {
        return if (nota == null) {
            ""
        } else {
            val df = DecimalFormat("#.#")
            df.format(nota)
        }
    }

    // Função para verificar se todas as notas trimestrais estão presentes
    private fun temTodasNotasTrimestre(mtData: MTData?): Boolean {
        return mtData != null && mtData.mt1 != null && mtData.mt2 != null && mtData.mt3 != null
    }

    // Função para calcular se o aluno deve ser aprovado
    private fun calcularResultado(mediaGeral: Float?, mapaMTAluno: Map<Long, MTData>): String {
        // Se não tem média geral, não pode ter resultado
        if (mediaGeral == null) return ""

        // Verificar se alguma disciplina não tem nota final
        val temDisciplinaSemNota = mapaMTAluno.values.any { mtData ->
            !temTodasNotasTrimestre(mtData) || mtData.mediaFinal == null
        }

        // Se alguma disciplina não tem todas as notas, é reprovado
        if (temDisciplinaSemNota) return "REPROVADO"

        // Se tem todas as notas, verificar a média
        return if (mediaGeral >= 10f) "APROVADO" else "REPROVADO"
    }



    // A3 do SAF
    private val A3 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { A3NoUri(it) }
    }
    //
    //
    //
    //
    //
    //
    //
    //
    //

    private fun A4Pdf() {
        val nomeArquivo = "MinhaPauta${nomeTurma.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        A3.launch(nomeArquivo)
    }


    // ============================================================
// Android - Kotlin
// Substitui todo o bloco A3NoUri() / geração local
// Dependências no build.gradle (app):
//   implementation 'com.google.firebase:firebase-functions-ktx'
// ============================================================



    // ── Substitui A3NoUri() ──────────────────────────────────────
    private fun A3NoUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                mostrarProgresso(true, getString(R.string.gerando_preview))

                val parametros = hashMapOf(
                    "turmaId"     to turmaId,
                    "nomeEscola"  to nomeEscola,
                    "classeNumer" to classeNumer,
                    "nomeTurma"   to nomeTurma
                )

                // ── Chama a Cloud Function ──────────────────────
                val resultado = Firebase.functions
                    .getHttpsCallable("gerarPautaPDF")
                    .call(parametros)
                    .await()

                @Suppress("UNCHECKED_CAST")
                val resultMap = resultado.getData() as? Map<String, Any>
                    ?: throw Exception("Resposta inválida da função")

                val base64Pdf = resultMap["pdf"] as? String
                    ?: throw Exception("PDF não encontrado na resposta")

                // ── Salva o PDF no URI escolhido pelo usuário ───
                val bytes = Base64.decode(base64Pdf, Base64.DEFAULT)

                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(bytes)
                    outputStream.flush()
                } ?: throw Exception("Não foi possível abrir o arquivo para escrita")

                mostrarProgresso(false)
                Toast.makeText(
                    this@Pautas,
                    getString(R.string.sucesso),
                    Toast.LENGTH_SHORT
                ).show()

            } catch (e: Exception) {
                mostrarProgresso(false)

                val mensagem = when {
                    e.message?.contains("not-found") == true ->
                        getString(R.string.nenhum_aluno_encontrado_para_esta_turma)
                    e.message?.contains("deadline-exceeded") == true ||
                            e.message?.contains("timeout") == true ->
                        "Tempo esgotado. Tente novamente."
                    e.message?.contains("unavailable") == true ->
                        "Sem conexão com o servidor. Verifique a internet."
                    else ->
                        "Erro ao gerar pauta: ${e.message}"
                }

                Toast.makeText(this@Pautas, mensagem, Toast.LENGTH_LONG).show()
            }
        }
    }

    // ── Indicador de progresso (adapte à sua UI) ─────────────────
    private fun mostrarProgresso(visivel: Boolean, mensagem: String = "") {
        // Exemplo com ProgressBar + TextView no layout
        // binding.progressBar.isVisible = visivel
        // binding.tvProgresso.isVisible = visivel && mensagem.isNotEmpty()
        // binding.tvProgresso.text = mensagem
        //
        // Ou use um AlertDialog de loading:
        if (visivel) {
            progressDialog = android.app.ProgressDialog(this).apply {
                setMessage(mensagem.ifEmpty { "Aguarde..." })
                setCancelable(false)
                show()
            }
        } else {
            progressDialog?.dismiss()
            progressDialog = null
        }

    }

    // Declare no topo da Activity:
// private var progressDialog: android.app.ProgressDialog? = nullz
    // Função auxiliar para determinar o resultado baseado na classe
    private fun determinarResultadoPorClasse(
        classe: String,
        mediaGeral: Float?,
        mapaMTAluno: Map<Long, MTData>
    ): String {
        val numeroClasse = classe.replace(Regex("[^0-9]"), "").toIntOrNull() ?: return ""

        return when (numeroClasse) {
            1, 2, 4, 5 -> {
                if (mediaGeral == null) {
                    ""
                } else if (mediaGeral >= 10f) {
                    "Progride"
                } else {
                    "Não Progride"
                }
            }

            3 -> {
                if (mediaGeral == null) {
                    ""
                } else if (mediaGeral >= 10f) {
                    "Transita"
                } else {
                    "Não Transita"
                }
            }

            7, 8 -> {
                if (mediaGeral == null) {
                    ""
                } else if (mediaGeral >= 10f) {
                    "Transita"
                } else {
                    "Não Transita"
                }
            }

            6, 9 -> {
                if (mediaGeral == null) {
                    ""
                } else if (mediaGeral >= 10f) {
                    "Aprovado"
                } else {
                    "Reprovado"
                }
            }

            10, 11 -> {
                if (mapaMTAluno.isEmpty()) {
                    return ""
                }

                var transitaCount = 0
                var naoTransitaCount = 0
                var totalDisciplinas = 0

                mapaMTAluno.forEach { (_, mtData) ->
                    if (temTodasNotasTrimestre(mtData)) {
                        totalDisciplinas++
                        if ((mtData.mediaFinal ?: 0f) >= 10f) {
                            transitaCount++
                        } else {
                            naoTransitaCount++
                        }
                    }
                }

                if (totalDisciplinas == 0) {
                    ""
                } else if (naoTransitaCount == 0) {
                    "Transita"
                } else {
                    "Não Transita"
                }
            }

            12 -> {
                if (mapaMTAluno.isEmpty()) {
                    return ""
                }

                var aprovadoCount = 0
                var reprovadoCount = 0
                var totalDisciplinas = 0

                mapaMTAluno.forEach { (_, mtData) ->
                    if (temTodasNotasTrimestre(mtData)) {
                        totalDisciplinas++
                        if (mtData.mediaFinal != null && mtData.mediaFinal!! >= 10f) {
                            aprovadoCount++
                        } else {
                            reprovadoCount++
                        }
                    }
                }

                if (totalDisciplinas == 0) {
                    ""
                } else if (reprovadoCount == 0) {
                    "Aprovado"
                } else {
                    "Reprovado"
                }
            }

            else -> ""
        }
    }














// ==================== FUNÇÕES AUXILIARES ====================

    // Função para formatar nome do aluno
    private fun formatarNomeAluno(nomeCompleto: String): String {
        val partesNome = nomeCompleto.trim().split("\\s+".toRegex())

        return when {
            partesNome.size <= 2 -> {
                nomeCompleto.uppercase()
            }
            partesNome.size == 3 -> {
                val primeiroNome = partesNome[0].uppercase()
                val inicialMeio = partesNome[1].first().uppercase()
                val ultimoNome = partesNome[2].uppercase()
                "$primeiroNome $inicialMeio. $ultimoNome"
            }
            else -> {
                val primeiroNome = partesNome.first().uppercase()
                val ultimoNome = partesNome.last().uppercase()
                val iniciaisMeio = partesNome.subList(1, partesNome.size - 1)
                    .joinToString(" ") { "${it.first().uppercase()}." }
                "$primeiroNome $iniciaisMeio $ultimoNome"
            }
        }
    }

    // Função para formatar nota
    private fun formatarNota(valor: Double?): String {
        return valor?.let {
            String.format(Locale.US, "%.1f", it)
        } ?: "---"
    }



    // Função auxiliar para adicionar células com cor de fundo
    private fun addCellProfessionalComCor(
        table: PdfPTable,
        texto: String,
        fonte: Font,
        rowspan: Int,
        colspan: Int,
        alinhamentoHorizontal: Int,
        corFundo: BaseColor
    ) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alinhamentoHorizontal
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(8f)
        cell.backgroundColor = corFundo
        cell.borderColor = BaseColor.BLACK
        cell.borderWidth = 1f
        table.addCell(cell)
    }



































    // Funções auxiliares para criar células da tabela
    private fun criarCelulaVazia(): PdfPCell {
        val celula = PdfPCell(Phrase(""))
        celula.horizontalAlignment = Element.ALIGN_CENTER
        celula.verticalAlignment = Element.ALIGN_MIDDLE
        celula.backgroundColor = BaseColor.LIGHT_GRAY
        return celula
    }

    private fun criarCelulaCabecalho(texto: String, fonte: Font): PdfPCell {
        val celula = PdfPCell(Phrase(texto, fonte))
        celula.horizontalAlignment = Element.ALIGN_CENTER
        celula.verticalAlignment = Element.ALIGN_MIDDLE
        celula.backgroundColor = BaseColor.LIGHT_GRAY
        return celula
    }

    private fun criarCelulaTexto(texto: String, fonte: Font): PdfPCell {
        val celula = PdfPCell(Phrase(texto, fonte))
        celula.horizontalAlignment = Element.ALIGN_CENTER
        celula.verticalAlignment = Element.ALIGN_MIDDLE
        return celula
    }

    private fun formatarNota(nota: Float?): String {
        return if (nota != null) {
            String.format("%.1f", nota)
        } else {
            "-"
        }
    }

    private fun calcularMediaGeral(alunoId: Long, disciplinas: List<Disciplinass>, mapaMT: Map<String, MTDatass>): Float? {
        val notasFinais = mutableListOf<Float>()

        disciplinas.forEach { disciplina ->
            val chave = "${alunoId}_${disciplina.id}"
            val mt = mapaMT[chave]
            mt?.mediaFinal?.let { notasFinais.add(it) }
        }

        return if (notasFinais.isNotEmpty()) {
            notasFinais.average().toFloat()
        } else {
            null
        }
    }

    // Data classes permanecem as mesmas
    data class Alunoss(
        val id: Long = 0,
        val nome: String = ""
    )

    data class Disciplinass(
        val id: Long = 0,
        val nome: String = ""
    )

    data class MTDatass(
        val alunoIdss: Long = 0,
        val disciplinaIdss: Long = 0,
        val mt1: Float? = null,
        val mt2: Float? = null,
        val mt3: Float? = null,
        val mediaFinal: Float? = null
    )

    // Data Classes
    data class FormatoPapel(
        val nome: String,
        val pageSize: Rectangle,
        val maxDisciplinas: Int,
        val margem: Float,
        val tamanhoFontes: TamanhoFontes
    )

    data class TamanhoFontes(
        val tituloGrande: Float,
        val tituloMedio: Float,
        val textoNormal: Float,
        val titulo: Float,
        val nomeManuscrito: Float,
        val notaManuscrita: Float,
        val pequena: Float,
        val larguraNome: Float,
        val larguraPorDisciplina: Float,
        val logoSize: Float
    )

    data class OpcoesFormato(
        val icone: Int,
        val titulo: String,
        val descricao: String,
        val formato: FormatoPapel
    )


    private fun mostrarModalFormatoPapel(callback: (FormatoPapel) -> Unit) {
        // Configurações dos formatos
        val formatoA4 = FormatoPapel(
            nome = "A4",
            pageSize = PageSize.A4.rotate(),
            maxDisciplinas = 4,
            margem = 15f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 14f,
                tituloMedio = 10f,
                textoNormal = 8f,
                titulo = 8f,
                nomeManuscrito = 9f,
                notaManuscrita = 8f,
                pequena = 6f,
                larguraNome = 15f,
                larguraPorDisciplina = 3f,
                logoSize = 80f
            )
        )

        val formatoA3 = FormatoPapel(
            nome = "A3",
            pageSize = PageSize.A3.rotate(),
            maxDisciplinas = 8,
            margem = 25f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 16f,
                tituloMedio = 12f,
                textoNormal = 10f,
                titulo = 10f,
                nomeManuscrito = 11f,
                notaManuscrita = 10f,
                pequena = 8f,
                larguraNome = 12f,
                larguraPorDisciplina = 2f,
                logoSize = 100f
            )
        )

        val formatoA2 = FormatoPapel(
            nome = "A2",
            pageSize = PageSize.A2.rotate(),
            maxDisciplinas = 12,
            margem = 35f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 18f,
                tituloMedio = 14f,
                textoNormal = 12f,
                titulo = 12f,
                nomeManuscrito = 13f,
                notaManuscrita = 12f,
                pequena = 10f,
                larguraNome = 10f,
                larguraPorDisciplina = 1.8f,
                logoSize = 120f
            )
        )

        val opcoesFormatos = listOf(
            OpcoesFormato(
                icone = R.drawable.ic_a4, // ou android.R.drawable.ic_menu_view
                titulo = "A4 - Compacto",
                descricao = "Formato menor, ideal para impressão doméstica (4 disciplinas)",
                formato = formatoA4
            ),
            OpcoesFormato(
                icone = R.drawable.ic_a4, // ou android.R.drawable.ic_menu_gallery
                titulo = "A3 - Padrão",
                descricao = "Formato recomendado, boa visualização (8 disciplinas)",
                formato = formatoA3
            ),
            OpcoesFormato(
                icone = R.drawable.ic_a4, // ou android.R.drawable.ic_menu_crop
                titulo = "A2 - Expandido",
                descricao = "Formato grande, máximo de disciplinas (12 disciplinas)",
                formato = formatoA2
            )
        )

        // Criar layout customizado
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_formato_papel, null)
        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.recyclerViewFormatos)

        // Configurar RecyclerView
        val adapter = FormatoAdapter(opcoesFormatos) { formatoSelecionado ->
            callback(formatoSelecionado.formato)
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // Criar e mostrar o dialog
        val dialog = AlertDialog.Builder(this, R.style.CustomDialogTheme) // estilo customizado opcional
            .setView(dialogView)
            .setCancelable(true)
            .create()

        // Configurar botão de fechar se existir no layout
        dialogView.findViewById<ImageButton>(R.id.btnFechar)?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()

        // Ajustar tamanho do dialog
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // Adapter para o RecyclerView
    private inner class FormatoAdapter(
        private val opcoes: List<OpcoesFormato>,
        private val onItemClick: (OpcoesFormato) -> Unit
    ) : RecyclerView.Adapter<FormatoAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val icone: ImageView = view.findViewById(R.id.ivIconeFormato)
            val titulo: TextView = view.findViewById(R.id.tvTituloFormato)
            val descricao: TextView = view.findViewById(R.id.tvDescricaoFormato)
            val cardView: MaterialCardView = view.findViewById(R.id.cardViewFormato)

            init {
                cardView.setOnClickListener {
                    val posicao = adapterPosition
                    if (posicao != RecyclerView.NO_POSITION) {
                        onItemClick(opcoes[posicao])
                        // Fechar dialog após seleção
                        (itemView.context as? BaseActivity)?.let { activity ->
                            activity.supportFragmentManager.fragments.lastOrNull()?.let { fragment ->
                                if (fragment is DialogFragment) {
                                    fragment.dismiss()
                                }
                            }
                        }
                    }
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_formato_papel, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val opcao = opcoes[position]
            holder.icone.setImageResource(opcao.icone)
            holder.titulo.text = opcao.titulo
            holder.descricao.text = opcao.descricao

            // Destacar A3 como recomendado
            if (opcao.formato.nome == "A3") {
                holder.cardView.strokeColor = ContextCompat.getColor(holder.itemView.context, R.color.color_primary)
                holder.cardView.strokeWidth = 4
            } else {
                holder.cardView.strokeColor = ContextCompat.getColor(holder.itemView.context, R.color.color_text_secondary)
                holder.cardView.strokeWidth = 1
            }
        }

        override fun getItemCount() = opcoes.size
    }


    // Função helper para formato padrão
    private fun getFormatoPadraoA3(): FormatoPapel {
        return FormatoPapel(
            nome = "A3",
            pageSize = PageSize.A3.rotate(),
            maxDisciplinas = 8,
            margem = 25f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 16f,
                tituloMedio = 12f,
                textoNormal = 10f,
                titulo = 10f,
                nomeManuscrito = 11f,
                notaManuscrita = 10f,
                pequena = 8f,
                larguraNome = 12f,
                larguraPorDisciplina = 2f,
                logoSize = 100f
            )
        )
    }
    // Função auxiliar para células do bilhetinho
    private fun addCellBilhete(table: PdfPTable, content: String, font: Font, alignment: Int, isHeader: Boolean) {
        val cell = PdfPCell(Phrase(content, font))
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(3f)
        cell.borderWidth = 0.5f
        cell.borderColor = BaseColor(200, 200, 200)
        cell.backgroundColor = if (isHeader) BaseColor(230, 230, 230) else BaseColor.WHITE
        table.addCell(cell)
    }


    // Função auxiliar para células profissionais
    private fun addCellProfessional(table: PdfPTable, content: String, font: Font, rowspan: Int, colspan: Int, alignment: Int) {
        val cell = PdfPCell(Phrase(content, font))
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(5f)
        cell.borderWidth = 1f
        cell.borderColor = BaseColor.BLACK

        // Aplicar cor de fundo alternada para cabeçalhos
        if (rowspan > 1) {
            cell.backgroundColor = BaseColor(240, 240, 240)
        }

        table.addCell(cell)
    }


    private fun addCell(
        table: PdfPTable,
        text: String,
        font: Font,
        rowspan: Int,
        colspan: Int,
        alignment: Int
    ) {
        val cell = PdfPCell(Phrase(text, font))
        cell.rowspan = rowspan
        cell.colspan = colspan

        cell.backgroundColor = BaseColor.WHITE
        cell.borderColor = BaseColor.BLACK
        cell.borderWidth = 1.5f

        if (rowspan > 1) {
            cell.borderWidth = 2f
        }

        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(6f)
        table.addCell(cell)
    }


}

