package com.ap.pautaa.foto

import com.ap.pautaa.extensions.logScreenView
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.R
import com.ap.pautaa.payment.ui.PaymentActivity
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

class DialogImportarFoto : BottomSheetDialogFragment() {

    //  Interface
    interface ImportListener {
        fun onNomesImportados(nomes: List<String>)
        fun onNomesComGeneroImportados(nomes: List<Pair<String, String>>) {}
    }

    //  Estado
    private var importListener: ImportListener? = null
    private var disciplinaId: Long = 0
    private var fotoUri: Uri? = null
    private val nomesDetectados = mutableListOf<Triple<String, String, CheckBox>>()
    private lateinit var layoutCabecalhoNomes: LinearLayout
    private lateinit var dividerCabecalho: View

    var abrirCameraDirectamente  = false
    var abrirGaleriaDirectamente = false

    //  Views
    private lateinit var btnTirarFoto:   LinearLayout
    private lateinit var btnGaleria:     LinearLayout
    private lateinit var btnMetodoLocal: LinearLayout
    private lateinit var btnMetodoIA:    LinearLayout
    private lateinit var btnImportar:    MaterialButton
    private lateinit var containerNomes: LinearLayout
    private lateinit var progressBar:    ProgressBar
    private lateinit var txtStatus:      TextView
    private lateinit var layoutMetodos:  LinearLayout
    private lateinit var txtTitulo:      TextView
    private lateinit var txtSubtitulo:   TextView

    //  Textos por fase
    private object Fase {
        const val ANTECIPACAO_TITULO    = "Reconhecimento inteligente"
        const val ANTECIPACAO_SUBTITULO = "Extrai a identidade da tua turma a partir de uma foto"

        const val ACAO_TITULO    = "A Foto que escolheu"
        const val ACAO_SUBTITULO = "Seleciona o motor de extracção mais adequado"

        const val IA_TITULO    = "Inteligência ativada…"
        const val IA_SUBTITULO = "A processar os padrões da imagem"

        val IA_ESTADOS = listOf(
            "Enviando imagem para análise…",
            "Reconhecendo padrões manuscritos…",
            "Inferindo identidades linguísticas…",
            "Identificando género dos nomes…",
            "Consolidando resultados…"
        )

        fun recompensaTitulo(total: Int): String = when {
            total == 1  -> " 1 identidade reconhecida"
            total <= 5  -> " $total identidades reconhecidas"
            total <= 15 -> " $total nomes prontos para integrar"
            else        -> " $total alunos identificados"
        }

        fun recompensaSubtitulo(total: Int): String = when {
            total == 1  -> "Confirma e adiciona à tua turma"
            total <= 5  -> "Revê a lista e seleciona quem integrar"
            total <= 15 -> "Lista completa — seleciona e integra"
            else        -> "Turma completa detetada — revê antes de confirmar"
        }

        const val BTN_CONSOLIDAR = "Integrar à Turma"

        const val ERRO_TITULO    = "Reconhecimento inteligente"
        const val ERRO_SUBTITULO = "Extrai a identidade da tua turma a partir de uma foto"
        const val ERRO_AGENTE    = "O nosso agente está sobrecarregado. Tenta novamente em instantes."
        const val ERRO_LIMITE    = "Atingiste o limite de 2 análises por dia. Volta amanhã."
        const val ERRO_INTERNET  = "Esta funcionalidade requer ligação à internet."
        const val ERRO_VAZIO     = "Nenhuma identidade detetada. Verifica a qualidade da foto."
    }

    //  Companion
    companion object {
        private const val ARG_DISCIPLINA_ID = "disciplina_id"

        fun newInstance(disciplinaId: Long, listener: ImportListener): DialogImportarFoto {
            return DialogImportarFoto().apply {
                arguments = Bundle().apply { putLong(ARG_DISCIPLINA_ID, disciplinaId) }
                this.importListener = listener
            }
        }
    }

    //  Firebase Functions
    // O OCR (Gemini) e a identificação de género (Groq) correm agora no
    // backend, dentro da Cloud Function "extrairNomesFoto". As API keys
    // já não existem no cliente, e o acesso é limitado a utilizadores PRO
    // e ao limite diário, ambos validados no servidor.
    private val functions by lazy { FirebaseFunctions.getInstance("us-central1") }

    private val handler = Handler(Looper.getMainLooper())
    private var estadoRunnable: Runnable? = null

    //  Launchers
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) verificarProEProcessar()
        else resetarParaInicio()
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            fotoUri = uri
            verificarProEProcessar()
        } else {
            resetarParaInicio()
        }
    }

    //  Ciclo de vida
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disciplinaId = arguments?.getLong(ARG_DISCIPLINA_ID) ?: 0
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.dialog_importar_foto, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeViews(view)
        setupListeners()

        when {
            abrirCameraDirectamente  -> abrirCamera()
            abrirGaleriaDirectamente -> galleryLauncher.launch("image/*")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pararCicloEstados()
    }

    override fun onDetach() {
        super.onDetach()
        importListener = null
    }

    //  Inicialização
    private fun initializeViews(view: View) {
        btnTirarFoto         = view.findViewById(R.id.btn_tirar_foto)
        btnGaleria           = view.findViewById(R.id.btn_galeria)
        btnMetodoLocal       = view.findViewById(R.id.btn_metodo_local)
        btnMetodoIA          = view.findViewById(R.id.btn_metodo_ia)
        btnImportar          = view.findViewById(R.id.btn_importar_nomes)
        containerNomes       = view.findViewById(R.id.container_nomes_detectados)
        progressBar          = view.findViewById(R.id.progress_ocr)
        txtStatus            = view.findViewById(R.id.txt_status_ocr)
        layoutMetodos        = view.findViewById(R.id.layout_metodos)
        layoutCabecalhoNomes = view.findViewById(R.id.layout_cabecalho_nomes)
        dividerCabecalho     = view.findViewById(R.id.divider_cabecalho)
        txtTitulo            = view.findViewById(R.id.txt_titulo_fase)
        txtSubtitulo         = view.findViewById(R.id.txt_subtitulo_fase)

        ocultarTudoExceptoBotoesFonte()
        definirLegendaFase(Fase.ANTECIPACAO_TITULO, Fase.ANTECIPACAO_SUBTITULO)
    }

    private fun setupListeners() {
        btnTirarFoto.setOnClickListener { abrirCamera() }
        btnGaleria.setOnClickListener   { galleryLauncher.launch("image/*") }

        btnMetodoLocal.setOnClickListener {
            Toast.makeText(requireContext(), getString(R.string.usa_o_botao_ao_lado), Toast.LENGTH_LONG).show()
        }

        btnMetodoIA.setOnClickListener {
            if (!temInternet()) {
                mostrarErroFinal(Fase.ERRO_INTERNET)
                return@setOnClickListener
            }
            verificarProEProcessar()
        }

        btnImportar.setOnClickListener {
            val selecionados = nomesDetectados
                .filter { it.third.isChecked }
                .map    { Pair(it.first, it.second) }
                .filter { it.first.isNotBlank() }

            if (selecionados.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.seleciona_pelo_menos_uma_identidade), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            executarImportacao(selecionados)
        }
    }

    //  Verificação PRO (antes de gastar OCR)
    private fun verificarProEProcessar() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            dismiss()
            startActivity(android.content.Intent(requireContext(), com.ap.pautaa.Main::class.java))
            return
        }

        val uri = fotoUri
        if (uri == null) {
            resetarParaInicio()
            return
        }

        layoutMetodos.visibility = View.GONE

        ProStatusChecker.isPro(user.uid) { isPro ->
            if (!isAdded) return@isPro
            if (isPro) {
                processarComGemini(uri)
            } else {
                resetarParaInicio()
                mostrarDialogoPro()
            }
        }
    }

    //  Diálogo PRO
    private fun mostrarDialogoPro() {
        val view = layoutInflater.inflate(R.layout.dialog_pro, null)
        val btnUpgrade = view.findViewById<AppCompatButton>(R.id.btnUpgrade)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .create()

        btnUpgrade.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), PaymentActivity::class.java))
            dialog.dismiss()
        }

        dialog.show()
    }
    //  Executa a importação efectiva
    private fun executarImportacao(selecionados: List<Pair<String, String>>) {
        importListener?.onNomesComGeneroImportados(selecionados)
        importListener?.onNomesImportados(selecionados.map { it.first })
        dismiss()
    }

    //  Processamento principal (via Cloud Function)
    private fun processarComGemini(uri: Uri) {
        ocultarTudoExceptoProgresso()
        definirLegendaFase(Fase.IA_TITULO, Fase.IA_SUBTITULO)
        iniciarCicloEstados(Fase.IA_ESTADOS)

        lifecycleScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) { uriParaBase64(requireContext(), uri) }
                val nomesComGenero = withContext(Dispatchers.IO) { chamarExtrairNomesFoto(base64) }

                if (nomesComGenero.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        pararCicloEstados()
                        progressBar.visibility = View.GONE
                        mostrarErroFinal(Fase.ERRO_VAZIO)
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    pararCicloEstados()
                    progressBar.visibility = View.GONE
                    txtStatus.text         = ""
                    exibirRecompensa(nomesComGenero)
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    pararCicloEstados()
                    mostrarErroFinal(traduzirErro(e))
                }
            }
        }
    }

    //  Chama a Cloud Function que faz OCR + identificação de género
    private suspend fun chamarExtrairNomesFoto(base64Image: String): List<Pair<String, String>> {
        val data = hashMapOf("base64Image" to base64Image)

        val result = functions.getHttpsCallable("extrairNomesFoto")
            .call(data)
            .await()

        @Suppress("UNCHECKED_CAST")
        val response = result.getData() as? Map<String, Any?>
            ?: throw Exception("Resposta vazia")

        @Suppress("UNCHECKED_CAST")
        val nomes = response["nomes"] as? List<Map<String, Any?>> ?: emptyList()

        return nomes.map { item ->
            val nome   = item["nome"] as? String ?: ""
            val genero = item["genero"] as? String ?: ""
            Pair(nome, genero)
        }
    }

    //  Traduz erros (agora vindos da Cloud Function)
    private fun traduzirErro(e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> {
                    // A sessão local dizia PRO mas o backend recusou —
                    // reabre o convite de upgrade em vez de um erro genérico.
                    mostrarDialogoPro()
                    Fase.ERRO_TITULO
                }
                FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED -> Fase.ERRO_LIMITE
                FirebaseFunctionsException.Code.UNAUTHENTICATED    -> Fase.ERRO_AGENTE
                FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
                FirebaseFunctionsException.Code.UNAVAILABLE        ->
                    "Sem resposta do servidor. Verifica a tua ligação e tenta novamente."
                else -> Fase.ERRO_AGENTE
            }
        }

        val msg = e.message ?: ""
        return when {
            msg.contains("timeout") || msg.contains("SocketTimeout") ||
                    msg.contains("connect") ->
                "Sem resposta do servidor. Verifica a tua ligação e tenta novamente."
            else -> Fase.ERRO_AGENTE
        }
    }

    //  Mostra erro final
    private fun mostrarErroFinal(mensagem: String) {
        pararCicloEstados()
        progressBar.visibility          = View.GONE
        layoutMetodos.visibility        = View.GONE
        btnImportar.visibility          = View.GONE
        layoutCabecalhoNomes.visibility = View.GONE
        dividerCabecalho.visibility     = View.GONE
        containerNomes.removeAllViews()
        nomesDetectados.clear()

        definirLegendaFase(Fase.ERRO_TITULO, Fase.ERRO_SUBTITULO)
        txtStatus.text = mensagem

        btnTirarFoto.visibility = View.VISIBLE
        btnGaleria.visibility   = View.VISIBLE
    }

    //  Recompensa
    private fun exibirRecompensa(nomes: List<Pair<String, String>>) {
        ocultarTudoExceptoNomes()
        definirLegendaFase(
            titulo    = Fase.recompensaTitulo(nomes.size),
            subtitulo = Fase.recompensaSubtitulo(nomes.size)
        )
        txtStatus.text = ""
        exibirNomes(nomes)
        btnImportar.visibility = View.VISIBLE
    }

    //  Helpers de estado de UI
    private fun ocultarTudoExceptoBotoesFonte() {
        progressBar.visibility          = View.GONE
        layoutMetodos.visibility        = View.GONE
        btnImportar.visibility          = View.GONE
        layoutCabecalhoNomes.visibility = View.GONE
        dividerCabecalho.visibility     = View.GONE
        txtStatus.text                  = ""
        btnTirarFoto.visibility         = View.VISIBLE
        btnGaleria.visibility           = View.VISIBLE
        containerNomes.removeAllViews()
        nomesDetectados.clear()
        btnImportar.text = Fase.BTN_CONSOLIDAR
    }

    private fun ocultarTudoExceptoProgresso() {
        progressBar.visibility          = View.VISIBLE
        layoutMetodos.visibility        = View.GONE
        btnImportar.visibility          = View.GONE
        layoutCabecalhoNomes.visibility = View.GONE
        dividerCabecalho.visibility     = View.GONE
        txtStatus.text                  = ""
        btnTirarFoto.visibility         = View.GONE
        btnGaleria.visibility           = View.GONE
        containerNomes.removeAllViews()
        nomesDetectados.clear()
    }

    private fun ocultarTudoExceptoNomes() {
        progressBar.visibility          = View.GONE
        layoutMetodos.visibility        = View.GONE
        btnTirarFoto.visibility         = View.GONE
        btnGaleria.visibility           = View.GONE
        layoutCabecalhoNomes.visibility = View.VISIBLE
        dividerCabecalho.visibility     = View.VISIBLE
    }

    private fun resetarParaInicio() {
        ocultarTudoExceptoBotoesFonte()
        definirLegendaFase(Fase.ANTECIPACAO_TITULO, Fase.ANTECIPACAO_SUBTITULO)
    }

    private fun definirLegendaFase(titulo: String, subtitulo: String) {
        txtTitulo.text    = titulo
        txtSubtitulo.text = subtitulo
    }

    private fun iniciarCicloEstados(estados: List<String>) {
        pararCicloEstados()
        var index = 0
        estadoRunnable = object : Runnable {
            override fun run() {
                if (!isAdded) return
                txtStatus.text = estados[index % estados.size]
                index++
                handler.postDelayed(this, 1800)
            }
        }
        handler.post(estadoRunnable!!)
    }

    private fun pararCicloEstados() {
        estadoRunnable?.let { handler.removeCallbacks(it) }
        estadoRunnable = null
    }

    //  Camera
    private fun abrirCamera() {
        val fotoFile = File(requireContext().cacheDir, "lista_${System.currentTimeMillis()}.jpg")
        fotoUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            fotoFile
        )
        cameraLauncher.launch(fotoUri)
    }

    private fun temInternet(): Boolean {
        val cm      = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps    = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun uriParaBase64(context: Context, uri: Uri): String {
        val stream   = context.contentResolver.openInputStream(uri)!!
        val bitmap   = BitmapFactory.decodeStream(stream)
        val reduzido = redimensionarBitmap(bitmap, maxWidth = 2048)
        val out      = ByteArrayOutputStream()
        reduzido.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun redimensionarBitmap(bitmap: Bitmap, maxWidth: Int): Bitmap {
        if (bitmap.width <= maxWidth) return bitmap
        val ratio  = maxWidth.toFloat() / bitmap.width
        val height = (bitmap.height * ratio).toInt()
        return Bitmap.createScaledBitmap(bitmap, maxWidth, height, true)
    }

    //  UI: lista de checkboxes com nome + género 
    private fun exibirNomes(nomes: List<Pair<String, String>>) {
        containerNomes.removeAllViews()
        nomesDetectados.clear()

        nomes.forEach { (nome, genero) ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 10, 0, 10)
            }

            val checkBox = CheckBox(requireContext()).apply {
                isChecked = true
            }

            val badge = TextView(requireContext()).apply {
                text = when (genero) {
                    "H"  -> ""
                    "M"  -> ""
                    else -> "?"
                }
                textSize = 16f
                setTextColor(when (genero) {
                    "H"  -> 0xFF1565C0.toInt()
                    "M"  -> 0xFFC62828.toInt()
                    else -> 0xFF757575.toInt()
                })
                setPadding(8, 0, 8, 0)
            }

            val txtNome = TextView(requireContext()).apply {
                text = nome
                textSize = 14f
                setPadding(4, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
            }

            row.addView(checkBox)
            row.addView(badge)
            row.addView(txtNome)
            containerNomes.addView(row)

            containerNomes.addView(View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1
                )
                setBackgroundColor(0xFFEEEEEE.toInt())
            })

            nomesDetectados.add(Triple(nome, genero, checkBox))
        }
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}



