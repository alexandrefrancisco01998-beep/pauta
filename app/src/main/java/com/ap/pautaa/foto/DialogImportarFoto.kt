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
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

// ── Modelo de item detectado ──────────────────────────────────────────────
// Substitui o antigo Triple<String, String, CheckBox>: o "checked" passa a
// ser estado Compose em vez de estado guardado dentro de uma View.
private data class NomeItem(
    val nome: String,
    val genero: String,
    val isChecked: Boolean = true
)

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

    var abrirCameraDirectamente  = false
    var abrirGaleriaDirectamente = false

    // Chamado quando o utilizador escolhe fazer upgrade — quem cria o
    // diálogo (App.kt) define isto para navegar até PaymentScreen via
    // NavController, já que este Fragment não tem acesso direto a ele.
    var onAbrirPagamento: () -> Unit = {}

    //  Estado de UI (Compose) — substitui as antigas lateinit Views 
    private var txtTitulo    by mutableStateOf(Fase.ANTECIPACAO_TITULO)
    private var txtSubtitulo by mutableStateOf(Fase.ANTECIPACAO_SUBTITULO)
    private var txtStatus    by mutableStateOf("")

    private var mostrarBotoesFonte    by mutableStateOf(true)
    private var mostrarMetodos        by mutableStateOf(false)
    private var mostrarProgresso      by mutableStateOf(false)
    private var mostrarCabecalhoNomes by mutableStateOf(false)
    private var mostrarBtnImportar    by mutableStateOf(false)

    private val nomesDetectados = mutableStateListOf<NomeItem>()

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
        ocultarTudoExceptoBotoesFonte()
        definirLegendaFase(Fase.ANTECIPACAO_TITULO, Fase.ANTECIPACAO_SUBTITULO)

        return ComposeView(requireContext()).apply {
            setContent {
                MaterialTheme {
                    ConteudoDialogImportarFoto()
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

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

    //  UI declarativa 
    @Composable
    private fun ConteudoDialogImportarFoto() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = txtTitulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = txtSubtitulo,
                fontSize = 14.sp,
                color = Color.Gray
            )

            if (mostrarBotoesFonte) {
                Spacer(modifier = Modifier.height(16.dp))
                LinhaBotaoFonte(
                    texto = "Tirar Foto",
                    onClick = { abrirCamera() }
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinhaBotaoFonte(
                    texto = "Galeria",
                    onClick = { galleryLauncher.launch("image/*") }
                )
            }

            if (mostrarMetodos) {
                Spacer(modifier = Modifier.height(16.dp))
                LinhaBotaoFonte(
                    texto = "Método Local",
                    onClick = {
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.usa_o_botao_ao_lado),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinhaBotaoFonte(
                    texto = "Método IA",
                    onClick = {
                        if (!temInternet()) {
                            mostrarErroFinal(Fase.ERRO_INTERNET)
                        } else {
                            verificarProEProcessar()
                        }
                    }
                )
            }

            if (mostrarProgresso) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            if (txtStatus.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = txtStatus,
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            }

            if (mostrarCabecalhoNomes) {
                Spacer(modifier = Modifier.height(16.dp))
                Divider()
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                ) {
                    items(nomesDetectados.size) { index ->
                        val item = nomesDetectados[index]
                        LinhaNomeDetectado(
                            item = item,
                            onCheckedChange = { checked ->
                                nomesDetectados[index] = item.copy(isChecked = checked)
                            }
                        )
                        Divider(color = Color(0xFFEEEEEE))
                    }
                }
            }

            if (mostrarBtnImportar) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { onClickImportar() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(Fase.BTN_CONSOLIDAR)
                }
            }
        }
    }

    //  Ação do botão "Integrar à Turma" (antigo btnImportar.setOnClickListener) 
    private fun onClickImportar() {
        val selecionados = nomesDetectados
            .filter { it.isChecked }
            .map    { Pair(it.nome, it.genero) }
            .filter { it.first.isNotBlank() }

        if (selecionados.isEmpty()) {
            Toast.makeText(
                requireContext(),
                getString(R.string.seleciona_pelo_menos_uma_identidade),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        executarImportacao(selecionados)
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

        mostrarMetodos = false

        ProStatusChecker.isPro(user.uid) { pro ->
            if (!isAdded) return@isPro
            if (pro) {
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
            dialog.dismiss()
            dismiss()
            onAbrirPagamento()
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
                        mostrarProgresso = false
                        mostrarErroFinal(Fase.ERRO_VAZIO)
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    pararCicloEstados()
                    mostrarProgresso = false
                    txtStatus        = ""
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
        mostrarProgresso      = false
        mostrarMetodos        = false
        mostrarBtnImportar    = false
        mostrarCabecalhoNomes = false
        nomesDetectados.clear()

        definirLegendaFase(Fase.ERRO_TITULO, Fase.ERRO_SUBTITULO)
        txtStatus = mensagem

        mostrarBotoesFonte = true
    }

    //  Recompensa 
    private fun exibirRecompensa(nomes: List<Pair<String, String>>) {
        ocultarTudoExceptoNomes()
        definirLegendaFase(
            titulo    = Fase.recompensaTitulo(nomes.size),
            subtitulo = Fase.recompensaSubtitulo(nomes.size)
        )
        txtStatus = ""
        exibirNomes(nomes)
        mostrarBtnImportar = true
    }

    //  Helpers de estado de UI 
    private fun ocultarTudoExceptoBotoesFonte() {
        mostrarProgresso      = false
        mostrarMetodos        = false
        mostrarBtnImportar    = false
        mostrarCabecalhoNomes = false
        txtStatus              = ""
        mostrarBotoesFonte     = true
        nomesDetectados.clear()
    }

    private fun ocultarTudoExceptoProgresso() {
        mostrarProgresso      = true
        mostrarMetodos        = false
        mostrarBtnImportar    = false
        mostrarCabecalhoNomes = false
        txtStatus              = ""
        mostrarBotoesFonte     = false
        nomesDetectados.clear()
    }

    private fun ocultarTudoExceptoNomes() {
        mostrarProgresso      = false
        mostrarMetodos        = false
        mostrarBotoesFonte    = false
        mostrarCabecalhoNomes = true
    }

    private fun resetarParaInicio() {
        ocultarTudoExceptoBotoesFonte()
        definirLegendaFase(Fase.ANTECIPACAO_TITULO, Fase.ANTECIPACAO_SUBTITULO)
    }

    private fun definirLegendaFase(titulo: String, subtitulo: String) {
        txtTitulo    = titulo
        txtSubtitulo = subtitulo
    }

    private fun iniciarCicloEstados(estados: List<String>) {
        pararCicloEstados()
        var index = 0
        estadoRunnable = object : Runnable {
            override fun run() {
                if (!isAdded) return
                txtStatus = estados[index % estados.size]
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

    //  Lista de nomes: preenche apenas o estado; a UI reage sozinha 
    private fun exibirNomes(nomes: List<Pair<String, String>>) {
        nomesDetectados.clear()
        nomesDetectados.addAll(nomes.map { (nome, genero) -> NomeItem(nome, genero) })
    }

    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }
}

//  Composables auxiliares (sem estado próprio de negócio) 
@Composable
private fun LinhaBotaoFonte(
    texto: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = texto, fontSize = 15.sp)
    }
}

@Composable
private fun LinhaNomeDetectado(
    item: NomeItem,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = item.isChecked, onCheckedChange = onCheckedChange)
        Text(
            text = when (item.genero) {
                "H"  -> ""
                "M"  -> ""
                else -> "?"
            },
            fontSize = 16.sp,
            color = when (item.genero) {
                "H"  -> Color(0xFF1565C0)
                "M"  -> Color(0xFFC62828)
                else -> Color(0xFF757575)
            },
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Text(
            text = item.nome,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
