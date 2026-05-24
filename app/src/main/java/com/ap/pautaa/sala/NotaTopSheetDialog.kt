package com.ap.pautaa.sala

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.*
import androidx.core.content.ContextCompat

import com.ap.pautaa.R
import com.ap.pautaa.TopSheetProgressView
import com.itextpdf.text.factories.GreekAlphabetFactory.getString

class NotaTopSheetDialog(
    context: Context,
    private var alunoIndex: Int,
    private val alunosList: List<Aluno>,
    private val trimestre: Int,
    private var campoIndice: Int,
    private val onSaveNota: (alunoId: Long, fieldIndex: Int, valor: String) -> Unit,
    private val onLoadNota: (alunoId: Long, fieldIndex: Int) -> String?,
    private val onDismiss: () -> Unit
) : Dialog(context) {

    private lateinit var progressView: TopSheetProgressView
    private lateinit var containerLayout: LinearLayout
    private lateinit var inputNota: EditText
    private lateinit var btnAnteriorAluno: ImageButton
    private lateinit var btnProximoAluno: ImageButton
    private lateinit var btnAnteriorCampo: ImageButton
    private lateinit var btnProximoCampo: ImageButton
    private lateinit var alunoNomeText: TextView
    private lateinit var campoLabel: TextView

    private var currentAlunoIndex = alunoIndex
    private var currentCampoIndex = campoIndice

    private val camposEditaveis = listOf(0, 1, 2, 4) // 1ºACS, 2ºACS, 3ºACS, AT dentro do trimestre
    private val camposNomes = mapOf(
        0 to "1º ACS",
        1 to "2º ACS",
        2 to "3º ACS",
        4 to "AT"
    )
    private val camposCores = mapOf(
        0 to Color.parseColor("#3498db"),
        1 to Color.parseColor("#2ecc71"),
        2 to Color.parseColor("#9b59b6"),
        4 to Color.parseColor("#f39c12")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)

        // Cores personalizadas
        val colorBackground = ContextCompat.getColor(context, R.color.color_background)
        val colorPrimaryText = ContextCompat.getColor(context, R.color.color_text)
        val colorSecondaryText = ContextCompat.getColor(context, R.color.color_text)
        val colorButtonBg = ContextCompat.getColor(context, R.color.color_accent)
        val colorButtonText = ContextCompat.getColor(context, R.color.color_text)
        val colorIconTint = ContextCompat.getColor(context, R.color.color_text)
        val colorCloseButton = ContextCompat.getColor(context, R.color.color_text)

        containerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(24, 24, 24, 24)
            setBackgroundColor(colorBackground)
            elevation = 20f
        }

        // Header com título e botão fechar
        val headerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleText = TextView(context).apply {
            text = "Lançamento Rápido - ${trimestre}º Trimestre"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(colorButtonBg) // Usando azul vibrante para título
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        headerLayout.addView(titleText)

        val closeButton = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(colorCloseButton)
            layoutParams = LinearLayout.LayoutParams(50, 50)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener {
                salvarNotaAtual()
                dismissWithAnimation()
            }
        }
        headerLayout.addView(closeButton)
        containerLayout.addView(headerLayout)

        // Progress View
        progressView = TopSheetProgressView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                240,
                240
            ).apply {
                gravity = Gravity.CENTER
                topMargin = 16
            }
        }
        containerLayout.addView(progressView)

        // Nome do aluno
        alunoNomeText = TextView(context).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(colorPrimaryText)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
        }
        containerLayout.addView(alunoNomeText)

        // Label do campo atual
        campoLabel = TextView(context).apply {
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundColor(colorBackground) // fundo branco
            setTextColor(colorPrimaryText)

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        }
        containerLayout.addView(campoLabel)

        // Campo de input único
        inputNota = EditText(context).apply {
            hint = "0.0"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            textSize = 32f
            gravity = Gravity.CENTER
            setPadding(24, 32, 24, 32)
            setBackgroundColor(colorBackground)
            setTextColor(colorPrimaryText)

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 24
                leftMargin = 32
                rightMargin = 32
            }
        }
        containerLayout.addView(inputNota)

        // Navegação de CAMPOS (horizontal)
        val camposNavLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 24
            }
            gravity = Gravity.CENTER
        }

        btnAnteriorCampo = ImageButton(context).apply {
            setImageResource(R.drawable.ic_chevron_left)
            setColorFilter(colorIconTint)
            setBackgroundColor(colorButtonBg)
            layoutParams = LinearLayout.LayoutParams(90, 90).apply {
                rightMargin = 16
            }
            setOnClickListener {
                navegarCampo(-1)
            }
        }
        camposNavLayout.addView(btnAnteriorCampo)

        val campoNavText = TextView(context).apply {
            text = " Campo "
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(colorSecondaryText)
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        camposNavLayout.addView(campoNavText)

        btnProximoCampo = ImageButton(context).apply {
            setImageResource(R.drawable.ic_chevron_right)
            setColorFilter(colorIconTint)
            setBackgroundColor(colorButtonBg)
            layoutParams = LinearLayout.LayoutParams(90, 90).apply {
                leftMargin = 16
            }
            setOnClickListener {
                navegarCampo(1)
            }
        }
        camposNavLayout.addView(btnProximoCampo)

        containerLayout.addView(camposNavLayout)

        // Navegação de ALUNOS (horizontal)
        val alunosNavLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
            gravity = Gravity.CENTER
        }

        btnAnteriorAluno = ImageButton(context).apply {
            setImageResource(R.drawable.ic_chevron_left)
            setColorFilter(colorIconTint)
            setBackgroundColor(colorButtonBg)
            layoutParams = LinearLayout.LayoutParams(100, 100).apply {
                rightMargin = 16
            }
            setOnClickListener {
                navegarAluno(-1)
            }
        }
        alunosNavLayout.addView(btnAnteriorAluno)

        val alunoNavText = TextView(context).apply {
            text = " Aluno "
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(colorButtonBg)
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        alunosNavLayout.addView(alunoNavText)

        btnProximoAluno = ImageButton(context).apply {
            setImageResource(R.drawable.ic_chevron_right)
            setColorFilter(colorIconTint)
            setBackgroundColor(colorButtonBg)
            layoutParams = LinearLayout.LayoutParams(100, 100).apply {
                leftMargin = 16
            }
            setOnClickListener {
                navegarAluno(1)
            }
        }
        alunosNavLayout.addView(btnProximoAluno)

        containerLayout.addView(alunosNavLayout)

        // Botão Salvar
        val btnSalvar = Button(context).apply {
            text = " Salvar"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(colorButtonText)
            setBackgroundColor(colorButtonBg)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 24
                height = 100
            }
            setOnClickListener {
                salvarNotaAtual()
                Toast.makeText(context, getString(R.string.nota_salva), Toast.LENGTH_SHORT).show()
            }
        }
        containerLayout.addView(btnSalvar)

        setContentView(containerLayout)

        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            attributes?.apply {
                width = WindowManager.LayoutParams.MATCH_PARENT
                height = WindowManager.LayoutParams.WRAP_CONTENT
                gravity = Gravity.TOP
                windowAnimations = 0
            }
        }

        setCancelable(false)
        setCanceledOnTouchOutside(false)

        carregarDados()
        showWithAnimation()
    }

    private fun carregarDados() {
        if (currentAlunoIndex < 0 || currentAlunoIndex >= alunosList.size) return

        val aluno = alunosList[currentAlunoIndex]
        val alunoNumero = (currentAlunoIndex + 1).toString()

        alunoNomeText.text = "Nº $alunoNumero - ${aluno.nome}"

        val campoTrimestre = currentCampoIndex % 6
        val nomeCampo = camposNomes[campoTrimestre] ?: "Campo"
        val corCampo = camposCores[campoTrimestre] ?: Color.BLACK

        campoLabel.text = nomeCampo
        campoLabel.setTextColor(corCampo)

        val segmento = calcularSegmento(currentCampoIndex)
        progressView.setData(alunoNumero, aluno.nome, trimestre, segmento)

        // Carregar nota salva
        val notaSalva = onLoadNota(aluno.id, currentCampoIndex)
        inputNota.setText(notaSalva ?: "")
        inputNota.setSelection(inputNota.text.length)
        inputNota.requestFocus()

        atualizarBotoes()
    }

    private fun atualizarBotoes() {
        val campoTrimestreAtual = currentCampoIndex % 6
        val indexCampoAtual = camposEditaveis.indexOf(campoTrimestreAtual)

        btnAnteriorCampo.isEnabled = indexCampoAtual > 0
        btnAnteriorCampo.alpha = if (indexCampoAtual > 0) 1f else 0.3f

        btnProximoCampo.isEnabled = indexCampoAtual < camposEditaveis.size - 1
        btnProximoCampo.alpha = if (indexCampoAtual < camposEditaveis.size - 1) 1f else 0.3f

        btnAnteriorAluno.isEnabled = currentAlunoIndex > 0
        btnAnteriorAluno.alpha = if (currentAlunoIndex > 0) 1f else 0.3f

        btnProximoAluno.isEnabled = currentAlunoIndex < alunosList.size - 1
        btnProximoAluno.alpha = if (currentAlunoIndex < alunosList.size - 1) 1f else 0.3f
    }

    private fun navegarCampo(direcao: Int) {
        salvarNotaAtual()

        val campoTrimestreAtual = currentCampoIndex % 6
        val indexAtual = camposEditaveis.indexOf(campoTrimestreAtual)
        val novoIndex = indexAtual + direcao

        if (novoIndex >= 0 && novoIndex < camposEditaveis.size) {
            val baseTrimestre = (trimestre - 1) * 6
            currentCampoIndex = baseTrimestre + camposEditaveis[novoIndex]
            carregarDados()
        }
    }

    private fun navegarAluno(direcao: Int) {
        salvarNotaAtual()

        currentAlunoIndex += direcao
        if (currentAlunoIndex < 0) currentAlunoIndex = 0
        if (currentAlunoIndex >= alunosList.size) currentAlunoIndex = alunosList.size - 1

        carregarDados()
    }

    private fun salvarNotaAtual() {
        if (currentAlunoIndex < 0 || currentAlunoIndex >= alunosList.size) return

        val aluno = alunosList[currentAlunoIndex]
        val valor = inputNota.text.toString().trim()

        if (valor.isNotEmpty()) {
            onSaveNota(aluno.id, currentCampoIndex, valor)
        }
    }

    private fun calcularSegmento(indice: Int): Int {
        val indiceTrimestre = indice % 6
        return when (indiceTrimestre) {
            0 -> 0
            1 -> 1
            2 -> 2
            4 -> 3
            else -> 0
        }
    }

    private fun showWithAnimation() {
        val slideDown = TranslateAnimation(
            Animation.RELATIVE_TO_SELF, 0f,
            Animation.RELATIVE_TO_SELF, 0f,
            Animation.RELATIVE_TO_SELF, -1f,
            Animation.RELATIVE_TO_SELF, 0f
        ).apply {
            duration = 400
            fillAfter = true
        }
        containerLayout.startAnimation(slideDown)
    }

    private fun dismissWithAnimation() {
        val slideUp = TranslateAnimation(
            Animation.RELATIVE_TO_SELF, 0f,
            Animation.RELATIVE_TO_SELF, 0f,
            Animation.RELATIVE_TO_SELF, 0f,
            Animation.RELATIVE_TO_SELF, -1f
        ).apply {
            duration = 300
            fillAfter = true
            setAnimationListener(object : Animation.AnimationListener {
                override fun onAnimationStart(animation: Animation?) {}
                override fun onAnimationRepeat(animation: Animation?) {}
                override fun onAnimationEnd(animation: Animation?) {
                    onDismiss()
                    dismiss()
                }
            })
        }
        containerLayout.startAnimation(slideUp)
    }

    override fun onBackPressed() {
        // Não permite fechar com botão voltar
    }
}
