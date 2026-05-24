package com.ap.pautaa


import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

class CircularProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var progress = 0f // 0 a 100
    private var progressColor = Color.parseColor("#2196F3") // Azul padrão
    private var backgroundColor = Color.parseColor("#E5E7EB")
    private val strokeWidth = 6f

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@CircularProgressView.strokeWidth
        strokeCap = Paint.Cap.ROUND
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@CircularProgressView.strokeWidth
        strokeCap = Paint.Cap.ROUND
    }

    private val rectF = RectF()

    fun setProgress(value: Float, maxValue: Float = 100f) {
        // Converte o progresso para porcentagem (0-100)
        progress = (value / maxValue * 100f).coerceIn(0f, 100f)

        // Define a cor baseada no progresso
        progressColor = when {
            progress < 100f -> Color.parseColor("#F44336") // Vermelho quando incompleto
            else -> Color.parseColor("#2196F3") // Azul quando completo
        }

        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val centerY = height / 2f
        val radius = min(centerX, centerY) - strokeWidth / 2

        rectF.set(
            centerX - radius,
            centerY - radius,
            centerX + radius,
            centerY + radius
        )

        // Desenha o círculo de fundo
        backgroundPaint.color = backgroundColor
        canvas.drawCircle(centerX, centerY, radius, backgroundPaint)

        // Desenha o progresso
        if (progress > 0) {
            progressPaint.color = progressColor
            val sweepAngle = (progress / 100f) * 360f
            // Começa do topo (-90 graus)
            canvas.drawArc(rectF, -90f, sweepAngle, false, progressPaint)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = min(
            MeasureSpec.getSize(widthMeasureSpec),
            MeasureSpec.getSize(heightMeasureSpec)
        )
        setMeasuredDimension(size, size)
    }
}