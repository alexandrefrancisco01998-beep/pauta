package com.ap.pautaa.repositorio



import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable

class TextAvatarDrawable(
    private val text: String,
    private val bgColor: Int
) : Drawable() {

    private val paintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }

    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds

        // Preenche o rect todo — ShapeableImageView faz o clip circular
        canvas.drawRect(
            b.left.toFloat(),
            b.top.toFloat(),
            b.right.toFloat(),
            b.bottom.toFloat(),
            paintBg
        )

        val cx     = b.exactCenterX()
        val cy     = b.exactCenterY()
        val radius = minOf(b.width(), b.height()) / 2f

        paintText.textSize = radius * 0.85f
        val textY = cy - (paintText.descent() + paintText.ascent()) / 2f
        canvas.drawText(text, cx, textY, paintText)
    }

    override fun setAlpha(alpha: Int) {
        paintBg.alpha   = alpha
        paintText.alpha = alpha
    }

    override fun setColorFilter(cf: ColorFilter?) {
        paintBg.colorFilter   = cf
        paintText.colorFilter = cf
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE

    override fun getIntrinsicWidth()  = bounds.width().takeIf  { it > 0 } ?: 200
    override fun getIntrinsicHeight() = bounds.height().takeIf { it > 0 } ?: 200
}
