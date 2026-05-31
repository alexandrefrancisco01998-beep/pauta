package com.ap.pautaa

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Activity
import android.graphics.*
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class TutorialOverlay   (private val activity: Activity) {

    data class SpotlightStep(
        val targetView: View,
        val title: String,
        val description: String
    )

    private var overlayView: FrameLayout? = null
    private var currentStep = 0
    private var steps = listOf<SpotlightStep>()
    private var onComplete: (() -> Unit)? = null

    fun showSpotlightTutorial(
        steps: List<SpotlightStep>,
        onComplete: (() -> Unit)? = null
    ) {
        this.steps = steps
        this.currentStep = 0
        this.onComplete = onComplete

        if (steps.isNotEmpty()) {
            showCurrentStep()
        }
    }

    private fun showCurrentStep() {
        if (currentStep >= steps.size) {
            dismissSpotlight()
            onComplete?.invoke()
            return
        }

        val rootView = activity.window.decorView as ViewGroup

        // Remove overlay anterior se existir
        overlayView?.let { rootView.removeView(it) }

        val step = steps[currentStep]

        // Cria container principal
        overlayView = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Adiciona canvas com spotlight
        val spotlightCanvas = SpotlightCanvasView(
            activity,
            step.targetView
        )
        overlayView?.addView(spotlightCanvas)

        // Adiciona UI com mensagem e botão
        val uiContainer = createUIContainer(step)
        overlayView?.addView(uiContainer)

        rootView.addView(overlayView)

        // Animação de fade in
        overlayView?.alpha = 0f
        overlayView?.animate()
            ?.alpha(1f)
            ?.setDuration(300)
            ?.start()
    }

    private fun createUIContainer(step: SpotlightStep): LinearLayout {
        return LinearLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                bottomMargin = 100
            }
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 40)
            gravity = Gravity.CENTER

            // Título
            addView(TextView(activity).apply {
                text = " ${step.title} "
                textSize = 22f
                setTextColor(Color.WHITE)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 20)
            })

            // Descrição
            addView(TextView(activity).apply {
                text = step.description
                textSize = 16f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 30)
            })

            // Contador de passos
            addView(TextView(activity).apply {
                text = "${currentStep + 1} de ${steps.size}"
                textSize = 14f
                setTextColor(Color.WHITE)
                alpha = 0.7f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 20)
            })

            // Botão ENTENDI
            addView(Button(activity).apply {
                text = "ENTENDI"
                textSize = 16f
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 10
                }

                setPadding(100, 30, 100, 30)

                // Estilo do botão
                background = ContextCompat.getDrawable(context, R.drawable.rounded_white_bg)
                elevation = 8f

                // Click avança para próximo passo
                setOnClickListener {
                    nextStep()
                }
            })

            // Texto "Pular tutorial"
            if (currentStep < steps.size - 1) {
                addView(TextView(activity).apply {
                    text = "Pular tutorial"
                    textSize = 14f
                    setTextColor(Color.WHITE)
                    alpha = 0.6f
                    gravity = Gravity.CENTER
                    setPadding(0, 30, 0, 0)

                    setOnClickListener {
                        dismissSpotlight()
                        onComplete?.invoke()
                    }
                })
            }
        }
    }

    private fun nextStep() {
        currentStep++
        showCurrentStep()
    }

    private fun dismissSpotlight() {
        overlayView?.animate()
            ?.alpha(0f)
            ?.setDuration(300)
            ?.setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    val rootView = activity.window.decorView as ViewGroup
                    overlayView?.let { rootView.removeView(it) }
                    overlayView = null
                }
            })
            ?.start()
    }
}

// Canvas que desenha o efeito de spotlight
class SpotlightCanvasView(
    activity: Activity,
    private val targetView: View
) : View(activity) {

    private val overlayPaint = Paint().apply {
        color = Color.BLACK
        alpha = 200 // 78% opacidade
    }

    private val clearPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        isAntiAlias = true
    }

    private val borderPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 6f
        alpha = 150
        isAntiAlias = true
    }

    private val glowPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 15f
        alpha = 50
        isAntiAlias = true
        maskFilter = BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL)
    }

    init {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Desenha overlay escuro
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)

        // Pega posição do elemento destacado
        val location = IntArray(2)
        targetView.getLocationOnScreen(location)

        val centerX = location[0] + targetView.width / 2f
        val centerY = location[1] + targetView.height / 2f

        // Calcula raio baseado no tamanho do elemento
        val radius = maxOf(targetView.width, targetView.height) / 1.3f + 40f

        // Desenha círculo transparente (spotlight)
        canvas.drawCircle(centerX, centerY, radius, clearPaint)

        // Desenha brilho ao redor
        canvas.drawCircle(centerX, centerY, radius + 10f, glowPaint)

        // Desenha borda
        canvas.drawCircle(centerX, centerY, radius, borderPaint)

        // Desenha seta apontando para o elemento
        drawArrowToTarget(canvas, centerX, centerY, radius)
    }

    private fun drawArrowToTarget(canvas: Canvas, targetX: Float, targetY: Float, radius: Float) {
        val arrowPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = 5f
            isAntiAlias = true
        }

        // Ponto de origem da seta (abaixo do elemento)
        val startY = targetY + radius + 100f

        // Desenha linha
        canvas.drawLine(targetX, startY, targetX, targetY + radius + 20f, arrowPaint)

        // Desenha ponta da seta
        val path = Path()
        path.moveTo(targetX, targetY + radius + 20f)
        path.lineTo(targetX - 20f, targetY + radius + 50f)
        path.lineTo(targetX + 20f, targetY + radius + 50f)
        path.close()
        canvas.drawPath(path, arrowPaint)
    }
}