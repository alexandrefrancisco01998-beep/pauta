
package com.ap.pautaa.repositorio

import android.graphics.*
import com.squareup.picasso.Transformation

data class GridItem(
    val title: String,
    val subtitle: String,
    val imageRes: Int,
    val imageUrl: String? = null,
    val documentUrl: String? = null,
    val documentName: String? = null
)

data class Publicacao(
    val id: String = "",
    val titulo: String = "",
    val descricao: String = "",
    val imageUrl: String? = null,
    val documentUrl: String? = null,
    val documentName: String? = null,
    val timestamp: Long = 0L,
    val tipo: String = "material",
    val materia: String = ""
)



class CircleTransform : Transformation {
    override fun transform(source: Bitmap): Bitmap {
        val size = Math.min(source.width, source.height)
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2

        val squaredBitmap = Bitmap.createBitmap(source, x, y, size, size)
        if (squaredBitmap != source) {
            source.recycle()
        }

        val bitmap = Bitmap.createBitmap(size, size, source.config ?: Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint()
        val shader = BitmapShader(squaredBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        paint.shader = shader
        paint.isAntiAlias = true

        val r = size / 2f
        canvas.drawCircle(r, r, r, paint)

        squaredBitmap.recycle()

        return bitmap
    }

    override fun key(): String = "circle"
}

data class ItemEstatistica(
    val titulo: String,
    val valor: String,
    val icone: Int,
    val cor: String
)

