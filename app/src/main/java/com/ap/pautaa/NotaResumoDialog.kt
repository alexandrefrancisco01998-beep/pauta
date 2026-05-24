package com.ap.pautaa


import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import java.text.DecimalFormat

/**
 * Dialog de resumo individual do aluno.
 * Exibe uma tabela simples: NOME | 1ºTri | 2ºTri | 3ºTri | MÉDIA
 * conforme o esboço desenhado.
 *
 * Não depende de layout XML separado — construído programaticamente
 * para manter consistência com o restante da tela.
 */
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

        val root = buildView()
        setContentView(root)

        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun buildView(): LinearLayout {
        val dp = { v: Int -> (v * context.resources.displayMetrics.density + 0.5f).toInt() }

        // Container principal com fundo do drawable digas (o mesmo banner)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(20))
            setBackgroundResource(R.drawable.rounded_white_bg)
        }

        //  Título: nome do aluno 
        val titulo = TextView(context).apply {
            text = aluno.nome ?: "—"
            gravity = Gravity.CENTER
            setTypeface(
                ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold),
                Typeface.BOLD
            )
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 15f
            setPadding(0, 0, 0, dp(14))
            maxLines = 2
        }
        root.addView(titulo)

        //  Tabela 
        val tabela = TableLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isStretchAllColumns = true
        }

        // Cabeçalho
        val cabRow = TableRow(context)
        listOf("", "1º Tri", "2º Tri", "3º Tri", "Média").forEachIndexed { idx, label ->
            cabRow.addView(cabecalhoCell(label, dp, idx == 0))
        }
        tabela.addView(cabRow)

        // Linha MT
        val mtRow = TableRow(context)
        val mt1 = notasMap[5] ?: "—"
        val mt2 = notasMap[11] ?: "—"
        val mt3 = notasMap[17] ?: "—"
        mtRow.addView(rotuloCells("MT", dp))
        listOf(mt1, mt2, mt3).forEach { mtRow.addView(valorCell(it, dp)) }
        mtRow.addView(valorCell(mediaDe(mt1, mt2, mt3), dp, bold = true))
        tabela.addView(mtRow)

        root.addView(tabela)

        //  Botão fechar 
        val btnFechar = TextView(context).apply {
            text = "Fechar"
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.color_text_secondary))
            textSize = 14f
            setPadding(0, dp(18), 0, dp(4))
            setOnClickListener { dismiss() }
        }
        root.addView(btnFechar)

        return root
    }

    //  Helpers de célula 

    private fun cabecalhoCell(texto: String, dp: (Int) -> Int, isFirst: Boolean): TextView {
        return TextView(context).apply {
            text = texto
            gravity = Gravity.CENTER
            setTypeface(
                ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold),
                Typeface.BOLD
            )
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 12f
            setPadding(dp(4), dp(10), dp(4), dp(10))
            setBackgroundResource(if (isFirst) R.drawable.top else R.drawable.top)
        }
    }

    private fun rotuloCells(texto: String, dp: (Int) -> Int): TextView {
        return TextView(context).apply {
            text = texto
            gravity = Gravity.CENTER_VERTICAL
            setTypeface(
                ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold),
                Typeface.BOLD
            )
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 13f
            setPadding(dp(8), dp(12), dp(8), dp(12))
            setBackgroundResource(R.drawable.pottom)
        }
    }

    private fun valorCell(valor: String, dp: (Int) -> Int, bold: Boolean = false): TextView {
        return TextView(context).apply {
            text = if (valor.isEmpty()) "—" else valor
            gravity = Gravity.CENTER
            setTypeface(
                ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold),
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 13f
            setPadding(dp(4), dp(12), dp(4), dp(12))
            setBackgroundResource(R.drawable.border)
        }
    }

    //  Cálculo de média entre os trimestres preenchidos 
    private fun mediaDe(v1: String, v2: String, v3: String): String {
        var soma = 0f; var cnt = 0
        listOf(v1, v2, v3).forEach { v ->
            v.replace(",", ".").toFloatOrNull()?.let { soma += it; cnt++ }
        }
        return if (cnt > 0) mediaFormatada.format(soma / cnt) else "—"
    }
}