package com.ap.pautaa.main.ui.horario

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.ap.pautaa.BuildConfig
import com.ap.pautaa.HorarioHelper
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

// =========================================================================
// MODELO DE UI (equivalente às linhas/colunas do TableLayout antigo)
// =========================================================================

private data class CelulaHorario(
    val linha: Int,
    val dia: Int,          // 0 = coluna "Hora", 1..6 = 2ªFeira..Sábado
    val horaEntrada: String,
    val horaSaida: String?,
    val disciplina: String
)

private const val TOTAL_LINHAS_MIN = 8
private val DIAS_SEMANA = listOf("Hora", "2ª Feira", "3ª Feira", "4ª Feira", "5ª Feira", "6ª Feira", "Sábado")
private val VERDE_CABECALHO = Color(0xFF16A085)
private val LARANJA_ATUAL = Color(0xFFFFA500)

// =========================================================================
// SCREEN
// =========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HorarioScreen(turmaId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLightMode = LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_NO

    val dbHelper = remember { HorarioHelper(context) }

    // Estado da grade: recarregado do dbHelper sempre que muda
    var versao by remember { mutableStateOf(0) } // usado só para forçar reload após escrita no DB
    var celulas by remember { mutableStateOf(carregarCelulas(dbHelper, turmaId)) }
    LaunchedEffect(versao) {
        celulas = carregarCelulas(dbHelper, turmaId)
    }

    // Estado de UI: diálogos
    var mostrarDialogFonte by remember { mutableStateOf(false) }
    var mostrarProgresso by remember { mutableStateOf(false) }
    var horarioReconhecido by remember { mutableStateOf<Map<Pair<Int, Int>, String>?>(null) }
    var erroMensagem by remember { mutableStateOf<String?>(null) }
    var linhaEditandoHora by remember { mutableStateOf<Int?>(null) }

    var fotoUriPendente by remember { mutableStateOf<Uri?>(null) }

    // ---- Launchers (equivalente aos registerForActivityResult) ----
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { sucesso ->
        val uri = fotoUriPendente
        if (sucesso && uri != null) {
            mostrarProgresso = true
            scope.launch(Dispatchers.IO) {
                try {
                    val resultado = chamarGeminiHorario(context, uriParaBase64(context, uri))
                    withContext(Dispatchers.Main) {
                        mostrarProgresso = false
                        if (resultado.isEmpty()) erroMensagem = "Nenhum dado reconhecido. Verifica a qualidade da foto."
                        else horarioReconhecido = resultado
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        mostrarProgresso = false
                        erroMensagem = e.message ?: "Ocorreu um erro."
                    }
                }
            }
        } else if (!sucesso) {
            android.widget.Toast.makeText(context, "Foto cancelada", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val galeriaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            mostrarProgresso = true
            scope.launch(Dispatchers.IO) {
                try {
                    val resultado = chamarGeminiHorario(context, uriParaBase64(context, uri))
                    withContext(Dispatchers.Main) {
                        mostrarProgresso = false
                        if (resultado.isEmpty()) erroMensagem = "Nenhum dado reconhecido. Verifica a qualidade da foto."
                        else horarioReconhecido = resultado
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        mostrarProgresso = false
                        erroMensagem = e.message ?: "Ocorreu um erro."
                    }
                }
            }
        } else {
            android.widget.Toast.makeText(context, "Seleção da galeria cancelada", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Reconhecer horário") },
                icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                onClick = { mostrarDialogFonte = true }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Horário",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Toca numa célula para editar. Toca na hora para escolher entrada/saída.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            GradeHorario(
                celulas = celulas,
                isLightMode = isLightMode,
                onEditarHora = { linha -> linhaEditandoHora = linha },
                onEditarDisciplina = { linha, dia, novoTexto ->
                    val celula = celulas.find { it.linha == linha && it.dia == 0 }
                    dbHelper.addHorario(
                        turmaId, linha, dia,
                        celula?.horaEntrada ?: "00:00",
                        celula?.horaSaida ?: "00:00",
                        novoTexto.trim()
                    )
                    versao++
                }
            )
        }
    }

    // ---- Diálogo: escolher fonte (câmara / galeria) ----
    if (mostrarDialogFonte) {
        AlertDialog(
            onDismissRequest = { mostrarDialogFonte = false },
            title = { Text("Reconhecer horário") },
            text = {
                Column {
                    TextButton(onClick = {
                        mostrarDialogFonte = false
                        val fotoFile = File(context.cacheDir, "horario_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fotoFile)
                        fotoUriPendente = uri
                        cameraLauncher.launch(uri)
                    }) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Text("  Tirar foto")
                    }
                    TextButton(onClick = {
                        mostrarDialogFonte = false
                        galeriaLauncher.launch("image/*")
                    }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Text("  Escolher da galeria")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { mostrarDialogFonte = false }) { Text("Cancelar") }
            }
        )
    }

    // ---- Diálogo: progresso do scan ----
    if (mostrarProgresso) {
        Dialog(onDismissRequest = { /* não cancelável, como no original */ }) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text("A reconhecer horário...", modifier = Modifier.padding(top = 16.dp))
                }
            }
        }
    }

    // ---- Diálogo: confirmar e aplicar horário reconhecido ----
    horarioReconhecido?.let { horario ->
        val totalLinhas = horario.keys.map { it.first }.distinct().size
        AlertDialog(
            onDismissRequest = { horarioReconhecido = null },
            title = { Text("Horário reconhecido") },
            text = { Text("Foram reconhecidas $totalLinhas linhas.\nSubstituir o horário actual?") },
            confirmButton = {
                TextButton(onClick = {
                    aplicarHorario(dbHelper, turmaId, horario)
                    horarioReconhecido = null
                    versao++
                    android.widget.Toast.makeText(context, "Horário importado com sucesso", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Substituir") }
            },
            dismissButton = {
                TextButton(onClick = { horarioReconhecido = null }) { Text("Cancelar") }
            }
        )
    }

    // ---- Diálogo: erro ----
    erroMensagem?.let { msg ->
        AlertDialog(
            onDismissRequest = { erroMensagem = null },
            title = { Text("Aviso") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { erroMensagem = null }) { Text("OK") }
            }
        )
    }

    // ---- Diálogo: editar hora entrada/saída (substitui os 2 NumberPicker em sequência) ----
    linhaEditandoHora?.let { linha ->
        val celulaAtual = celulas.find { it.linha == linha && it.dia == 0 }
        SeletorHoraEntradaSaida(
            horaEntradaInicial = celulaAtual?.horaEntrada ?: "00:00",
            horaSaidaInicial = celulaAtual?.horaSaida ?: "00:00",
            onConfirmar = { horaE, horaS ->
                dbHelper.addHorario(turmaId, linha, 0, horaE, horaS, null)
                linhaEditandoHora = null
                versao++
            },
            onCancelar = { linhaEditandoHora = null }
        )
    }
}

// =========================================================================
// GRADE (equivalente ao TableLayout com TableRow/EditText)
// =========================================================================

@Composable
private fun GradeHorario(
    celulas: List<CelulaHorario>,
    isLightMode: Boolean,
    onEditarHora: (linha: Int) -> Unit,
    onEditarDisciplina: (linha: Int, dia: Int, texto: String) -> Unit
) {
    val horarioAtual = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val diaAtual = remember { Calendar.getInstance().get(Calendar.DAY_OF_WEEK) }

    val totalLinhas = maxOf(TOTAL_LINHAS_MIN, (celulas.maxOfOrNull { it.linha } ?: -1) + 1)

    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        // Cabeçalho
        Row {
            DIAS_SEMANA.forEach { dia ->
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .background(VERDE_CABECALHO)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(dia, color = Color.White, fontWeight = FontWeight.Bold, fontSize = MaterialTheme.typography.titleSmall.fontSize)
                }
            }
        }

        repeat(totalLinhas) { linha ->
            val horaEntrada = celulas.find { it.linha == linha && it.dia == 0 }?.horaEntrada ?: "00:00"
            val horaSaida = celulas.find { it.linha == linha && it.dia == 0 }?.horaSaida ?: "00:00"

            Row {
                // Coluna Hora — não editável diretamente, abre o seletor
                CelulaHoraGrade(
                    texto = "$horaEntrada - $horaSaida",
                    isLightMode = isLightMode,
                    onClick = { onEditarHora(linha) }
                )

                // Colunas de disciplina (dia 1..6)
                for (dia in 1..6) {
                    val disciplina = celulas.find { it.linha == linha && it.dia == dia }?.disciplina ?: ""
                    val emCurso = dia + 1 == diaAtual && isCurrentTime(horarioAtual, horaEntrada, horaSaida)
                    CelulaDisciplinaGrade(
                        valorInicial = disciplina,
                        isLightMode = isLightMode,
                        destacada = emCurso,
                        onValorConfirmado = { texto -> onEditarDisciplina(linha, dia, texto) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CelulaHoraGrade(texto: String, isLightMode: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(120.dp)
            .border(1.dp, if (isLightMode) Color.LightGray else Color.DarkGray)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = if (isLightMode) Color.Black else Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
    // Área clicável sobreposta (Box acima só estiliza; o clique fica no wrapper abaixo)
}

@Composable
private fun CelulaDisciplinaGrade(
    valorInicial: String,
    isLightMode: Boolean,
    destacada: Boolean,
    onValorConfirmado: (String) -> Unit
) {
    var texto by remember(valorInicial) { mutableStateOf(valorInicial) }
    val corFundo = when {
        destacada -> LARANJA_ATUAL
        else -> Color.Transparent
    }
    val corTexto = if (isLightMode) Color.Black else Color.White

    OutlinedTextField(
        value = texto,
        onValueChange = { texto = it },
        modifier = Modifier
            .width(120.dp)
            .background(corFundo),
        textStyle = androidx.compose.ui.text.TextStyle(
            color = corTexto,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontWeight = FontWeight.Bold
        ),
        singleLine = true
    )

    LaunchedEffect(texto) {
        // Equivalente ao setOnFocusChangeListener(!hasFocus) do original:
        // aqui gravamos com debounce simples ao parar de digitar.
        kotlinx.coroutines.delay(600)
        if (texto != valorInicial) onValorConfirmado(texto)
    }
}

// =========================================================================
// SELETOR DE HORA (substitui os 2 diálogos custom_time_picker/saida com NumberPicker)
// =========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeletorHoraEntradaSaida(
    horaEntradaInicial: String,
    horaSaidaInicial: String,
    onConfirmar: (horaEntrada: String, horaSaida: String) -> Unit,
    onCancelar: () -> Unit
) {
    var etapa by remember { mutableStateOf(0) } // 0 = entrada, 1 = saída
    var horaEntrada by remember { mutableStateOf(horaEntradaInicial) }

    val (hE, mE) = horaEntradaInicial.split(":").let {
        (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1)?.toIntOrNull() ?: 0)
    }
    val (hS, mS) = horaSaidaInicial.split(":").let {
        (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    val stateEntrada = rememberTimePickerState(initialHour = hE, initialMinute = mE, is24Hour = true)
    val stateSaida = rememberTimePickerState(initialHour = hS, initialMinute = mS, is24Hour = true)

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (etapa == 0) "Hora de entrada" else "Hora de saída") },
        text = {
            if (etapa == 0) TimePicker(state = stateEntrada) else TimePicker(state = stateSaida)
        },
        confirmButton = {
            TextButton(onClick = {
                if (etapa == 0) {
                    horaEntrada = String.format("%02d:%02d", stateEntrada.hour, stateEntrada.minute)
                    etapa = 1
                } else {
                    val horaSaida = String.format("%02d:%02d", stateSaida.hour, stateSaida.minute)
                    onConfirmar(horaEntrada, horaSaida)
                }
            }) { Text(if (etapa == 0) "Seguinte" else "OK") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

// =========================================================================
// CARREGAMENTO / GRAVAÇÃO (usa o HorarioHelper existente, sem alterar)
// =========================================================================

private fun carregarCelulas(dbHelper: HorarioHelper, turmaId: Long): List<CelulaHorario> {
    return dbHelper.getHorario(turmaId).map {
        CelulaHorario(
            linha = it.linha,
            dia = it.dia,
            horaEntrada = it.horaEntrada.toString(),
            horaSaida = it.horaSaida,
            disciplina = it.disciplina ?: ""
        )
    }
}

private fun aplicarHorario(dbHelper: HorarioHelper, turmaId: Long, horario: Map<Pair<Int, Int>, String>) {
    horario.forEach { (key, valor) ->
        val (linha, dia) = key
        if (dia == 0) {
            val p = valor.split("-").map { it.trim() }
            dbHelper.addHorario(
                turmaId, linha, 0,
                p.getOrElse(0) { "00:00" },
                p.getOrElse(1) { "00:00" },
                null
            )
        } else {
            val h = dbHelper.getHorario(turmaId).find { it.linha == linha && it.dia == 0 }
            dbHelper.addHorario(
                turmaId, linha, dia,
                h?.horaEntrada ?: "00:00",
                h?.horaSaida ?: "00:00",
                valor
            )
        }
    }
}

private fun isCurrentTime(current: String, start: String, end: String): Boolean {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return try {
        fmt.parse(current)!! in fmt.parse(start)!!..fmt.parse(end)!!
    } catch (e: Exception) {
        false
    }
}

// =========================================================================
// GEMINI — SCAN DE HORÁRIO (mesma lógica/prompt do original)
// =========================================================================

private val httpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()
}

private fun uriParaBase64(context: Context, uri: Uri): String {
    val bmp = BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri)!!)
    val red: Bitmap = if (bmp.width > 2048) {
        val r = 2048f / bmp.width
        Bitmap.createScaledBitmap(bmp, 2048, (bmp.height * r).toInt(), true)
    } else bmp
    val out = ByteArrayOutputStream()
    red.compress(Bitmap.CompressFormat.JPEG, 90, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

private fun temInternet(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun chamarGeminiHorario(context: Context, base64Image: String): Map<Pair<Int, Int>, String> {
    if (!temInternet(context)) throw Exception("Sem ligação à internet")

    val apiKey = BuildConfig.GOOGLE_CLOUD_VISION_API_KEY

    val prompt = """
        Esta imagem contém uma tabela de horário escolar semanal.
        A tabela tem exactamente estas colunas nesta ordem:
        Hora (entrada e saída), 2ªFeira, 3ªFeira, 4ªFeira, 5ªFeira, 6ªFeira, Sábado.

        IMPORTANTE: Extrai TODAS as linhas da tabela, sem excepção.
        A tabela pode ter entre 1 e 15 linhas — extrai todas sem parar.

        Formato obrigatório para cada linha:
        LINHA|HH:mm|HH:mm|disciplina2|disciplina3|disciplina4|disciplina5|disciplina6|disciplina7

        Onde:
        - Primeiro HH:mm = hora de entrada
        - Segundo HH:mm = hora de saída
        - disciplina2 a disciplina7 = matéria de cada dia (vazio se não houver)

        Regras OBRIGATÓRIAS:
        - Responde com TODAS as linhas da tabela — não saltes nenhuma
        - Se a célula estiver vazia, deixa em branco entre os pipes
        - Se a hora estiver no formato 07:00 - 07:50, separa em 07:00 e 07:50
        - Responde APENAS as linhas começadas por LINHA| sem mais nada
        - Sem cabeçalho, sem explicações, sem JSON, sem texto extra
    """.trimIndent()

    val body = JSONObject().apply {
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

    val resp = httpClient.newCall(
        Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3-flash-preview:generateContent?key=$apiKey")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
    ).execute()

    if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")

    val texto = JSONObject(resp.body!!.string())
        .getJSONArray("candidates").getJSONObject(0)
        .getJSONObject("content").getJSONArray("parts")
        .getJSONObject(0).getString("text")
        .trim()

    val resultado = mutableMapOf<Pair<Int, Int>, String>()
    var linhaIndex = 0

    texto.lines()
        .map { it.trim() }
        .filter { it.startsWith("LINHA|") }
        .forEach { linha ->
            val campos = linha.split("|")
            val entrada = campos.getOrElse(1) { "" }.trim()
            val saida = campos.getOrElse(2) { "" }.trim()

            if (entrada.isNotEmpty() && saida.isNotEmpty()) {
                resultado[Pair(linhaIndex, 0)] = "$entrada - $saida"
            }

            val mapDia = mapOf(3 to 1, 4 to 2, 5 to 3, 6 to 4, 7 to 5, 8 to 6)
            mapDia.forEach { (campoIdx, diaInterno) ->
                val disc = campos.getOrElse(campoIdx) { "" }.trim()
                if (disc.isNotEmpty()) {
                    resultado[Pair(linhaIndex, diaInterno)] = disc
                }
            }
            linhaIndex++
        }

    return resultado
}