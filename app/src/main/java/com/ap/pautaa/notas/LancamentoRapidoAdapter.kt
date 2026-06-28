package com.ap.pautaa.notas

import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Aluno
import com.ap.pautaa.CircularProgressView
import com.ap.pautaa.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import kotlin.math.round

// ════════════════════════════════════════════════════════════════════
// ADAPTER — usado tanto pelo LancamentoRapidoFragment
// ════════════════════════════════════════════════════════════════════
class LancamentoRapidoAdapter(
    private val context: Context,
    private val alunos: List<Aluno>,
    private val cache: NotasCache,
    private val base: Int,           // offset trimestre: 0, 6, 12
    private val campoOffset: Int,    // offset campo: 0,1,2,4
    private val disciplinaId: Long,
    private val fmt: DecimalFormat,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val onResumoClick: (Aluno) -> Unit,
    private val onSave: suspend (alunoId: Long, campo: Int, valor: String) -> Unit,
    private val onMTAtualizada: suspend (alunoId: Long, nome: String, mt: Float?) -> Unit
) : RecyclerView.Adapter<LancamentoRapidoAdapter.VH>() {

    private val debounceJobs = HashMap<Long, Job>()
    private val watcherMap   = HashMap<View, TextWatcher>()

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density + 0.5f).toInt()

    // índice real no Room = base + campoOffset
    private val campoReal get() = base + campoOffset

    inner class VH(val root: LinearLayout) : RecyclerView.ViewHolder(root) {
        val progressView : CircularProgressView
        val numeroTv     : TextView
        val nomeTv       : TextView
        val notaEt       : EditText

        init {
            root.orientation = LinearLayout.HORIZONTAL

            // ── Nº + progress ────────────────────────────────────────
            val numFrame = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                setBackgroundResource(R.drawable.border)
                isClickable = true; isFocusable = true
            }
            progressView = CircularProgressView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(32), dp(32)).apply {
                    gravity = Gravity.CENTER
                }
            }
            numeroTv = TextView(context).apply {
                gravity = Gravity.CENTER
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 13f
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ).apply { gravity = Gravity.CENTER }
            }
            numFrame.addView(progressView)
            numFrame.addView(numeroTv)
            numFrame.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) onResumoClick(alunos[pos])
            }
            root.addView(numFrame)

            // ── Nome ─────────────────────────────────────────────────
            nomeTv = TextView(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.NORMAL)
                setPadding(dp(8), 0, dp(4), 0)
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 14f
                maxLines  = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setBackgroundResource(R.drawable.border)
                layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
            }
            root.addView(nomeTv)

            // ── Campo de nota ─────────────────────────────────────────
            notaEt = EditText(context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                gravity   = Gravity.CENTER
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.NORMAL)
                setPadding(dp(4), dp(8), dp(4), dp(8))
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 14f
                setBackgroundResource(R.drawable.border)
                filters  = arrayOf(InputFilter.LengthFilter(4))
                layoutParams = LinearLayout.LayoutParams(dp(80), dp(52))
            }
            root.addView(notaEt)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LinearLayout(context).apply {
            orientation  = LinearLayout.HORIZONTAL
            layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT
            )
        }
    )

    override fun getItemCount() = alunos.size

    override fun onBindViewHolder(vh: VH, position: Int) {
        val aluno = alunos[position]

        vh.root.setBackgroundColor(
            ContextCompat.getColor(context,
                if (position % 2 == 0) R.color.color_surface else R.color.color_background)
        )

        vh.numeroTv.text = (position + 1).toString()
        vh.nomeTv.text   = abreviarNome(aluno.nome ?: "")

        // Remove watcher antigo
        watcherMap.remove(vh.notaEt)?.let { vh.notaEt.removeTextChangedListener(it) }

        // Preenche sem disparar watcher
        vh.notaEt.tag = "filling"
        vh.notaEt.setText(cache.get(aluno.id, campoReal))
        vh.notaEt.tag = null

        // Progress
        atualizarProgress(vh, aluno.id)

        // Regista watcher
        val w = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (vh.notaEt.tag == "filling") return
                val valor = s.toString().trim()

                // Debounce 600ms → salva + recalcula MACS e MT
                debounceJobs[aluno.id]?.cancel()
                debounceJobs[aluno.id] = scope.launch {
                    delay(600L)
                    onSave(aluno.id, campoReal, valor)
                    recalcularMACSeMT(aluno)
                }
                atualizarProgress(vh, aluno.id)
            }
        }
        vh.notaEt.addTextChangedListener(w)
        watcherMap[vh.notaEt] = w
    }

    override fun onViewRecycled(vh: VH) {
        super.onViewRecycled(vh)
        watcherMap.remove(vh.notaEt)?.let { vh.notaEt.removeTextChangedListener(it) }
    }

    // ── Recalcula MACS e MT depois de salvar ─────────────────────────
    private suspend fun recalcularMACSeMT(aluno: Aluno) {
        val acs1 = cache.get(aluno.id, base + 0).replace(",", ".").toFloatOrNull()
        val acs2 = cache.get(aluno.id, base + 1).replace(",", ".").toFloatOrNull()
        val acs3 = cache.get(aluno.id, base + 2).replace(",", ".").toFloatOrNull()
        val at   = cache.get(aluno.id, base + 4).replace(",", ".").toFloatOrNull()

        val acsVals = listOfNotNull(acs1, acs2, acs3)
        val macsStr = if (acsVals.isNotEmpty()) fmt.format(acsVals.average()) else ""
        onSave(aluno.id, base + 3, macsStr)

        val macs = macsStr.replace(",", ".").toFloatOrNull()
        if (macs != null || at != null) {
            val mt    = round(((macs ?: 0f) * 2f + (at ?: 0f)) / 3f).toFloat()
            val mtStr = fmt.format(mt)
            onSave(aluno.id, base + 5, mtStr)
            onMTAtualizada(aluno.id, aluno.nome, mt)
        } else {
            onSave(aluno.id, base + 5, "")
            onMTAtualizada(aluno.id, aluno.nome, null)
        }
    }

    // ── Progress — conta campos preenchidos nos 9 campos relevantes ──
    private fun atualizarProgress(vh: VH, alunoId: Long) {
        val relevantes = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        val preenchidos = relevantes.count { idx ->
            // usa valor do EditText se for o campo atual, senão do cache
            val valor = if (idx == campoReal) vh.notaEt.text.toString().trim()
            else cache.get(alunoId, idx)
            valor.isNotEmpty()
        }
        vh.progressView.setProgress(preenchidos.toFloat(), relevantes.size.toFloat())
    }

    private fun abreviarNome(nome: String): String {
        val p = nome.trim().split("\\s+".toRegex())
        return when {
            p.size <= 2 -> nome
            else -> "${p.first()} ${p.subList(1, p.size-1).joinToString(" ") { it.first().uppercaseChar()+"." }} ${p.last()}"
        }
    }
}