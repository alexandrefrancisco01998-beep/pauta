package com.ap.pautaa.horario

import com.ap.pautaa.configuracoes.BaseActivity
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.BuildConfig
import com.ap.pautaa.HorarioHelper
import com.ap.pautaa.R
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
import java.util.*
import java.util.concurrent.TimeUnit

class HorarioActivity : BaseActivity() {

    //  Estado 
    private lateinit var tableLayout: TableLayout
    private lateinit var dbHelper: HorarioHelper
    private var turmaId: Long = -1
    private var alunoNome: String = ""
    private var fotoUri: Uri? = null

    //  HTTP 
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }

    //  Launchers 
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) fotoUri?.let { processarHorarioComGemini(it) }
        else Toast.makeText(this, getString(R.string.foto_cancelada), Toast.LENGTH_SHORT).show()
    }

    private val galeriaLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) processarHorarioComGemini(uri)
        else Toast.makeText(this, getString(R.string.galeria_cancelada), Toast.LENGTH_SHORT).show()
    }

    //  onCreate 
    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_horario)

        tableLayout = findViewById(R.id.tableLayout)
        dbHelper    = HorarioHelper(this)

        turmaId = intent.getLongExtra("TURMA_ID", -1)
        if (turmaId == -1L) {
            Toast.makeText(this, getString(R.string.turma_invalida), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        alunoNome = intent.getStringExtra("alunonome") ?: ""
        findViewById<TextView>(R.id.ass).text = alunoNome

        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO
        changeStatusBarColor(isLightMode)
        changeBackground(isLightMode)

        rebuildHorarioTable()
        actualizarBotaoLembretes()

        findViewById<View>(R.id.btnScanHorario).setOnClickListener { mostrarDialogFonte() }

        findViewById<View>(R.id.btnLembretes).setOnClickListener {
            if (LembretePrefs.isActivo(this, turmaId)) confirmarDesactivar()
            else ativarLembretesAutomaticos()
        }
    }

    // =========================================================================
    // LEMBRETES AUTOMÁTICOS
    // =========================================================================

    private fun ativarLembretesAutomaticos() {
        LembretePrefs.setActivo(this, turmaId, true)
        LembreteDiarioScheduler.agendar(this, turmaId)
        actualizarBotaoLembretes()
        Toast.makeText(this, getString(R.string.lembretes_activados), Toast.LENGTH_SHORT).show()
        pedirIgnorarBateria()
    }

    private fun pedirIgnorarBateria() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.alarmes_mais_fiaveis))
            .setMessage(
                "Para garantir que os lembretes tocam sempre na hora certa, " +
                        "permita que o Pautaa funcione sem restrições de bateria.\n\n" +
                        "No ecrã seguinte, seleccione \"Não optimizar\"."
            )
            .setPositiveButton("Permitir") { _, _ ->
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
            .setNegativeButton(getString(R.string.agora_nao), null)
            .show()
    }

    private fun confirmarDesactivar() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.desactivar_lembretes))
            .setMessage(getString(R.string.pretende_desactivar_os_lembretes_automaticos_para))
            .setPositiveButton("Desactivar") { _, _ ->
                LembretePrefs.setActivo(this, turmaId, false)
                LembreteDiarioScheduler.cancelar(this, turmaId)
                actualizarBotaoLembretes()
                Toast.makeText(this, getString(R.string.lembretes_desactivados), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun actualizarBotaoLembretes() {
        val btn    = findViewById<TextView>(R.id.btnLembretes)
        val activo = LembretePrefs.isActivo(this, turmaId)

        val icone = if (activo) R.drawable.ic_launcher_foreground else R.drawable.ic_mic_off
        btn.setCompoundDrawablesWithIntrinsicBounds(icone, 0, 0, 0)
        btn.compoundDrawablePadding = 12
        btn.text = if (activo) "  Sino: ATIVADO" else "  Sino: DESATIVADO"
    }

    // =========================================================================
    // GEMINI — SCAN DE HORÁRIO
    // =========================================================================

    private fun mostrarDialogFonte() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.reconhecer_horario))
            .setItems(arrayOf("Tirar foto", "Escolher da galeria")) { _, which ->
                if (which == 0) abrirCamera() else galeriaLauncher.launch("image/*")
            }.show()
    }

    private fun abrirCamera() {
        val fotoFile = File(cacheDir, "horario_${System.currentTimeMillis()}.jpg")
        fotoUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", fotoFile)
        cameraLauncher.launch(fotoUri)
    }

    private fun processarHorarioComGemini(uri: Uri) {
        if (!temInternet()) {
            Toast.makeText(this, getString(R.string.sem_ligacao_a_internet), Toast.LENGTH_SHORT).show()
            return
        }
        val progress = AlertDialog.Builder(this)
            .setView(ProgressBar(this).apply { setPadding(60, 60, 60, 60) })
            .setMessage(getString(R.string.a_reconhecer_horario))
            .setCancelable(false).create()
        progress.show()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val horario = chamarGeminiHorario(uriParaBase64(uri))
                withContext(Dispatchers.Main) {
                    progress.dismiss()
                    if (horario.isEmpty())
                        Toast.makeText(this@HorarioActivity,
                            "Nenhum dado reconhecido. Verifica a qualidade da foto.",
                            Toast.LENGTH_LONG).show()
                    else confirmarEAplicarHorario(horario)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progress.dismiss()
                    Toast.makeText(this@HorarioActivity,
                        "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    //  Gemini: texto simples pipe-separated 
    private fun chamarGeminiHorario(base64Image: String): Map<Pair<Int, Int>, String> {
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
            
            Exemplos:
            LINHA|07:00|07:50|M, P|M, P|M, P|M, P|M, P|F
            LINHA|08:00|08:50|Q, G|M, P|M, F|Q, G|M, P|B
            LINHA|09:00|09:50|M|H|M|H|M|I
            LINHA|10:00|10:50|P|P|M, P|F|E|
            LINHA|11:00|12:50|M|M|M, G|G|M, P|
            LINHA|12:00|13:50|M, P|P|M|M, P|Q, G|
            LINHA|13:00|14:50|M|P|P|M, P|B|
            LINHA|15:00|15:50|M, P|M, G|P|E|I|
            LINHA|16:00|16:50|Q, G|M|M|E||
            LINHA|17:00|17:50|M, P||||B|
            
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

        //  Parse do formato LINHA|... 
        val resultado  = mutableMapOf<Pair<Int, Int>, String>()
        var linhaIndex = 0

        texto.lines()
            .map { it.trim() }
            .filter { it.startsWith("LINHA|") }
            .forEach { linha ->
                val campos  = linha.split("|")
                val entrada = campos.getOrElse(1) { "" }.trim()
                val saida   = campos.getOrElse(2) { "" }.trim()

                if (entrada.isNotEmpty() && saida.isNotEmpty()) {
                    resultado[Pair(linhaIndex, 0)] = "$entrada - $saida"
                }

                // dia interno: 1=2ªFeira … 6=Sábado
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

    private fun confirmarEAplicarHorario(horario: Map<Pair<Int, Int>, String>) {
        val totalLinhas = horario.keys.map { it.first }.distinct().size
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.horario_reconhecido))
            .setMessage("Foram reconhecidas $totalLinhas linhas.\nSubstituir o horário actual?")
            .setPositiveButton("Substituir") { _, _ -> aplicarHorario(horario) }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun aplicarHorario(horario: Map<Pair<Int, Int>, String>) {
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
                    h?.horaSaida   ?: "00:00",
                    valor
                )
            }
        }
        rebuildHorarioTable()
        Toast.makeText(this, getString(R.string.horario_importado_com_sucesso), Toast.LENGTH_SHORT).show()
    }

    // =========================================================================
    // TABELA — linhas dinâmicas
    // =========================================================================

    private fun rebuildHorarioTable() {
        tableLayout.removeAllViews()
        val diasSemana = listOf("Hora","2ª Feira","3ª Feira","4ª Feira","5ª Feira","6ª Feira","Sábado")
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO

        // Cabeçalho
        val headerRow = TableRow(this)
        diasSemana.forEach { dia ->
            headerRow.addView(TextView(this).apply {
                text = dia; setPadding(16,16,16,16); gravity = Gravity.CENTER
                textSize = 18f; setTextColor(Color.WHITE)
                typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
                setBackgroundColor(Color.parseColor("#16a085")); width = 250
            })
        }
        tableLayout.addView(headerRow)

        val horariosSalvos = dbHelper.getHorario(turmaId)
        val horarioAtual   = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val diaAtual       = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)

        val totalLinhas = maxOf(
            8,
            horariosSalvos.maxOfOrNull { it.linha + 1 } ?: 8
        )

        repeat(totalLinhas) { linha ->
            val tableRow         = TableRow(this)
            val horarioSalvo     = horariosSalvos.find { it.linha == linha && it.dia == 0 }
            val horaEntradaSalva = horarioSalvo?.horaEntrada ?: "00:00"
            val horaSaidaSalva   = horarioSalvo?.horaSaida   ?: "00:00"

            //  Coluna Hora 
            tableRow.addView(EditText(this).apply {
                setText("$horaEntradaSalva - $horaSaidaSalva")
                hint = "HH:mm - HH:mm"; setPadding(16,16,16,16); gravity = Gravity.CENTER
                isFocusable = false; isCursorVisible = false
                setBackgroundResource(if (isLightMode) R.drawable.border else R.drawable.border2)
                typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
                textSize = 18f; setHintTextColor(Color.GRAY)

                setOnClickListener {
                    val p  = text.toString().split("-").map { it.trim() }
                    val hE = p.getOrNull(0)?.split(":")?.getOrNull(0)?.toIntOrNull() ?: 0
                    val mE = p.getOrNull(0)?.split(":")?.getOrNull(1)?.toIntOrNull() ?: 0

                    val dv1  = layoutInflater.inflate(R.layout.custom_time_picker, null)
                    val npH1 = dv1.findViewById<NumberPicker>(R.id.npHoraEntrada).also {
                        it.minValue = 0; it.maxValue = 23; it.value = hE }
                    val npM1 = dv1.findViewById<NumberPicker>(R.id.npMinutoEntrada).also {
                        it.minValue = 0; it.maxValue = 59; it.value = mE }
                    val d1   = AlertDialog.Builder(this@HorarioActivity).setView(dv1).create()
                    dv1.findViewById<Button>(R.id.btnCancelar).setOnClickListener { d1.dismiss() }
                    dv1.findViewById<Button>(R.id.btnOk).setOnClickListener {
                        val horaE = String.format("%02d:%02d", npH1.value, npM1.value)
                        d1.dismiss()

                        val hS = p.getOrNull(1)?.split(":")?.getOrNull(0)?.toIntOrNull() ?: 0
                        val mS = p.getOrNull(1)?.split(":")?.getOrNull(1)?.toIntOrNull() ?: 0
                        val dv2  = layoutInflater.inflate(R.layout.saida, null)
                        val npH2 = dv2.findViewById<NumberPicker>(R.id.npHoraEntrada).also {
                            it.minValue = 0; it.maxValue = 23; it.value = hS }
                        val npM2 = dv2.findViewById<NumberPicker>(R.id.npMinutoEntrada).also {
                            it.minValue = 0; it.maxValue = 59; it.value = mS }
                        val d2   = AlertDialog.Builder(this@HorarioActivity).setView(dv2).create()
                        dv2.findViewById<Button>(R.id.btnCancelar).setOnClickListener { d2.dismiss() }
                        dv2.findViewById<Button>(R.id.btnOk).setOnClickListener {
                            val horaS = String.format("%02d:%02d", npH2.value, npM2.value)
                            setText("$horaE - $horaS")
                            dbHelper.addHorario(turmaId, linha, 0, horaE, horaS, null)
                            d2.dismiss()
                        }
                        d2.show()
                    }
                    d1.show()
                }
            })

            //  Colunas disciplinas 
            for (dia in 1..6) {
                val disc = horariosSalvos.find { it.linha == linha && it.dia == dia }?.disciplina
                tableRow.addView(EditText(this).apply {
                    setText(disc ?: ""); hint = ""; setPadding(16,16,16,16)
                    gravity = Gravity.CENTER; width = 250
                    if (isLightMode) {
                        setBackgroundResource(R.drawable.border); setTextColor(Color.BLACK)
                    } else {
                        setBackgroundResource(R.drawable.border2); setTextColor(Color.WHITE)
                    }
                    typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
                    textSize = 18f; setHintTextColor(Color.GRAY)

                    setOnFocusChangeListener { _, hasFocus ->
                        if (!hasFocus) dbHelper.addHorario(
                            turmaId, linha, dia,
                            horaEntradaSalva, horaSaidaSalva,
                            text.toString().trim()
                        )
                    }

                    if (dia + 1 == diaAtual && isCurrentTime(horarioAtual, horaEntradaSalva, horaSaidaSalva))
                        setBackgroundColor(Color.parseColor("#FFA500"))
                })
            }
            tableLayout.addView(tableRow)
        }
    }

    private fun isCurrentTime(current: String, start: String, end: String): Boolean {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return try { fmt.parse(current)!! in fmt.parse(start)!!..fmt.parse(end)!! }
        catch (e: Exception) { false }
    }

    // =========================================================================
    // UTILITÁRIOS
    // =========================================================================

    private fun uriParaBase64(uri: Uri): String {
        val bmp = BitmapFactory.decodeStream(contentResolver.openInputStream(uri)!!)
        val red = if (bmp.width > 2048) {
            val r = 2048f / bmp.width
            Bitmap.createScaledBitmap(bmp, 2048, (bmp.height * r).toInt(), true)
        } else bmp
        val out = ByteArrayOutputStream()
        red.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun temInternet(): Boolean {
        val cm   = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun changeStatusBarColor(isLightMode: Boolean) {
        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_surface)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary_dark)
            window.decorView.systemUiVisibility = 0
            findViewById<TextView>(R.id.t).setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            findViewById<TextView>(R.id.ass).setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        }
    }

    private fun changeBackground(isLightMode: Boolean) {
        findViewById<LinearLayout>(R.id.h).setBackgroundColor(
            ContextCompat.getColor(this, if (isLightMode) R.color.color_surface else R.color.color_primary_dark))
    }
}