
package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.view.View
import android.widget.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
class Objetivos : BaseActivity() {

    private lateinit var layoutFormulario: LinearLayout
    private lateinit var fragmentContainer: FrameLayout
    private lateinit var etTema: EditText
    private lateinit var spinnerNivel: Spinner
    private lateinit var etDisciplina: EditText
    private lateinit var btnGerar: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvLoading: TextView
    private lateinit var layoutLoading: LinearLayout

    // Chave API vem do BuildConfig (gerado automaticamente)
    private val API_KEY = BuildConfig.GEMINI_API_KEY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_objetivo)

        initViews()
        setupSpinner()
        setupClickListeners()
    }

    private fun initViews() {
        layoutFormulario = findViewById(R.id.layoutFormulario)
        fragmentContainer = findViewById(R.id.fragment_container)
        etTema = findViewById(R.id.etTema)
        spinnerNivel = findViewById(R.id.spinnerNivel)
        etDisciplina = findViewById(R.id.etDisciplina)
        btnGerar = findViewById(R.id.btnGerar)
        progressBar = findViewById(R.id.progressBar)
        tvLoading = findViewById(R.id.tvLoading)
        layoutLoading = findViewById(R.id.layoutLoading)
    }

    private fun setupSpinner() {
        val niveis = listOf(
            "Selecione o nível",
            "Ensino Primário (1ª-7ª classe)",
            "Ensino Secundário I (8ª-10ª classe)",
            "Ensino Secundário II (11ª-12ª classe)",
            "Ensino Superior"
        )

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, niveis)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerNivel.adapter = adapter
    }

    private fun setupClickListeners() {
        btnGerar.setOnClickListener {
            gerarObjetivos()
        }

        // Listener para voltar do fragment
        supportFragmentManager.addOnBackStackChangedListener {
            if (supportFragmentManager.backStackEntryCount == 0) {
                // Voltou para o formulário
                mostrarFormulario()
            }
        }
    }

    private fun gerarObjetivos() {
        val tema = etTema.text.toString().trim()
        val nivelPosition = spinnerNivel.selectedItemPosition
        val disciplina = etDisciplina.text.toString().trim()

        if (tema.isEmpty() || nivelPosition == 0 || disciplina.isEmpty()) {
            Toast.makeText(this, getString(R.string.por_favor_preencha_todos_os_campos), Toast.LENGTH_SHORT).show()
            return
        }

        val nivel = spinnerNivel.selectedItem.toString()

        // Mostrar loading
        showLoading(true)

        // Fazer chamada à API
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prompt = """
                    Crie objetivos educacionais para Moçambique usando a Taxonomia de Bloom:
                    
                    Tema: $tema
                    Nível: $nivel
                    Disciplina: $disciplina
                    
                    Crie 1 objetivo geral e 3 objetivos específicos nos domínios cognitivo, psicomotor e afetivo.
                    
                    Formato da resposta:
                    OBJETIVO GERAL:
                    [Nível Bloom] - [objetivo]
                    
                    OBJETIVOS ESPECÍFICOS:
                    1. [Domínio] - [objetivo específico 1]
                    2. [Domínio] - [objetivo específico 2] 
                    3. [Domínio] - [objetivo específico 3]
                    
                    Regras importantes:
                    - Use frases curtas e diretas (10 palavras)
                    - Comece sempre com verbos de ação
                    - Não use asteriscos, hashtags ou símbolos
                    - Adapte ao contexto moçambicano
                    - Varie entre domínio cognitivo, psicomotor e afetivo
                    - Use linguagem simples e clara
                """.trimIndent()

                val response = callGeminiAPI(prompt)

                withContext(Dispatchers.Main) {
                    showLoading(false)
                    if (response != null) {
                        val objetivos = processarResposta(response)
                        navegarParaResultados(tema, nivel, disciplina, objetivos)
                    } else {
                        Toast.makeText(this@Objetivos, getString(R.string.erro_ao_gerar_objetivos), Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    showLoading(false)
                    Toast.makeText(this@Objetivos, "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private suspend fun callGeminiAPI(prompt: String): String? {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$API_KEY")
            val connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true

            val requestBody = JSONObject().apply {
                put("contents", org.json.JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", org.json.JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", prompt)
                            })
                        })
                    })
                })
            }

            val writer = OutputStreamWriter(connection.outputStream)
            writer.write(requestBody.toString())
            writer.flush()
            writer.close()

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val response = reader.readText()
                reader.close()

                val jsonResponse = JSONObject(response)
                jsonResponse.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun processarResposta(texto: String): List<Objetivo> {
        val objetivos = mutableListOf<Objetivo>()
        val linhas = texto.split("\n").filter { it.trim().isNotEmpty() }

        var isObjetivoGeral = false
        var isObjetivosEspecificos = false

        for (linha in linhas) {
            val linhaTrim = linha.trim()

            when {
                linhaTrim.contains("OBJETIVO GERAL") -> {
                    isObjetivoGeral = true
                    isObjetivosEspecificos = false
                    continue
                }
                linhaTrim.contains("OBJETIVOS ESPECÍFICOS") -> {
                    isObjetivoGeral = false
                    isObjetivosEspecificos = true
                    continue
                }
                isObjetivoGeral && linhaTrim.isNotEmpty() && !linhaTrim.contains("OBJETIVO") -> {
                    val nivel = extrairNivelBloom(linhaTrim)
                    val objetivo = linhaTrim.replace(Regex("^\\[.?\\]\\s-?\\s*"), "")
                    objetivos.add(Objetivo("Objetivo Geral", objetivo, nivel, true))
                    isObjetivoGeral = false
                }
                isObjetivosEspecificos && linhaTrim.matches(Regex("^\\d+\\..*")) -> {
                    val nivel = extrairNivelBloom(linhaTrim)
                    val objetivo = linhaTrim.replace(Regex("^\\d+\\.\\s*"), "").replace(Regex("^\\[.?\\]\\s-?\\s*"), "")
                    objetivos.add(Objetivo("Objetivo Específico", objetivo, nivel, false))
                }
            }
        }

        return objetivos
    }

    private fun extrairNivelBloom(texto: String): String? {
        val regex = Regex("\\[(.*?)\\]")
        return regex.find(texto)?.groupValues?.get(1)
    }

    private fun navegarParaResultados(tema: String, nivel: String, disciplina: String, objetivos: List<Objetivo>) {
        val fragment = ResultadosObjetivosFragment.newInstance(tema, nivel, disciplina, objetivos)

        // Esconder formulário e mostrar fragment
        layoutFormulario.visibility = View.GONE
        fragmentContainer.visibility = View.VISIBLE

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .addToBackStack(null)
            .commit()
    }

    private fun mostrarFormulario() {
        layoutFormulario.visibility = View.VISIBLE
        fragmentContainer.visibility = View.GONE
    }

    private fun showLoading(show: Boolean) {
        layoutLoading.visibility = if (show) View.VISIBLE else View.GONE
        btnGerar.isEnabled = !show
        btnGerar.text = if (show) "Espere..." else " Escrever Objetivos"
    }

    override fun onBackPressed() {
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStack()
        } else {
            super.onBackPressed()
        }
    }
}

// Data class para objetivos
data class Objetivo(
    val tipo: String,
    val texto: String,
    val nivelBloom: String?,
    val isGeral: Boolean
) : java.io.Serializable
