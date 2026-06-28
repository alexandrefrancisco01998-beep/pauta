package com.ap.pautaa

import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import java.text.DecimalFormat

class NotaResumoDialog(
    context: Context,
    private val aluno: Aluno,
    private val notasMap: Map<Int, String>,
    private val mediaFormatada: DecimalFormat
) : Dialog(context) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.setBackgroundDrawableResource(R.color.color_transparent)
        setContentView(buildView())
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.95).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun buildView(): LinearLayout {
        val dp = { v: Int -> (v * context.resources.displayMetrics.density + 0.5f).toInt() }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(14), dp(12), dp(16))
            setBackgroundResource(R.drawable.rounded_white_bg)
        }

        // Título
        root.addView(TextView(context).apply {
            text = aluno.nome ?: "—"
            gravity = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 15f
            setPadding(0, 0, 0, dp(12))
            maxLines = 2
        })

        // ScrollView horizontal para a tabela não sair do ecrã
        val hsv = HorizontalScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isHorizontalScrollBarEnabled = false
        }

        val tabela = TableLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            // NÃO usar isStretchAllColumns — colunas têm largura fixa
        }

        // ── Cabeçalho ────────────────────────────────────────────────
        val cabRow = TableRow(context)
        cabRow.addView(cab("Campo",  dp, dp(80)))
        cabRow.addView(cab("1º Tri", dp, dp(65)))
        cabRow.addView(cab("2º Tri", dp, dp(65)))
        cabRow.addView(cab("3º Tri", dp, dp(65)))
        cabRow.addView(cab("Média",  dp, dp(65)))
        tabela.addView(cabRow)

        // ── Dados por campo ──────────────────────────────────────────
        // Índices: trimestre 1 → 0-5, trimestre 2 → 6-11, trimestre 3 → 12-17
        // 0,1,2=ACS  3=MACS  4=AT  5=MT  (por trimestre)
        val linhas = listOf(
            Triple("1ºACS", listOf(0,  6,  12), false),
            Triple("2ºACS", listOf(1,  7,  13), false),
            Triple("3ºACS", listOf(2,  8,  14), false),
            Triple("MACS",  listOf(3,  9,  15), true),
            Triple("AT",    listOf(4,  10, 16), false),
            Triple("MT",    listOf(5,  11, 17), true),
        )

        linhas.forEachIndexed { rowIdx, (label, indices, negrito) ->
            val row = TableRow(context)
            val isAlternado = rowIdx % 2 == 0

            row.addView(rotulo(label, dp, dp(80), negrito))

            val v1 = notasMap[indices[0]] ?: ""
            val v2 = notasMap[indices[1]] ?: ""
            val v3 = notasMap[indices[2]] ?: ""

            listOf(v1, v2, v3).forEach { v ->
                row.addView(valor(v, dp, dp(65), negrito, isAlternado))
            }

            // Média da linha (só para MACS e MT faz sentido mostrar)
            val media = mediaDe(v1, v2, v3)
            row.addView(valor(media, dp, dp(65), bold = true, alternado = isAlternado))

            tabela.addView(row)
        }

        hsv.addView(tabela)
        root.addView(hsv)

        // Botão fechar
        root.addView(TextView(context).apply {
            text = "Fechar"
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.color_text_secondary))
            textSize = 14f
            setPadding(0, dp(16), 0, dp(2))
            setOnClickListener { dismiss() }
        })

        return root
    }

    // ── Células ──────────────────────────────────────────────────────

    private fun cab(texto: String, dp: (Int) -> Int, largura: Int): TextView =
        TextView(context).apply {
            text = texto
            gravity = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 11f
            setPadding(dp(4), dp(8), dp(4), dp(8))
            setBackgroundResource(R.drawable.top)
            layoutParams = TableRow.LayoutParams(largura, TableRow.LayoutParams.WRAP_CONTENT)
        }

    private fun rotulo(texto: String, dp: (Int) -> Int, largura: Int, bold: Boolean): TextView =
        TextView(context).apply {
            text = texto
            gravity = Gravity.CENTER_VERTICAL
            setTypeface(
                ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold),
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 12f
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setBackgroundResource(R.drawable.pottom)
            layoutParams = TableRow.LayoutParams(largura, TableRow.LayoutParams.WRAP_CONTENT)
        }

    private fun valor(
        valor: String, dp: (Int) -> Int, largura: Int,
        bold: Boolean = false, alternado: Boolean = false
    ): TextView =
        TextView(context).apply {
            text = valor.ifEmpty { "—" }
            gravity = Gravity.CENTER
            setTypeface(
                ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold),
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 12f
            setPadding(dp(4), dp(10), dp(4), dp(10))
            setBackgroundResource(if (bold) R.drawable.mediasbgborder else R.drawable.border)
            layoutParams = TableRow.LayoutParams(largura, TableRow.LayoutParams.WRAP_CONTENT)
        }

    // ── Cálculo ──────────────────────────────────────────────────────
    private fun mediaDe(v1: String, v2: String, v3: String): String {
        val vals = listOf(v1, v2, v3).mapNotNull { it.replace(",", ".").toFloatOrNull() }
        return if (vals.isNotEmpty()) mediaFormatada.format(vals.average()) else "—"
    }
}