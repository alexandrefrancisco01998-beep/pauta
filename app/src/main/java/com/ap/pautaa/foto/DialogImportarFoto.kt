package com.ap.pautaa.foto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

// ── Modelo de item detectado ──────────────────────────────────────────────
private data class NomeItem(
    val nome: String,
    val genero: String,
    val isChecked: Boolean = true
)

// ── Textos por fase ─────────────────────────────────────────────────────
private object Fase {
    const val ANTECIPACAO_TITULO    = "Reconhecimento inteligente"
    const val ANTECIPACAO_SUBTITULO = "Extrai a identidade da tua turma a partir de uma foto"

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
    const val ERRO_LIMITE    = "Atingiste o limite de 20 análises por dia. Volta amanhã."
    const val ERRO_INTERNET  = "Esta funcionalidade requer ligação à internet."
    const val ERRO_VAZIO     = "Nenhuma identidade detetada. Verifica a qualidade da foto."
}

// ── Estados internos do fluxo ───────────────────────────────────────────
private enum class EstadoImportacao {
    ESCOLHER_FONTE,
    PROGRESSO,
    NOMES_DETECTADOS,
    ERRO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportarFotoBottomSheet(
    turmaId: Long,
    onDismiss: () -> Unit,
    onNomesImportados: (List<Pair<String, String>>) -> Unit,
    onAbrirPagamento: () -> Unit = {},
    onAbrirLogin: () -> Unit = {},
    abrirCameraDirectamente: Boolean = false,
    abrirGaleriaDirectamente: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val functions = remember { FirebaseFunctions.getInstance("us-central1") }

    var estado by remember { mutableStateOf(EstadoImportacao.ESCOLHER_FONTE) }
    var txtTitulo by remember { mutableStateOf(Fase.ANTECIPACAO_TITULO) }
    var txtSubtitulo by remember { mutableStateOf(Fase.ANTECIPACAO_SUBTITULO) }
    var txtStatus by remember { mutableStateOf("") }
    var mostrarDialogoPro by remember { mutableStateOf(false) }

    var fotoUri by remember { mutableStateOf<Uri?>(null) }
    val nomesDetectados = remember { mutableStateListOf<NomeItem>() }

    fun definirLegendaFase(titulo: String, subtitulo: String) {
        txtTitulo = titulo
        txtSubtitulo = subtitulo
    }

    fun resetarParaInicio() {
        estado = EstadoImportacao.ESCOLHER_FONTE
        txtStatus = ""
        nomesDetectados.clear()
        definirLegendaFase(Fase.ANTECIPACAO_TITULO, Fase.ANTECIPACAO_SUBTITULO)
    }

    fun mostrarErroFinal(mensagem: String) {
        estado = EstadoImportacao.ERRO
        nomesDetectados.clear()
        definirLegendaFase(Fase.ERRO_TITULO, Fase.ERRO_SUBTITULO)
        txtStatus = mensagem
    }

    fun temInternet(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun redimensionarBitmap(bitmap: Bitmap, maxWidth: Int): Bitmap {
        if (bitmap.width <= maxWidth) return bitmap
        val ratio = maxWidth.toFloat() / bitmap.width
        val height = (bitmap.height * ratio).toInt()
        return Bitmap.createScaledBitmap(bitmap, maxWidth, height, true)
    }

    fun uriParaBase64(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)!!
        val bitmap = BitmapFactory.decodeStream(stream)
        val reduzido = redimensionarBitmap(bitmap, maxWidth = 2048)
        val out = ByteArrayOutputStream()
        reduzido.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun chamarExtrairNomesFoto(base64Image: String): List<Pair<String, String>> {
        val data = hashMapOf("base64Image" to base64Image)
        val result = functions.getHttpsCallable("extrairNomesFoto").call(data).await()

        val response = result.getData() as? Map<*, *> ?: throw Exception("Resposta inválida do servidor")
        val listaNomes = response["nomes"] as? List<*> ?: emptyList<Any>()

        return listaNomes.mapNotNull { item ->
            if (item is Map<*, *>) {
                val nome = item["nome"] as? String ?: ""
                val genero = item["genero"] as? String ?: ""
                if (nome.isNotBlank()) Pair(nome, genero) else null
            } else null
        }
    }

    fun traduzirErro(e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> {
                    mostrarDialogoPro = true
                    Fase.ERRO_TITULO
                }
                FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED -> Fase.ERRO_LIMITE
                FirebaseFunctionsException.Code.UNAUTHENTICATED -> Fase.ERRO_AGENTE
                FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
                FirebaseFunctionsException.Code.UNAVAILABLE ->
                    "Sem resposta do servidor. Verifica a tua ligação e tenta novamente."
                else -> Fase.ERRO_AGENTE
            }
        }
        val msg = e.message ?: ""
        return when {
            msg.contains("timeout") || msg.contains("SocketTimeout") || msg.contains("connect") ->
                "Sem resposta do servidor. Verifica a tua ligação e tenta novamente."
            else -> Fase.ERRO_AGENTE
        }
    }

    fun processarComGemini(uri: Uri) {
        estado = EstadoImportacao.PROGRESSO
        definirLegendaFase(Fase.IA_TITULO, Fase.IA_SUBTITULO)

        scope.launch {
            val cicloJob = launch {
                var index = 0
                while (true) {
                    txtStatus = Fase.IA_ESTADOS[index % Fase.IA_ESTADOS.size]
                    index++
                    delay(1800)
                }
            }
            try {
                val base64 = withContext(Dispatchers.IO) { uriParaBase64(uri) }
                val nomesComGenero = withContext(Dispatchers.IO) { chamarExtrairNomesFoto(base64) }

                cicloJob.cancel()

                if (nomesComGenero.isEmpty()) {
                    mostrarErroFinal(Fase.ERRO_VAZIO)
                } else {
                    txtStatus = ""
                    nomesDetectados.clear()
                    nomesDetectados.addAll(nomesComGenero.map { (nome, genero) -> NomeItem(nome, genero) })
                    estado = EstadoImportacao.NOMES_DETECTADOS
                    definirLegendaFase(
                        Fase.recompensaTitulo(nomesComGenero.size),
                        Fase.recompensaSubtitulo(nomesComGenero.size)
                    )
                }
            } catch (e: Exception) {
                cicloJob.cancel()
                mostrarErroFinal(traduzirErro(e))
            }
        }
    }

    fun verificarProEProcessar() {
        if (!temInternet()) {
            mostrarErroFinal(Fase.ERRO_INTERNET)
            return
        }

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onAbrirLogin()
            onDismiss()
            return
        }
        val uri = fotoUri
        if (uri == null) {
            resetarParaInicio()
            return
        }
        ProStatusChecker.isPro(user.uid) { pro ->
            if (pro) {
                processarComGemini(uri)
            } else {
                resetarParaInicio()
                mostrarDialogoPro = true
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) verificarProEProcessar() else resetarParaInicio()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            fotoUri = uri
            verificarProEProcessar()
        } else {
            resetarParaInicio()
        }
    }

    fun abrirCamera() {
        try {
            val fotoFile = File(context.cacheDir, "lista_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fotoFile
            )
            fotoUri = uri
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            mostrarErroFinal("Falha ao preparar câmara. Tenta novamente.")
        }
    }

    LaunchedEffect(Unit) {
        when {
            abrirCameraDirectamente -> abrirCamera()
            abrirGaleriaDirectamente -> galleryLauncher.launch("image/*")
        }
    }

    fun onClickImportar() {
        val selecionados = nomesDetectados
            .filter { it.isChecked }
            .map { Pair(it.nome, it.genero) }
            .filter { it.first.isNotBlank() }

        if (selecionados.isEmpty()) {
            Toast.makeText(
                context,
                context.getString(R.string.seleciona_pelo_menos_uma_identidade),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        onNomesImportados(selecionados)
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Text(text = txtTitulo, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = txtSubtitulo, fontSize = 14.sp, color = Color.Gray)

            if (estado == EstadoImportacao.ESCOLHER_FONTE || estado == EstadoImportacao.ERRO) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CartaoFonteOpcao(
                        titulo = "Tirar Foto",
                        subtitulo = "Usar câmara",
                        icone = Icons.Outlined.PhotoCamera,
                        modifier = Modifier.weight(1f),
                        onClick = { abrirCamera() }
                    )

                    CartaoFonteOpcao(
                        titulo = "Galeria",
                        subtitulo = "Escolher ficheiro",
                        icone = Icons.Outlined.PhotoLibrary,
                        modifier = Modifier.weight(1f),
                        onClick = { galleryLauncher.launch("image/*") }
                    )
                }
            }

            if (estado == EstadoImportacao.PROGRESSO) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            if (txtStatus.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = txtStatus, fontSize = 13.sp, color = Color.Gray)
            }

            if (estado == EstadoImportacao.NOMES_DETECTADOS) {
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
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { onClickImportar() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(Fase.BTN_CONSOLIDAR) }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (mostrarDialogoPro) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoPro = false },
            title = { Text("Recurso PRO") },
            text = { Text("Esta funcionalidade está disponível apenas para utilizadores PRO.") },
            confirmButton = {
                TextButton(onClick = {
                    mostrarDialogoPro = false
                    onDismiss()
                    onAbrirPagamento()
                }) { Text("Fazer upgrade") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoPro = false }) { Text("Agora não") }
            }
        )
    }
}

// ── Composables auxiliares ────────────────────────────────────────────────
@Composable
private fun CartaoFonteOpcao(
    titulo: String,
    subtitulo: String,
    icone: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icone,
                contentDescription = titulo,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .height(36.dp)
                    .width(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = titulo,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitulo,
                fontSize = 12.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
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
                "H" -> "♂"
                "M" -> "♀"
                else -> "?"
            },
            fontSize = 16.sp,
            color = when (item.genero) {
                "H" -> Color(0xFF1565C0)
                "M" -> Color(0xFFC62828)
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