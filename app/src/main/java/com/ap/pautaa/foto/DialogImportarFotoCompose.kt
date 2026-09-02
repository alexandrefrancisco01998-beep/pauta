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
import com.ap.pautaa.BuildConfig
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

//  Fases do fluxo
sealed class FaseImportacao {
    object Antecipacao : FaseImportacao()
    object Metodos : FaseImportacao()
    object Processando : FaseImportacao()
    data class Recompensa(val nomes: List<NomeDetectado>) : FaseImportacao()
    data class Erro(val mensagem: String) : FaseImportacao()
}

data class NomeDetectado(
    val nome: String,
    val genero: String, // "H", "M" ou ""
    val selecionado: Boolean = true
)

data class ImportarFotoUiState(
    val fase: FaseImportacao = FaseImportacao.Antecipacao,
    val tituloFase: String = Fase.ANTECIPACAO_TITULO,
    val subtituloFase: String = Fase.ANTECIPACAO_SUBTITULO,
    val statusTexto: String = "",
    val mostrarProgresso: Boolean = false,
    val mostrarDialogoPro: Boolean = false
)

//  Textos por fase (idênticos ao original)
object Fase {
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
        total == 1  -> "1 identidade reconhecida"
        total <= 5  -> "$total identidades reconhecidas"
        total <= 15 -> "$total nomes prontos para integrar"
        else        -> "$total alunos identificados"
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
    const val ERRO_LIMITE    = "Atingiste o limite de análises por dia. Volta amanhã."
    const val ERRO_INTERNET  = "Esta funcionalidade requer ligação à internet."
    const val ERRO_VAZIO     = "Nenhuma identidade detetada. Verifica a qualidade da foto."
}

class ImportarFotoViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ImportarFotoUiState())
    val uiState: StateFlow<ImportarFotoUiState> = _uiState.asStateFlow()

    private var nomesDetectados: List<NomeDetectado> = emptyList()

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        // ⚠️ TESTE: chave exposta aqui só temporariamente — trocar por
        // BuildConfig.GEMINI_API_KEY (ou remoto/Secrets) antes de ir para produção.
        private const val GEMINI_API_KEY = "AQ.Ab8RN6LXX0iWmRNFKBVYVouVSlWTRRu2pYIEFnAAI0xVQMTxWw"

        private const val GEMINI_API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3-flash-preview:generateContent?key=$GEMINI_API_KEY"

        private const val PREFS_NAME      = "importar_foto_prefs"
        private const val KEY_DATA_ULTIMO = "data_ultimo_uso"
        private const val KEY_USOS_HOJE   = "usos_hoje"
        private const val LIMITE_DIARIO   = 20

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

    //  Ações públicas chamadas pelo Composable

    fun resetarParaInicio() {
        nomesDetectados = emptyList()
        _uiState.update {
            ImportarFotoUiState(
                fase = FaseImportacao.Antecipacao,
                tituloFase = Fase.ANTECIPACAO_TITULO,
                subtituloFase = Fase.ANTECIPACAO_SUBTITULO
            )
        }
    }

    fun mostrarMetodos() {
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Metodos,
                tituloFase = Fase.ACAO_TITULO,
                subtituloFase = Fase.ACAO_SUBTITULO
            )
        }
    }

    fun processarFoto(context: Context, uri: Uri) {
        if (!temInternet(context)) {
            mostrarErro(Fase.ERRO_INTERNET)
            return
        }
        if (!podeUsar(context)) {
            mostrarErro(Fase.ERRO_LIMITE)
            return
        }
        registarUso(context)
        executarProcessamento(context, uri)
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
            if (isPro) {
                onImportar(selecionados)
            } else {
                _uiState.update { it.copy(mostrarDialogoPro = true) }
            }
        }
    }

    fun fecharDialogoPro() {
        _uiState.update { it.copy(mostrarDialogoPro = false) }
    }

    //  Processamento principal (Gemini faz nomes + género numa só chamada)
    private fun executarProcessamento(context: Context, uri: Uri) {
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Processando,
                tituloFase = Fase.IA_TITULO,
                subtituloFase = Fase.IA_SUBTITULO,
                mostrarProgresso = true,
                statusTexto = Fase.IA_ESTADOS.first()
            )
        }

        viewModelScope.launch {
            val cicloJob = launch { ciclarEstados() }
            try {
                val base64 = withContext(Dispatchers.IO) { uriParaBase64(context, uri) }
                val nomes  = withContext(Dispatchers.IO) { chamarGeminiComGenero(base64) }

                cicloJob.cancel()

                if (nomes.isEmpty()) {
                    mostrarErro(Fase.ERRO_VAZIO)
                    return@launch
                }

                nomesDetectados = nomes
                _uiState.update {
                    it.copy(
                        fase = FaseImportacao.Recompensa(nomes),
                        tituloFase = Fase.recompensaTitulo(nomes.size),
                        subtituloFase = Fase.recompensaSubtitulo(nomes.size),
                        mostrarProgresso = false,
                        statusTexto = ""
                    )
                }
            } catch (e: Exception) {
                cicloJob.cancel()
                mostrarErro(traduzirErro(e))
            }
        }
    }

    private suspend fun ciclarEstados() {
        var index = 0
        while (true) {
            _uiState.update { it.copy(statusTexto = Fase.IA_ESTADOS[index % Fase.IA_ESTADOS.size]) }
            index++
            kotlinx.coroutines.delay(1800)
        }
    }

    private fun mostrarErro(mensagem: String) {
        nomesDetectados = emptyList()
        _uiState.update {
            it.copy(
                fase = FaseImportacao.Erro(mensagem),
                tituloFase = Fase.ERRO_TITULO,
                subtituloFase = Fase.ERRO_SUBTITULO,
                statusTexto = mensagem,
                mostrarProgresso = false
            )
        }
    }

    //  Gemini: extrai nomes E género numa única chamada
    private fun chamarGeminiComGenero(base64Image: String): List<NomeDetectado> {
        val prompt = """
            Esta imagem contém uma lista de alunos moçambicanos numa tabela manuscrita.
            Extrai os nomes completos dos alunos e determina o género de cada um.

            Regras de extracção:
            - Não incluas números de ordem (01, 02, 03...)
            - Não incluas notas nem valores numéricos
            - Não incluas cabeçalhos como "Nome", "N°", "ACS"
            - Junta o primeiro nome e o apelido mesmo que estejam separados por espaço largo

            Regras de género:
            - Usa "H" para masculino e "M" para feminino
            - Considera nomes moçambicanos comuns como Custódio, Cremildo, Salomão (H)
              e Deolinda, Florência, Inocência (M)
            - Se não tiveres a certeza do género, usa ""

            Responde APENAS com um JSON válido, sem explicações, sem markdown, neste formato exacto:
            {"nomes":[{"nome":"João Silva","genero":"H"},{"nome":"Fátima Mussa","genero":"M"}]}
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
                put("response_mime_type", "application/json")
            })
        }.toString()

        val request = Request.Builder()
            .url(GEMINI_API_URL)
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
        if (linha.length < 3 || linha.length > 80) return false
        if (linha.matches(Regex("^[\\d\\s.,]+$")))  return false
        if (linha.matches(Regex(".*[@#%&*=].*")))   return false
        if (linha.matches(Regex(".*\\d{4,}.*")))    return false
        val palavras     = linha.split(" ").filter { it.length > 1 }
        val comMaiuscula = palavras.count { it.first().isUpperCase() }
        return palavras.isNotEmpty() && comMaiuscula >= 1
    }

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

    private fun temInternet(context: Context): Boolean {
        val cm      = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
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
}