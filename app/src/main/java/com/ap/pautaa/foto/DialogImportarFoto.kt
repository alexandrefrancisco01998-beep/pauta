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
import com.ap.pautaa.BuildConfig
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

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
        private const val GEMINI_API_URL    =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3-flash-preview:generateContent?key="

        private const val GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions"
        private const val GROQ_KEY     = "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"
        private const val GROQ_MODEL   = "llama-3.3-70b-versatile"

        private const val PREFS_NAME      = "importar_foto_prefs"
        private const val KEY_DATA_ULTIMO = "data_ultimo_uso"
        private const val KEY_USOS_HOJE   = "usos_hoje"
        private const val LIMITE_DIARIO   = 20

        fun newInstance(disciplinaId: Long, listener: ImportListener): DialogImportarFoto {
            return DialogImportarFoto().apply {
                arguments = Bundle().apply { putLong(ARG_DISCIPLINA_ID, disciplinaId) }
                this.importListener = listener
            }
        }

        private fun dataHoje(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        fun podeusar(context: Context): Boolean {
            val prefs     = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val dataGuard = prefs.getString(KEY_DATA_ULTIMO, "") ?: ""
            val hoje      = dataHoje()
            return if (dataGuard != hoje) true
            else prefs.getInt(KEY_USOS_HOJE, 0) < LIMITE_DIARIO
        }

        private fun registarUso(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hoje  = dataHoje()
            val usos  = if (prefs.getString(KEY_DATA_ULTIMO, "") == hoje)
                prefs.getInt(KEY_USOS_HOJE, 0) + 1
            else 1
            prefs.edit()
                .putString(KEY_DATA_ULTIMO, hoje)
                .putInt(KEY_USOS_HOJE, usos)
                .apply()
        }
    }

    //  HTTP Client 
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val handler = Handler(Looper.getMainLooper())
    private var estadoRunnable: Runnable? = null

    //  Launchers 
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) fotoUri?.let { processarComGeminiComLimite(it) }
        else resetarParaInicio()
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            fotoUri = uri
            processarComGeminiComLimite(uri)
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
            layoutMetodos.visibility = View.GONE
            fotoUri?.let { processarComGeminiComLimite(it) }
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

            verificarStatusProEIntegrar(selecionados)
        }
    }

    //  Verificação PRO 
    private fun verificarStatusProEIntegrar(selecionados: List<Pair<String, String>>) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            dismiss()
            startActivity(android.content.Intent(requireContext(), com.ap.pautaa.Main::class.java))
            return
        }
        val email = user.email
        if (email.isNullOrEmpty()) {
            dismiss()
            startActivity(android.content.Intent(requireContext(), com.ap.pautaa.Main::class.java))
            return
        }

        ProStatusChecker.isPro(email) { isPro ->
            if (!isAdded) return@isPro
            if (isPro) executarImportacao(selecionados)
            else mostrarDialogoPro()
        }
    }

    //  Diálogo PRO 
    private fun mostrarDialogoPro() {
        val view         = layoutInflater.inflate(R.layout.dialog_pro, null)
        val btnSerPro    = view.findViewById<AppCompatButton>(R.id.btnSerPro) ?: return
        val editSmsTexto = view.findViewById<android.widget.EditText>(R.id.edit_sms_texto) ?: return

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .setCancelable(true)
            .create()

        btnSerPro.setOnClickListener {
            val smsTexto = editSmsTexto.text.toString().trim()

            if (smsTexto.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.cole_a_mensagem_do_m_pesa_ou_e_mola), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSerPro.isEnabled = false
            btnSerPro.text = "Enviando..."

            val user = FirebaseAuth.getInstance().currentUser
            if (user == null) {
                Toast.makeText(requireContext(), getString(R.string.precisa_estar_autenticado), Toast.LENGTH_SHORT).show()
                btnSerPro.isEnabled = true
                btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val tipoPagamento = when {
                smsTexto.contains("ID da transacao", ignoreCase = true) -> "emola"
                smsTexto.contains("Confirmado", ignoreCase = true)       -> "mpesa"
                else -> {
                    Toast.makeText(requireContext(), getString(R.string.mensagem_invalida_use_m_pesa_ou_e_mola), Toast.LENGTH_LONG).show()
                    btnSerPro.isEnabled = true
                    btnSerPro.text = "Enviar e Activar"
                    return@setOnClickListener
                }
            }

            val valorRegex = Regex("""(\d+(?:\.\d+)?)MT""")
            val valor = valorRegex.findAll(smsTexto)
                .map { it.groupValues[1].toDoubleOrNull() ?: 0.0 }
                .filter { it > 1.0 }
                .firstOrNull()

            if (valor == null) {
                Toast.makeText(requireContext(), getString(R.string.nao_foi_possivel_extrair_o_valor_verifique_a_mensa), Toast.LENGTH_LONG).show()
                btnSerPro.isEnabled = true
                btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val (plano, _) = when {
                valor in 24.0..26.0     -> Pair("Mensal", 5)
                valor in 199.0..201.0   -> Pair("Mensal", 20)
                valor in 249.0..251.0   -> Pair("Anual", 5)
                valor in 1999.0..2001.0 -> Pair("Anual", 20)
                else -> {
                    Toast.makeText(requireContext(), getString(R.string.valor_invalido_use_25mt_200mt_250mt_ou_2000mt), Toast.LENGTH_LONG).show()
                    btnSerPro.isEnabled = true
                    btnSerPro.text = "Enviar e Activar"
                    return@setOnClickListener
                }
            }

            val codigoTransacao =
                Regex("""Confirmado\s+([A-Z0-9]+)""").find(smsTexto)?.groupValues?.get(1)
                    ?: Regex("""ID da transacao\s+([A-Z0-9.]+)""").find(smsTexto)?.groupValues?.get(1)

            if (codigoTransacao == null) {
                Toast.makeText(requireContext(), getString(R.string.nao_foi_possivel_extrair_o_codigo_verifique_a_mens), Toast.LENGTH_LONG).show()
                btnSerPro.isEnabled = true
                btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val ref = FirebaseDatabase.getInstance().getReference("pagantes_professores")

            ref.orderByChild("codigo_transacao").equalTo(codigoTransacao)
                .addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (snapshot.exists()) {
                            Toast.makeText(requireContext(), getString(R.string.este_codigo_ja_foi_utilizado), Toast.LENGTH_LONG).show()
                            btnSerPro.isEnabled = true
                            btnSerPro.text = "Enviar e Activar"
                            return
                        }

                        val calendar           = Calendar.getInstance()
                        val sdf                = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                        val dataEnvio          = sdf.format(calendar.time)
                        val timestampEnvio     = calendar.timeInMillis
                        val diasExpiracao      = if (plano == "Anual") 365 else 30
                        calendar.add(Calendar.DAY_OF_YEAR, diasExpiracao)
                        val dataExpiracao      = sdf.format(calendar.time)
                        val timestampExpiracao = calendar.timeInMillis

                        val dadosPagamento = hashMapOf(
                            "email_usuario"       to (user.email ?: ""),
                            "codigo_transacao"    to codigoTransacao,
                            "tipo_pagamento"      to tipoPagamento,
                            "valor"               to valor,
                            "plano"               to plano,
                            "uid_usuario"         to user.uid,
                            "status"              to "pendente",
                            "data_envio"          to dataEnvio,
                            "data_expiracao"      to dataExpiracao,
                            "timestamp_envio"     to timestampEnvio,
                            "timestamp_expiracao" to timestampExpiracao,
                            "data_validacao"      to "",
                            "timestamp_validacao" to 0
                        )

                        ref.push().setValue(dadosPagamento)
                            .addOnSuccessListener {
                                if (!isAdded) return@addOnSuccessListener
                                dialog.dismiss()
                                Toast.makeText(requireContext(), getString(R.string.enviado_com_sucesso_aguarde_a_validacao), Toast.LENGTH_LONG).show()
                            }
                            .addOnFailureListener { e ->
                                if (!isAdded) return@addOnFailureListener
                                Toast.makeText(requireContext(), "Erro ao enviar: ${e.message}", Toast.LENGTH_LONG).show()
                                btnSerPro.isEnabled = true
                                btnSerPro.text = "Enviar e Activar"
                            }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        if (!isAdded) return
                        Toast.makeText(requireContext(), "Erro: ${error.message}", Toast.LENGTH_SHORT).show()
                        btnSerPro.isEnabled = true
                        btnSerPro.text = "Enviar e Activar"
                    }
                })
        }

        dialog.show()
    }

    //  Executa a importação efectiva 
    private fun executarImportacao(selecionados: List<Pair<String, String>>) {
        importListener?.onNomesComGeneroImportados(selecionados)
        importListener?.onNomesImportados(selecionados.map { it.first })
        dismiss()
    }

    //  Controlo de limite diário 
    private fun processarComGeminiComLimite(uri: Uri) {
        val ctx = requireContext()
        if (!podeusar(ctx)) {
            mostrarErroFinal(Fase.ERRO_LIMITE)
            return
        }
        registarUso(ctx)
        processarComGemini(uri)
    }

    //  Processamento principal 
    private fun processarComGemini(uri: Uri) {
        ocultarTudoExceptoProgresso()
        definirLegendaFase(Fase.IA_TITULO, Fase.IA_SUBTITULO)
        iniciarCicloEstados(Fase.IA_ESTADOS)

        lifecycleScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) { uriParaBase64(requireContext(), uri) }
                val nomes  = withContext(Dispatchers.IO) { chamarGemini(base64) }

                if (nomes.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        pararCicloEstados()
                        progressBar.visibility = View.GONE
                        mostrarErroFinal(Fase.ERRO_VAZIO)
                    }
                    return@launch
                }

                val nomesComGenero = withContext(Dispatchers.IO) {
                    identificarGeneroGroq(nomes)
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

    //  Groq: identifica género de todos os nomes de uma vez 
    private fun identificarGeneroGroq(nomes: List<String>): List<Pair<String, String>> {
        val listaFormatada = nomes.mapIndexed { i, nome -> "${i + 1}. $nome" }.joinToString("\n")

        val prompt = """
            Analisa os seguintes nomes de alunos moçambicanos e determina o género de cada um.
            Responde APENAS em JSON válido, sem explicações, sem markdown, neste formato exacto:
            {"nomes":[{"nome":"João Silva","genero":"H"},{"nome":"Fátima Mussa","genero":"M"}]}
            
            Usa "H" para masculino e "M" para feminino.
            Considera nomes moçambicanos comuns como Custódio, Cremildo, Salomão (H) e Deolinda, Florência, Inocência (M).
            
            Nomes:
            $listaFormatada
        """.trimIndent()

        val bodyJson = JSONObject().apply {
            put("model", GROQ_MODEL)
            put("max_tokens", 2000)
            put("temperature", 0.1)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "És um especialista em nomes moçambicanos. Respondes APENAS em JSON válido, sem texto adicional.")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }.toString()

        val request = Request.Builder()
            .url(GROQ_API_URL)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $GROQ_KEY")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        val response = httpClient.newCall(request).execute()

        if (!response.isSuccessful) {
            response.body?.close()
            return nomes.map { Pair(it, "") }
        }

        val responseBody = response.body?.string() ?: return nomes.map { Pair(it, "") }

        return try {
            val content = JSONObject(responseBody)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
                .replace(Regex("```json|```"), "")
                .trim()

            val array     = JSONObject(content).getJSONArray("nomes")
            val resultado = mutableListOf<Pair<String, String>>()

            for (i in 0 until array.length()) {
                val obj    = array.getJSONObject(i)
                val nome   = obj.getString("nome")
                val genero = obj.optString("genero", "").uppercase()
                    .let { if (it == "H" || it == "M") it else "" }
                resultado.add(Pair(nome, genero))
            }

            nomes.map { nomeOriginal ->
                resultado.find { it.first.equals(nomeOriginal, ignoreCase = true) }
                    ?: Pair(nomeOriginal, "")
            }

        } catch (e: Exception) {
            nomes.map { Pair(it, "") }
        }
    }

    //  Traduz erros 
    private fun traduzirErro(e: Exception): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("503") || msg.contains("UNAVAILABLE") ||
                    msg.contains("high demand") || msg.contains("overloaded") ->
                Fase.ERRO_AGENTE
            msg.contains("429") || msg.contains("RESOURCE_EXHAUSTED") ->
                Fase.ERRO_AGENTE
            msg.contains("401") || msg.contains("403") ||
                    msg.contains("API_KEY") ->
                Fase.ERRO_AGENTE
            msg.contains("timeout") || msg.contains("SocketTimeout") ||
                    msg.contains("connect") ->
                "Sem resposta do servidor. Verifica a tua ligação e tenta novamente."
            msg.contains("Resposta vazia") ->
                Fase.ERRO_AGENTE
            else ->
                Fase.ERRO_AGENTE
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

    //  Gemini OCR 
    private fun chamarGemini(base64Image: String): List<String> {
        val apiKey = BuildConfig.GOOGLE_CLOUD_VISION_API_KEY

        val prompt = """
            Esta imagem contém uma lista de alunos numa tabela manuscrita.
            Extrai APENAS os nomes completos dos alunos, um por linha.
            Regras:
            - Não incluas números de ordem (01, 02, 03...)
            - Não incluas notas nem valores numéricos
            - Não incluas cabeçalhos como "Nome", "N°", "ACS"
            - Cada linha deve conter apenas o nome completo do aluno
            - Junta o primeiro nome e o apelido mesmo que estejam separados por espaço largo
            - Responde APENAS com os nomes, um por linha, sem mais nada
        """.trimIndent()

        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                        put(JSONObject().apply {
                            put("inline_data", JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.1)
                put("maxOutputTokens", 8192)
            })
        }.toString()

        val request = Request.Builder()
            .url("$GEMINI_API_URL$apiKey")
            .addHeader("Content-Type", "application/json")
            .post(requestJson.toRequestBody("application/json".toMediaType()))
            .build()

        val response = httpClient.newCall(request).execute()

        if (!response.isSuccessful) {
            val code = response.code
            response.body?.close()
            throw Exception("HTTP_$code")
        }

        val responseBody = response.body?.string()
            ?: throw Exception("Resposta vazia")

        val json  = JSONObject(responseBody)
        val texto = json
            .getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")

        return texto.lines()
            .map    { it.trim() }
            .filter { it.isNotBlank() }
            .filter { isProvavelmenteNome(it) }
            .distinct()
    }

    private fun isProvavelmenteNome(linha: String): Boolean {
        if (linha.length < 3 || linha.length > 80) return false
        if (linha.matches(Regex("^[\\d\\s.,]+$")))  return false
        if (linha.matches(Regex(".*[@#%&*=].*")))   return false
        if (linha.matches(Regex(".*\\d{4,}.*")))    return false
        val palavras     = linha.split(" ").filter { it.length > 1 }
        val comMaiuscula = palavras.count { it.first().isUpperCase() }
        return palavras.isNotEmpty() && comMaiuscula >= 1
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
