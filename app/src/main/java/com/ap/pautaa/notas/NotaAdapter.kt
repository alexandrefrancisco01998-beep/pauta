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
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Aluno
import com.ap.pautaa.CircularProgressView
import com.ap.pautaa.R
import kotlinx.coroutines.*
import java.text.DecimalFormat
import kotlin.math.round

/**
 * Cada item mostra SEMPRE todas as colunas — sem expand/collapse.
 *
 * Estrutura de cada linha:
 * [Nº 52dp] [Nome 200dp] [ACS1..MT × 3 trimestres = 18 × 70dp] [MF 70dp]
 *
 * Loading é feito na Activity — o adapter só aparece depois do cache pronto.
 */
class NotaAdapter(
    private val context: Context,
    private val alunos: List<Aluno>,
    private val cache: NotasCache,
    private val disciplinaId: Long,
    private val scope: CoroutineScope,
    private val onResumoClick: (Aluno) -> Unit,
    private val onMTAtualizada: (alunoId: Long, nome: String, trimestre: Int, mt: Float?) -> Unit
) : RecyclerView.Adapter<NotaAdapter.VH>() {

    private val fmt          = DecimalFormat("#0.0")
    private val debounceJobs = HashMap<Long, Job>()
    private val watcherMap   = HashMap<View, TextWatcher>()

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density + 0.5f).toInt()

    val W_NUM  get() = dp(52)
    val W_NOME get() = dp(200)
    val W_CELL get() = dp(70)
    val H_ROW  get() = dp(52)

    // ────────────────────────────────────────────────────────────────
    // VIEWHOLDER
    // ────────────────────────────────────────────────────────────────
    inner class VH(val root: LinearLayout) : RecyclerView.ViewHolder(root) {

        val progressView : CircularProgressView
        val numeroTv     : TextView
        val nomeTv       : TextView
        val mediaFinalTv : TextView
        val campos       : Array<View>
        val editTexts    : Array<EditText?>

        init {
            root.orientation = LinearLayout.HORIZONTAL

            // ── Nº + CircularProgress ────────────────────────────────
            val numFrame = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(W_NUM, H_ROW)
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
            root.addView(numFrame)

            // ── Nome ─────────────────────────────────────────────────
            val nomeWrapper = LinearLayout(context).apply {
                orientation  = LinearLayout.HORIZONTAL
                gravity      = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(W_NOME, H_ROW)
                setBackgroundResource(R.drawable.border)
            }
            nomeTv = TextView(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.NORMAL)
                setPadding(dp(8), 0, dp(4), 0)
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 14f
                maxLines  = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            nomeWrapper.addView(nomeTv)
            root.addView(nomeWrapper)

            // ── 18 campos sempre visíveis ────────────────────────────
            campos    = Array(18) { View(context) }
            editTexts = arrayOfNulls(18)

            for (i in 0..17) {
                val isMacs = i == 3 || i == 9  || i == 15
                val isMt   = i == 5 || i == 11 || i == 17

                if (isMacs || isMt) {
                    val tv = TextView(context).apply {
                        gravity      = Gravity.CENTER
                        setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
                        setTextColor(ContextCompat.getColor(context, R.color.color_text))
                        textSize     = 13f
                        isSingleLine = true
                        setBackgroundResource(R.drawable.mediasbgborder)
                        layoutParams = LinearLayout.LayoutParams(W_CELL, H_ROW)
                    }
                    campos[i] = tv
                    root.addView(tv)
                } else {
                    val et = EditText(context).apply {
                        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                        gravity   = Gravity.CENTER
                        setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.NORMAL)
                        setPadding(dp(4), dp(8), dp(4), dp(8))
                        setTextColor(ContextCompat.getColor(context, R.color.color_text))
                        textSize = 13f
                        setBackgroundResource(R.drawable.border)
                        filters  = arrayOf(InputFilter.LengthFilter(4))
                        layoutParams = LinearLayout.LayoutParams(W_CELL, H_ROW)
                    }
                    campos[i]    = et
                    editTexts[i] = et
                    root.addView(et)
                }
            }

            // ── MF ───────────────────────────────────────────────────
            mediaFinalTv = TextView(context).apply {
                gravity = Gravity.CENTER
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
                setPadding(dp(4), 0, dp(4), 0)
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 13f
                setBackgroundResource(R.drawable.border)
                layoutParams = LinearLayout.LayoutParams(W_CELL, H_ROW)
            }
            root.addView(mediaFinalTv)

            // Click no Nº abre resumo
            numFrame.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) onResumoClick(alunos[pos])
            }
        }
    }

    // ────────────────────────────────────────────────────────────────
    // ADAPTER
    // ────────────────────────────────────────────────────────────────
    init { setHasStableIds(true) }
    override fun getItemId(pos: Int) = alunos[pos].id
    override fun getItemCount()      = alunos.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LinearLayout(context).apply {
            orientation  = LinearLayout.HORIZONTAL
            layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.WRAP_CONTENT,
                RecyclerView.LayoutParams.WRAP_CONTENT
            )
        }
    )

    override fun onBindViewHolder(vh: VH, position: Int) {
        val aluno = alunos[position]

        vh.root.setBackgroundColor(
            ContextCompat.getColor(
                context,
                if (position % 2 == 0) R.color.color_surface else R.color.color_background
            )
        )

        vh.numeroTv.text = (position + 1).toString()
        vh.nomeTv.text   = abreviarNome(aluno.nome ?: "")

        // Remove watchers antigos antes de preencher
        removerWatchers(vh)
        preencherCampos(vh, aluno)
        registarWatchers(vh, aluno)

        atualizarMediaFinal(vh, aluno)
        atualizarProgressBar(vh, aluno.id)
    }

    override fun onViewRecycled(vh: VH) {
        super.onViewRecycled(vh)
        removerWatchers(vh)
    }

    // ────────────────────────────────────────────────────────────────
    // PREENCHER — do cache, sem IO
    // ────────────────────────────────────────────────────────────────
    private fun preencherCampos(vh: VH, aluno: Aluno) {
        for (i in 0..17) {
            val valor  = cache.get(aluno.id, i)
            val isMacs = i == 3 || i == 9  || i == 15
            val isMt   = i == 5 || i == 11 || i == 17
            if (isMacs || isMt) {
                (vh.campos[i] as TextView).text = valor
            } else {
                val et = vh.editTexts[i] ?: continue
                et.tag = "filling"
                et.setText(valor)
                et.tag = null
            }
        }
    }

    // ────────────────────────────────────────────────────────────────
    // WATCHERS
    // ────────────────────────────────────────────────────────────────
    private fun registarWatchers(vh: VH, aluno: Aluno) {
        for (i in 0..17) {
            val et = vh.editTexts[i] ?: continue
            val w  = makeWatcher(vh, aluno, i)
            et.addTextChangedListener(w)
            watcherMap[et] = w
            et.setOnFocusChangeListener { v, hasFocus ->
                if (!hasFocus)
                    scope.launch {
                        cache.set(aluno.id, disciplinaId, i, (v as EditText).text.toString().trim())
                    }
            }
        }
    }

    private fun removerWatchers(vh: VH) {
        for (i in 0..17) {
            val et = vh.editTexts[i] ?: continue
            watcherMap.remove(et)?.let { et.removeTextChangedListener(it) }
            et.onFocusChangeListener = null
        }
    }

    private fun makeWatcher(vh: VH, aluno: Aluno, fi: Int): TextWatcher =
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (vh.editTexts[fi]?.tag == "filling") return
                val tri        = when { fi < 6 -> 1; fi < 12 -> 2; else -> 3 }
                val isACS      = when (tri) { 1->fi in 0..2; 2->fi in 6..8;  3->fi in 12..14; else->false }
                val isMACSouAP = when (tri) { 1->fi in 3..4; 2->fi in 9..10; 3->fi in 15..16; else->false }
                if (isACS)      calcularMACS(vh, aluno.id, tri)
                if (isMACSouAP) calcularMT(vh, aluno, tri)
                atualizarMediaFinal(vh, aluno)
                atualizarProgressBar(vh, aluno.id)
                debounceJobs[aluno.id]?.cancel()
                debounceJobs[aluno.id] = scope.launch {
                    delay(600L)
                    cache.set(aluno.id, disciplinaId, fi, s.toString().trim())
                }
            }
        }

    // ────────────────────────────────────────────────────────────────
    // CÁLCULOS
    // ────────────────────────────────────────────────────────────────
    private fun calcularMACS(vh: VH, alunoId: Long, tri: Int) {
        val base = (tri - 1) * 6
        val vals = listOf(0, 1, 2).mapNotNull { o ->
            vh.editTexts[base + o]?.text?.toString()?.replace(",", ".")?.toFloatOrNull()
        }
        val res = if (vals.isNotEmpty()) fmt.format(vals.average()) else ""
        (vh.campos[base + 3] as TextView).text = res
        scope.launch { cache.set(alunoId, disciplinaId, base + 3, res) }
    }

    private fun calcularMT(vh: VH, aluno: Aluno, tri: Int) {
        val base    = (tri - 1) * 6
        val macsStr = (vh.campos[base + 3] as TextView).text.toString().trim()
        val apStr   = vh.editTexts[base + 4]?.text?.toString()?.trim() ?: ""
        if (macsStr.isEmpty() && apStr.isEmpty()) {
            (vh.campos[base + 5] as TextView).text = ""
            scope.launch {
                cache.set(aluno.id, disciplinaId, base + 5, "")
                onMTAtualizada(aluno.id, aluno.nome, tri, null)
            }
            return
        }
        val macs  = macsStr.replace(",", ".").toFloatOrNull() ?: 0f
        val ap    = apStr.replace(",", ".").toFloatOrNull() ?: 0f
        val mt    = round((macs * 2f + ap) / 3f).toFloat()
        val mtStr = fmt.format(mt)
        (vh.campos[base + 5] as TextView).text = mtStr
        scope.launch {
            cache.set(aluno.id, disciplinaId, base + 5, mtStr)
            onMTAtualizada(aluno.id, aluno.nome, tri, mt)
        }
    }

    private fun atualizarMediaFinal(vh: VH, aluno: Aluno) {
        val vals = listOf(5, 11, 17).mapNotNull { idx ->
            val v = (vh.campos[idx] as? TextView)?.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: cache.get(aluno.id, idx).takeIf { it.isNotEmpty() }
            v?.replace(",", ".")?.toFloatOrNull()
        }
        vh.mediaFinalTv.text = if (vals.isNotEmpty()) fmt.format(round(vals.average())) else "-"
    }

    private fun atualizarProgressBar(vh: VH, alunoId: Long) {
        val rel = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        val pre = rel.count { idx ->
            ((vh.editTexts[idx]?.text?.toString()?.trim()) ?: cache.get(alunoId, idx)).isNotEmpty()
        }
        vh.progressView.setProgress(pre.toFloat(), rel.size.toFloat())
    }

    // ────────────────────────────────────────────────────────────────
    // UTILS
    // ────────────────────────────────────────────────────────────────
    private fun abreviarNome(nome: String): String {
        val p = nome.trim().split("\\s+".toRegex())
        return when {
            p.size <= 2 -> nome
            else -> "${p.first()} ${p.subList(1, p.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }} ${p.last()}"
        }
    }
}