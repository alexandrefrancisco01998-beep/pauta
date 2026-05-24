package com.ap.pautaa

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator

class TopSheetProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var animatedProgress = 0f
    private var targetSegment = 0 // 0=ACS1, 1=ACS2, 2=ACS3, 3=AT
    private var alunoNumero = ""
    private var alunoNome = ""
    private var trimestreAtual = 1

    private val segments = listOf("1ºACS", "2ºACS", "3ºACS", "AT")
    private val segmentColors = listOf(
        Color.parseColor("#3498db"), // ACS1 - Azul
        Color.parseColor("#2ecc71"), // ACS2 - Verde
        Color.parseColor("#9b59b6"), // ACS3 - Roxo
        Color.parseColor("#f39c12")  // AT - Laranja
    )

    private val rectF = RectF()
    private val centerCircleRadius = 50f

    init {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 22f
        paint.strokeCap = Paint.Cap.ROUND

        highlightPaint.style = Paint.Style.STROKE
        highlightPaint.strokeWidth = 25f
        highlightPaint.strokeCap = Paint.Cap.ROUND

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        circlePaint.style = Paint.Style.FILL
    }

    fun setData(alunoNum: String, alunoNomeCompleto: String, trimestre: Int, segment: Int) {
        this.alunoNumero = alunoNum
        this.alunoNome = alunoNomeCompleto
        this.trimestreAtual = trimestre
        this.targetSegment = segment
        animateToSegment(segment)
    }

    private fun animateToSegment(segment: Int) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 800
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                animatedProgress = animator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val centerY = height / 2f
        val radius = minOf(width, height) / 2f - 50f

        rectF.set(
            centerX - radius,
            centerY - radius,
            centerX + radius,
            centerY + radius
        )

        val segmentAngle = 360f / 4f
        var startAngle = -90f

        // Desenhar os 4 segmentos
        for (i in 0..3) {
            if (i == targetSegment) {
                // Segmento destacado (pulsando)
                highlightPaint.color = segmentColors[i]
                highlightPaint.alpha = (200 + 55 * Math.sin(animatedProgress * Math.PI * 4)).toInt()
                canvas.drawArc(rectF, startAngle, segmentAngle, false, highlightPaint)
            } else {
                // Segmentos normais (apagados)
                paint.color = segmentColors[i]
                paint.alpha = 80
                canvas.drawArc(rectF, startAngle, segmentAngle, false, paint)
            }

            startAngle += segmentAngle
        }

        // Círculo central branco com sombra
        circlePaint.color = Color.WHITE
        circlePaint.setShadowLayer(15f, 0f, 5f, Color.parseColor("#50000000"))
        canvas.drawCircle(centerX, centerY, centerCircleRadius, circlePaint)

        // Número do aluno no centro
        textPaint.color = segmentColors[targetSegment]
        textPaint.textSize = 40f
        textPaint.alpha = 255
        val bounds = Rect()
        textPaint.getTextBounds(alunoNumero, 0, alunoNumero.length, bounds)
        canvas.drawText(alunoNumero, centerX, centerY + bounds.height() / 2f, textPaint)

        // Labels dos segmentos
        drawSegmentLabels(canvas, centerX, centerY, radius)

        // Texto do trimestre no topo
        textPaint.color = Color.parseColor("#37474F")
        textPaint.textSize = 16f
        textPaint.alpha = 255
        canvas.drawText("${trimestreAtual}º Trimestre", centerX, centerY - radius - 55f, textPaint)

        // Nome da avaliação atual destacado
        textPaint.color = segmentColors[targetSegment]
        textPaint.textSize = 24f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.alpha = 255
        canvas.drawText(segments[targetSegment], centerX, centerY - radius - 35f, textPaint)

        // Nome do aluno abaixo
        textPaint.color = Color.parseColor("#546E7A")
        textPaint.textSize = 14f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.alpha = 255
        val nomeAbreviado = abreviarNome(alunoNome)
        canvas.drawText(nomeAbreviado, centerX, centerY + radius + 40f, textPaint)
    }

    private fun drawSegmentLabels(canvas: Canvas, centerX: Float, centerY: Float, radius: Float) {
        val labelRadius = radius + 35f
        val segmentAngle = 360f / 4f

        textPaint.textSize = 14f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        for (i in 0..3) {
            val angle = Math.toRadians((-90 + segmentAngle * i + segmentAngle / 2).toDouble())
            val x = centerX + labelRadius * Math.cos(angle).toFloat()
            val y = centerY + labelRadius * Math.sin(angle).toFloat() + 6f

            if (i == targetSegment) {
                textPaint.color = segmentColors[i]
                textPaint.alpha = 255
                textPaint.textSize = 16f
            } else {
                textPaint.color = Color.parseColor("#B0BEC5")
                textPaint.alpha = 150
                textPaint.textSize = 13f
            }

            canvas.drawText(segments[i], x, y, textPaint)
        }
    }

    private fun abreviarNome(nome: String): String {
        val partes = nome.trim().split("\\s+".toRegex())
        return when {
            partes.size <= 2 -> nome
            partes.size == 3 -> "${partes[0]} ${partes[1][0]}. ${partes[2]}"
            else -> "${partes[0]} ... ${partes.last()}"
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = 320
        setMeasuredDimension(size, size)
    }
}