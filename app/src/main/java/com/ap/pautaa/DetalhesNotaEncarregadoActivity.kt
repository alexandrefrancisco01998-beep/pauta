package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.graphics.Color
import android.os.Bundle
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat


class DetalhesNotaEncarregadoActivity : BaseActivity() {

    private lateinit var txtAlunoInfo: TextView
    private lateinit var txtDisciplinaInfo: TextView
    private lateinit var tableNotas: TableLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhes_nota_encarregado)

        initializeViews()
        setupToolbar()
        carregarDados()
    }

    private fun initializeViews() {
        txtAlunoInfo = findViewById(R.id.txtAlunoInfo)
        txtDisciplinaInfo = findViewById(R.id.txtDisciplinaInfo)
        tableNotas = findViewById(R.id.tableNotas)
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = "Detalhes das Notas"
            setDisplayHomeAsUpEnabled(true)
        }
    }

    private fun carregarDados() {
        val alunoNome = intent.getStringExtra("aluno_nome") ?: ""
        val alunoNumero = intent.getIntExtra("aluno_numero", 0)
        val turmaNome = intent.getStringExtra("turma_nome") ?: ""
        val disciplinaNome = intent.getStringExtra("disciplina_nome") ?: ""
        val professor = intent.getStringExtra("disciplina_professor") ?: ""
        val notasArray = intent.getSerializableExtra("notas") as? ArrayList<Pair<String, String>>

        txtAlunoInfo.text = "$alunoNome (Nº $alunoNumero) - $turmaNome"
        txtDisciplinaInfo.text = "$disciplinaNome - Prof. $professor"

        if (notasArray != null) {
            montarTabelaNotas(notasArray)
        }
    }

    private fun montarTabelaNotas(notas: ArrayList<Pair<String, String>>) {
// Cabeçalho
        adicionarLinhaTabela(
            trimestre = "Trimestre",
            acs1 = "1ºACS",
            acs2 = "2ºACS",
            acs3 = "3ºACS",
            macs = "MACS",
            at = "AT",
            mt = "MT",
            isCabecalho = true
        )

        val notasMap = notas.associate { it.first to it.second }

// 1º Trimestre
        adicionarLinhaTabela(
            trimestre = "1º",
            acs1 = notasMap["campo_0"] ?: "-",
            acs2 = notasMap["campo_1"] ?: "-",
            acs3 = notasMap["campo_2"] ?: "-",
            macs = notasMap["campo_3"] ?: "-",
            at = notasMap["campo_4"] ?: "-",
            mt = notasMap["campo_5"] ?: "-",
            isCabecalho = false
        )

// 2º Trimestre
        adicionarLinhaTabela(
            trimestre = "2º",
            acs1 = notasMap["campo_6"] ?: "-",
            acs2 = notasMap["campo_7"] ?: "-",
            acs3 = notasMap["campo_8"] ?: "-",
            macs = notasMap["campo_9"] ?: "-",
            at = notasMap["campo_10"] ?: "-",
            mt = notasMap["campo_11"] ?: "-",
            isCabecalho = false
        )

// 3º Trimestre
        adicionarLinhaTabela(
            trimestre = "3º",
            acs1 = notasMap["campo_12"] ?: "-",
            acs2 = notasMap["campo_13"] ?: "-",
            acs3 = notasMap["campo_14"] ?: "-",
            macs = notasMap["campo_15"] ?: "-",
            at = notasMap["campo_16"] ?: "-",
            mt = notasMap["campo_17"] ?: "-",
            isCabecalho = false
        )

// Calcular média final
        val mt1 = notasMap["campo_5"]?.replace(",", ".")?.toFloatOrNull() ?: 0f
        val mt2 = notasMap["campo_11"]?.replace(",", ".")?.toFloatOrNull() ?: 0f
        val mt3 = notasMap["campo_17"]?.replace(",", ".")?.toFloatOrNull() ?: 0f

        var divisor = 0
        if (notasMap["campo_5"]?.isNotEmpty() == true) divisor++
        if (notasMap["campo_11"]?.isNotEmpty() == true) divisor++
        if (notasMap["campo_17"]?.isNotEmpty() == true) divisor++

        val mediaFinal = if (divisor > 0) {
            val media = (mt1 + mt2 + mt3) / divisor
            val arredondada = kotlin.math.round(media)
            arredondada.toInt().toString()
        } else {
            "-"
        }

// Linha de média final
        val rowMediaFinal = TableRow(this)
        rowMediaFinal.setPadding(0, 16, 0, 8)

        val txtMediaLabel = TextView(this).apply {
            text = "MÉDIA FINAL:"
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = android.view.Gravity.END
            setPadding(8, 8, 8, 8)
            layoutParams = TableRow.LayoutParams(
                dpToPx(340),
                TableRow.LayoutParams.WRAP_CONTENT
            )
        }

        val txtMediaValor = TextView(this).apply {
            text = mediaFinal
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = android.view.Gravity.CENTER
            setPadding(8, 8, 8, 8)
            layoutParams = TableRow.LayoutParams(
                dpToPx(105),
                TableRow.LayoutParams.WRAP_CONTENT
            )

            val cor = if (mediaFinal != "-") {
                val valor = mediaFinal.toFloatOrNull() ?: 0f
                if (valor < 10f) Color.RED else Color.rgb(0, 128, 0)
            } else {
                Color.BLACK
            }
            setTextColor(cor)
        }

        rowMediaFinal.addView(txtMediaLabel)
        rowMediaFinal.addView(txtMediaValor)
        tableNotas.addView(rowMediaFinal)
    }

    private fun adicionarLinhaTabela(
        trimestre: String,
        acs1: String,
        acs2: String,
        acs3: String,
        macs: String,
        at: String,
        mt: String,
        isCabecalho: Boolean
    ) {
        val row = TableRow(this)
        row.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.WRAP_CONTENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        val valores = listOf(trimestre, acs1, acs2, acs3, macs, at, mt)

        for ((index, valor) in valores.withIndex()) {
            val textView = TextView(this).apply {
                text = valor
                gravity = android.view.Gravity.CENTER
                textSize = if (isCabecalho) 14f else 14f
                setPadding(12, 12, 12, 12)

                if (isCabecalho) {
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setBackgroundColor(ContextCompat.getColor(context, R.color.color_accent))
                    setTextColor(Color.WHITE)
                } else {
                    setBackgroundResource(R.drawable.border)
                    setTextColor(Color.BLACK)
                    if (index == 4 || index == 6) {
                        setTypeface(null, android.graphics.Typeface.BOLD)
                    }
                }

// Usar larguras fixas em dp
                val larguraDp = when (index) {
                    0 -> 50   // Trimestre
                    1, 2, 3 -> 65  // ACS
                    4 -> 70   // MACS
                    5 -> 50   // AT
                    6 -> 55   // MT
                    else -> 60
                }

                layoutParams = TableRow.LayoutParams(
                    dpToPx(larguraDp),
                    TableRow.LayoutParams.WRAP_CONTENT
                )
            }
            row.addView(textView)
        }

        row.setPadding(0, 2, 0, 2)
        tableNotas.addView(row)
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}

