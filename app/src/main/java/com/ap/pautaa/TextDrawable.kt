package com.ap.pautaa


import android.graphics.*
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.graphics.drawable.shapes.RectShape
import android.graphics.drawable.shapes.RoundRectShape
import java.util.Arrays

class TextDrawable private constructor(builder: Builder) : ShapeDrawable(builder.shape) {

    private val textPaint: Paint
    private val borderPaint: Paint
    private val text: String
    private val color: Int
    private val shape: RectShape
    private val height: Int
    private val width: Int
    private val fontSize: Int
    private val radius: Float
    private val borderThickness: Int

    init {
        // shape properties
        shape = builder.shape
        height = builder.height
        width = builder.width
        radius = builder.radius

        // text and color
        text = if (builder.toUpperCase) builder.text.uppercase() else builder.text
        color = builder.color

        // text paint settings
        fontSize = builder.fontSize
        textPaint = Paint()
        textPaint.color = builder.textColor
        textPaint.isAntiAlias = true
        textPaint.isFakeBoldText = builder.isBold
        textPaint.style = Paint.Style.FILL
        textPaint.typeface = builder.font
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.strokeWidth = builder.borderThickness.toFloat()

        // border paint settings
        borderThickness = builder.borderThickness
        borderPaint = Paint()
        borderPaint.color = builder.borderColor
        borderPaint.style = Paint.Style.STROKE
        borderPaint.strokeWidth = borderThickness.toFloat()

        // drawable paint color
        val paint = paint
        paint.color = color
    }

    override fun draw(canvas: Canvas) {
        super.draw(canvas)
        val r = bounds

        // draw border
        if (borderThickness > 0) {
            drawBorder(canvas)
        }

        val count = canvas.save()
        canvas.translate(r.left.toFloat(), r.top.toFloat())

        // draw text
        val width = if (this.width < 0) r.width() else this.width
        val height = if (this.height < 0) r.height() else this.height
        val fontSize = if (this.fontSize < 0) Math.min(width, height) / 2 else this.fontSize
        textPaint.textSize = fontSize.toFloat()
        canvas.drawText(
            text,
            (width / 2).toFloat(),
            height / 2 - (textPaint.descent() + textPaint.ascent()) / 2,
            textPaint
        )
        canvas.restoreToCount(count)
    }

    private fun drawBorder(canvas: Canvas) {
        val rect = RectF(bounds)
        rect.inset((borderThickness / 2).toFloat(), (borderThickness / 2).toFloat())

        when (shape) {
            is OvalShape -> canvas.drawOval(rect, borderPaint)
            is RoundRectShape -> canvas.drawRoundRect(rect, radius, radius, borderPaint)
            else -> canvas.drawRect(rect, borderPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        textPaint.alpha = alpha
    }

    override fun setColorFilter(cf: ColorFilter?) {
        textPaint.colorFilter = cf
    }

    override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }

    override fun getIntrinsicWidth(): Int {
        return width
    }

    override fun getIntrinsicHeight(): Int {
        return height
    }

    class Builder {
        var text = ""
        var color: Int = Color.GRAY
        var borderColor: Int = Color.TRANSPARENT
        var borderThickness: Int = 0
        var width: Int = -1
        var height: Int = -1
        var font: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        var shape: RectShape = RectShape()
        var textColor: Int = Color.WHITE
        var fontSize: Int = -1
        var isBold: Boolean = false
        var toUpperCase: Boolean = false
        var radius: Float = 0f

        fun build(): TextDrawable {
            return TextDrawable(this)
        }

        fun buildRect(text: String, color: Int): TextDrawable {
            this.text = text
            this.color = color
            return TextDrawable(this)
        }

        fun buildRoundRect(text: String, color: Int, radius: Int): TextDrawable {
            this.text = text
            this.color = color
            this.radius = radius.toFloat()
            val r = radius.toFloat()
            val outerR = FloatArray(8)
            Arrays.fill(outerR, r)
            this.shape = RoundRectShape(outerR, null, null)
            return TextDrawable(this)
        }

        fun buildRound(text: String, color: Int): TextDrawable {
            this.text = text
            this.color = color
            this.shape = OvalShape()
            return TextDrawable(this)
        }

        companion object {
            fun builder(): Builder {
                return Builder()
            }
        }
    }

    companion object {
        fun builder(): Builder {
            return Builder()
        }
    }
}

