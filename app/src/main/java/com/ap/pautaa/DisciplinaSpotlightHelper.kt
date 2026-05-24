package com.ap.pautaa

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.*
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class DisciplinaSpotlightHelper(private val activity: Activity) {

    private var overlayView: FrameLayout? = null
    private var handAnimator: ValueAnimator? = null

    fun showFabSpotlight(
        fabView: View,
        onDismiss: (() -> Unit)? = null
    ) {
        val rootView = activity.window.decorView as ViewGroup

        // Remove overlay anterior
        overlayView?.let { rootView.removeView(it) }

        // Cria container principal
        overlayView = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Canvas com spotlight
        val spotlightCanvas = SpotlightCanvasView(activity, fabView)
        overlayView?.addView(spotlightCanvas)

        // UI com mensagem e mão
        val uiContainer = createFabUIContainer(fabView)
        overlayView?.addView(uiContainer)

        rootView.addView(overlayView)

        // Animação fade in
        overlayView?.alpha = 0f
        overlayView?.animate()?.alpha(1f)?.setDuration(300)?.start()
    }

    fun showDisciplinaItemSpotlight(
        itemView: View,
        disciplinaNome: String,
        onDismiss: (() -> Unit)? = null
    ) {
        val rootView = activity.window.decorView as ViewGroup

        // Remove overlay anterior
        dismissSpotlight()

        // Aguarda um pouco para garantir que o item foi renderizado
        itemView.postDelayed({
            // Cria container principal
            overlayView = FrameLayout(activity).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            // Canvas com spotlight
            val spotlightCanvas = SpotlightCanvasVie(activity, itemView)
            overlayView?.addView(spotlightCanvas)

            // UI com mensagem e mão
            val uiContainer = createItemUIContainer(itemView, disciplinaNome)
            overlayView?.addView(uiContainer)

            rootView.addView(overlayView)

            // Animação fade in
            overlayView?.alpha = 0f
            overlayView?.animate()?.alpha(1f)?.setDuration(300)?.start()

            // Click para fechar
            overlayView?.setOnClickListener {
                dismissSpotlight()
                onDismiss?.invoke()
            }
        }, 300)
    }

    private fun createFabUIContainer(fabView: View): LinearLayout {
        val location = IntArray(2)
        fabView.getLocationOnScreen(location)

        return LinearLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                // Posiciona acima do FAB
                gravity = Gravity.NO_GRAVITY
                topMargin = location[1] - 400
                leftMargin = (location[0] - 200).coerceAtLeast(20)
            }
            orientation = LinearLayout.VERTICAL

            // Mensagem
            addView(TextView(activity).apply {
                text = "Toque aqui para\nadicionar disciplina"
                textSize = 18f
                setTextColor(Color.WHITE)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER

            })

            // Mão apontando animada
            addView(createAnimatedHand(fabView))
        }
    }

    private fun createItemUIContainer(itemView: View, disciplinaNome: String): LinearLayout {
        val location = IntArray(2)
        itemView.getLocationOnScreen(location)

        return LinearLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM
                bottomMargin = 100
            }
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 40)
            gravity = Gravity.CENTER

            // Título
            addView(TextView(activity).apply {
                text = " Disciplina Criada! "
                textSize = 22f
                setTextColor(Color.WHITE)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 20)
            })

            // Descrição
            addView(TextView(activity).apply {
                text = "\"$disciplinaNome\" foi adicionada!\n\n" +
                        " Toque na Disciplina para:\n" +
                        "• Ver e lançar notas\n" +
                        "• Editar informações \n" +
                        "• Excluir disciplina "
                textSize = 16f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 30)
            })

            // Mão apontando
            addView(createAnimatedHand(itemView))

            // Texto "Toque para continuar"
            addView(TextView(activity).apply {
                text = "Toque em qualquer lugar para continuar"
                textSize = 14f
                setTextColor(Color.WHITE)
                alpha = 0.7f
                gravity = Gravity.CENTER
                setPadding(0, 30, 0, 0)
            })
        }
    }

    private fun createAnimatedHand(targetView: View): ImageView {
        val location = IntArray(2)
        targetView.getLocationOnScreen(location)

        return ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(120, 120).apply {
                gravity = Gravity.CENTER
                topMargin = 20
            }

            // Usar emoji de mão (pode ser substituído por drawable)
            setImageResource(R.drawable.mao) // Temporário
            scaleType = ImageView.ScaleType.FIT_CENTER
            rotation = 180f // Aponta para baixo

            // Animação de movimento
            startHandAnimation(this)
        }
    }

    private fun startHandAnimation(handView: ImageView) {
        handAnimator?.cancel()

        handAnimator = ValueAnimator.ofFloat(0f, 30f).apply {
            duration = 800
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()

            addUpdateListener { animator ->
                val value = animator.animatedValue as Float
                handView.translationY = value
            }

            start()
        }
    }

    fun dismissSpotlight() {
        handAnimator?.cancel()
        handAnimator = null

        overlayView?.animate()
            ?.alpha(0f)
            ?.setDuration(300)
            ?.withEndAction {
                val rootView = activity.window.decorView as ViewGroup
                overlayView?.let { rootView.removeView(it) }
                overlayView = null
            }
            ?.start()
    }
}

// Canvas que desenha o efeito spotlight
class SpotlightCanvasVie(
    activity: Activity,
    private val targetView: View
) : View(activity) {

    private val overlayPaint = Paint().apply {
        color = Color.BLACK
        alpha = 200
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
        strokeWidth = 20f
        alpha = 50
        isAntiAlias = true
        maskFilter = BlurMaskFilter(30f, BlurMaskFilter.Blur.NORMAL)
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

        // Overlay escuro
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)

        // Posição do elemento
        val location = IntArray(2)
        targetView.getLocationOnScreen(location)

        val centerX = location[0] + targetView.width / 2f
        val centerY = location[1] + targetView.height / 2f

        // Raio do spotlight
        val radius = maxOf(targetView.width, targetView.height) / 1.5f + 50f

        // Spotlight (círculo transparente)
        canvas.drawCircle(centerX, centerY, radius, clearPaint)

        // Brilho
        canvas.drawCircle(centerX, centerY, radius + 15f, glowPaint)

        // Borda
        canvas.drawCircle(centerX, centerY, radius, borderPaint)
    }
}