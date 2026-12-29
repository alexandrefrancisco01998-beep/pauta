package com.ap.pautaa.foto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.pro.Feature
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Fases do fluxo
sealed class FaseImportacao {
    object Antecipacao : FaseImportacao()
    object Metodos : FaseImportacao()
    object Processando : FaseImportacao()
    data class Recompensa(val nomes: List<NomeDetectado>) : FaseImportacao()
    object Salvando : FaseImportacao()
    data class Erro(val mensagem: String) : FaseImportacao()
}

data class NomeDetectado(
    val nome: String,
    val genero: String, // "H", "M" ou ""
    val selecionado: Boolean = true
)

data class ImportarFotoUiState(
    val fase: FaseImportacao = FaseImportacao.Antecipacao,
    val tituloFase: String = "",
    val subtituloFase: String = "",
    val statusTexto: String = "",
    val mostrarProgresso: Boolean = false,
    val mostrarDialogoPro: Boolean = false
)

// Textos por fase via Context
object Fase {
    fun antecipacaoTitulo(context: Context): String = context.getString(R.string.fase_antecipacao_titulo)
    fun antecipacaoSubtitulo(context: Context): String = context.getString(R.string.fase_antecipacao_subtitulo)

    fun acaoTitulo(context: Context): String = context.getString(R.string.fase_acao_titulo)
    fun acaoSubtitulo(context: Context): String = context.getString(R.string.fase_acao_subtitulo)

    fun iaTitulo(context: Context): String = context.getString(R.string.fase_ia_titulo)
    fun iaSubtitulo(context: Context): String = context.getString(R.string.fase_ia_subtitulo)

    fun salvandoTitulo(context: Context): String = context.getString(R.string.fase_salvando_titulo)
    fun salvandoSubtitulo(context: Context): String = context.getString(R.string.fase_salvando_subtitulo)
    fun salvandoStatus(context: Context): String = context.getString(R.string.fase_salvando_status)

    fun iaEstados(context: Context): List<String> = listOf(
        context.getString(R.string.ia_estado_enviando),
        context.getString(R.string.ia_estado_manuscritos),
        context.getString(R.string.ia_estado_linguisticas),
        context.getString(R.string.ia_estado_genero),
        context.getString(R.string.ia_estado_consolidando)
    )

    fun recompensaTitulo(context: Context, total: Int): String = when {
        total == 1  -> context.getString(R.string.recompensa_titulo_1)
        total <= 5  -> context.getString(R.string.recompensa_titulo_poucos, total)
        total <= 15 -> context.getString(R.string.recompensa_titulo_medios, total)
        else        -> context.getString(R.string.recompensa_titulo_muitos, total)
    }

    fun recompensaSubtitulo(context: Context, total: Int): String = when {
        total == 1  -> context.getString(R.string.recompensa_subtitulo_1)
        total <= 5  -> context.getString(R.string.recompensa_subtitulo_poucos)
        total <= 15 -> context.getString(R.string.recompensa_subtitulo_medios)
        else        -> context.getString(R.string.recompensa_subtitulo_muitos)
    }

    fun btnConsolidar(context: Context): String = context.getString(R.string.btn_consolidar)

    fun erroTitulo(context: Context): String = context.getString(R.string.erro_titulo)
    fun erroSubtitulo(context: Context): String = context.getString(R.string.erro_subtitulo)
    fun erroAgente(context: Context): String = context.getString(R.string.erro_agente)
    fun erroLimite(context: Context): String = context.getString(R.string.erro_limite)
    fun erroInternet(context: Context): String = context.getString(R.string.erro_internet)
    fun erroVazio(context: Context): String = context.getString(R.string.erro_vazio)
}

class ImportarFotoViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ImportarFotoUiState())
    val uiState: StateFlow<ImportarFotoUiState> = _uiState.asStateFlow()

    private var nomesDetectados: List<NomeDetectado> = emptyList()

    companion object {
        private const val PREFS_NAME      = "importar_foto_prefs"
        private const val KEY_DATA_ULTIMO = "data_ultimo_uso"
        private const val KEY_USOS_HOJE   = "usos_hoje"
        private const val LIMITE_DIARIO   = 20
        private val PROMPT_EXTRACAO_NOMES = """
            Esta imagem contém uma lista de alunos moçambicanos numa tabela manuscrita.
            Extrai os nomes completos dos alunos e determina o género de cada um.

            Regras de extração:
            - Não incluas números de ordem, notas nem valores numéricos.
            - Não incluas cabeçalhos como "Nome", "N°" ou "ACS".
            - Junta o primeiro nome e o apelido, mesmo que estejam separados por espaço largo.

            Regras de género:
            - Usa "H" para masculino e "M" para feminino.
            - Se não tiveres a certeza do género, usa "".

            Responde apenas com JSON válido, sem explicações nem markdown, neste formato:
            {"nomes":[{"nome":"João Silva","genero":"H"},{"nome":"Fátima Mussa","genero":"M"}]}
        """.trimIndent()

        private fun dataHoje(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        fun podeUsar(context: Context): Boolean {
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

    fun resetarParaInicio(context: Context) {
        nomesDetectados = emptyList()
        _uiState.update {
            ImportarFotoUiState(
                fase = FaseImportacao.Antecipacao,
                tituloFase = Fase.antecipacaoTitulo(context),
                subtituloFase = Fase.antecipacaoSubtitulo(context)
            )
        }
    }

    fun mostrarMetodos(context: Context) {
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Metodos,
                tituloFase = Fase.acaoTitulo(context),
                subtituloFase = Fase.acaoSubtitulo(context)
            )
        }
    }

    fun processarFoto(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        if (!temInternet(appContext)) {
            mostrarErro(appContext, Fase.erroInternet(appContext))
            return
        }
        if (!podeUsar(appContext)) {
            mostrarErro(appContext, Fase.erroLimite(appContext))
            return
        }
        registarUso(appContext)
        executarProcessamento(appContext, uri)
    }

    fun alternarSelecao(nome: String) {
        nomesDetectados = nomesDetectados.map {
            if (it.nome == nome) it.copy(selecionado = !it.selecionado) else it
        }
        val faseAtual = _uiState.value.fase
        if (faseAtual is FaseImportacao.Recompensa) {
            _uiState.update { it.copy(fase = FaseImportacao.Recompensa(nomesDetectados)) }
        }
    }

    fun iniciarSalvamento(context: Context) {
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Salvando,
                tituloFase = Fase.salvandoTitulo(context),
                subtituloFase = Fase.salvandoSubtitulo(context),
                statusTexto = Fase.salvandoStatus(context),
                mostrarProgresso = true
            )
        }
    }

    fun confirmarImportacao(
        onSemUtilizador: () -> Unit,
        onImportar: (List<Pair<String, String>>) -> Unit
    ) {
        val selecionados = nomesDetectados
            .filter { it.selecionado && it.nome.isNotBlank() }
            .map { Pair(it.nome, it.genero) }

        if (selecionados.isEmpty()) return

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onSemUtilizador()
            return
        }

        ProStatusChecker.isPro(user.uid) { isPro ->
            val hasAccess = ProStatusChecker.hasAccess(user.uid, Feature.IMPORTACAO_FOTO_IA)
            if (isPro && hasAccess) {
                onImportar(selecionados)
            } else {
                _uiState.update { it.copy(mostrarDialogoPro = true) }
            }
        }
    }

    fun fecharDialogoPro() {
        _uiState.update { it.copy(mostrarDialogoPro = false) }
    }

    private fun executarProcessamento(context: Context, uri: Uri) {
        val estados = Fase.iaEstados(context)
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Processando,
                tituloFase = Fase.iaTitulo(context),
                subtituloFase = Fase.iaSubtitulo(context),
                mostrarProgresso = true,
                statusTexto = estados.first()
            )
        }

        viewModelScope.launch {
            val cicloJob = launch { ciclarEstados(context) }
            try {
                val base64 = uriParaBase64(context, uri)
                val imageBytes = Base64.decode(base64, Base64.NO_WRAP)
                val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                    ?: throw Exception(context.getString(R.string.erro_imagem_processamento))
                val texto = try {
                    chamarGeminiPeloApp(bitmap)
                } finally {
                    bitmap.recycle()
                }
                val nomes  = withContext(Dispatchers.Default) { interpretarRespostaGemini(texto) }

                cicloJob.cancel()

                if (nomes.isEmpty()) {
                    mostrarErro(context, Fase.erroVazio(context))
                    return@launch
                }

                nomesDetectados = nomes
                _uiState.update {
                    it.copy(
                        fase = FaseImportacao.Recompensa(nomes),
                        tituloFase = Fase.recompensaTitulo(context, nomes.size),
                        subtituloFase = Fase.recompensaSubtitulo(context, nomes.size),
                        mostrarProgresso = false,
                        statusTexto = ""
                    )
                }
            } catch (e: Exception) {
                cicloJob.cancel()
                mostrarErro(context, traduzirErro(context, e))
            }
        }
    }

    private suspend fun ciclarEstados(context: Context) {
        val estados = Fase.iaEstados(context)
        var index = 0
        while (true) {
            _uiState.update { it.copy(statusTexto = estados[index % estados.size]) }
            index++
            delay(1800)
        }
    }

    private fun mostrarErro(context: Context, mensagem: String) {
        nomesDetectados = emptyList()
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Erro(mensagem),
                tituloFase = Fase.erroTitulo(context),
                subtituloFase = Fase.erroSubtitulo(context),
                statusTexto = mensagem,
                mostrarProgresso = false
            )
        }
    }

    private suspend fun chamarGeminiPeloApp(bitmap: Bitmap): String {
        val model = FirebaseAI.getInstance(FirebaseApp.getInstance(), GenerativeBackend.googleAI())
            .generativeModel(
                modelName = "gemini-3-flash-preview",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    maxOutputTokens = 8192
                    temperature = 0.1f
                }
            )

        val prompt = content {
            image(bitmap)
            text(PROMPT_EXTRACAO_NOMES)
        }

        return model.generateContent(prompt).text
            ?: throw Exception("Resposta vazia do Gemini")
    }

    private fun interpretarRespostaGemini(textoResposta: String): List<NomeDetectado> {
        val texto = textoResposta
            .trim()
            .replace(Regex("```json|```"), "")
            .trim()

        val array = JSONObject(texto).getJSONArray("nomes")
        val resultado = mutableListOf<NomeDetectado>()
        val nomesVistos = mutableSetOf<String>()

        for (i in 0 until array.length()) {
            val obj    = array.getJSONObject(i)
            val nome   = obj.optString("nome", "").trim()
            val genero = obj.optString("genero", "").uppercase()
                .let { if (it == "H" || it == "M") it else "" }

            if (nome.isBlank() || !isProvavelmenteNome(nome)) continue
            val chave = nome.lowercase()
            if (chave in nomesVistos) continue
            nomesVistos.add(chave)

            resultado.add(NomeDetectado(nome = nome, genero = genero))
        }

        return resultado
    }

    private fun isProvavelmenteNome(linha: String): Boolean {
        if (linha.length !in 3..80) return false
        if (linha.any { it in "@#%&*=;" }) return false
        if (linha.all { it.isDigit() || it.isWhitespace() || it == '.' || it == ',' }) return false

        val palavras = linha.split(" ").filter { it.length > 1 }
        val comMaiuscula = palavras.count { it.firstOrNull()?.isUpperCase() == true }
        return palavras.isNotEmpty() && comMaiuscula >= 1
    }

    private fun traduzirErro(context: Context, e: Exception): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("503") || msg.contains("UNAVAILABLE") ||
                    msg.contains("high demand") || msg.contains("overloaded") ->
                Fase.erroAgente(context)
            msg.contains("429") || msg.contains("RESOURCE_EXHAUSTED") ->
                Fase.erroAgente(context)
            msg.contains("401") || msg.contains("403") ||
                    msg.contains("API_KEY") ->
                Fase.erroAgente(context)
            msg.contains("timeout") || msg.contains("SocketTimeout") ||
                    msg.contains("connect") ->
                context.getString(R.string.erro_sem_resposta)
            msg.contains("Resposta vazia") ->
                Fase.erroAgente(context)
            else ->
                Fase.erroAgente(context)
        }
    }

    private fun temInternet(context: Context): Boolean {
        val cm      = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps    = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun uriParaBase64(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }

        val maxWidth = 1280
        var inSampleSize = 1
        if (options.outWidth > maxWidth || options.outHeight > maxWidth) {
            val halfWidth = options.outWidth / 2
            val halfHeight = options.outHeight / 2
            while ((halfWidth / inSampleSize) >= maxWidth && (halfHeight / inSampleSize) >= maxWidth) {
                inSampleSize *= 2
            }
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val bitmap = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw Exception(appContext.getString(R.string.erro_imagem_processamento))

        val reduzido = if (bitmap.width > maxWidth) {
            val ratio  = maxWidth.toFloat() / bitmap.width
            val height = (bitmap.height * ratio).toInt()
            Bitmap.createScaledBitmap(bitmap, maxWidth, height, true).also {
                if (it != bitmap) bitmap.recycle()
            }
        } else {
            bitmap
        }

        val out = ByteArrayOutputStream()
        reduzido.compress(Bitmap.CompressFormat.JPEG, 75, out)
        reduzido.recycle()

        return@withContext Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
