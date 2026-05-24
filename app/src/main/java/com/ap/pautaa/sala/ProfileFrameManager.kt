
package com.ap.pautaa.sala

import android.content.Context
import android.widget.ImageView
import com.ap.pautaa.R
import java.util.*

/**
 * Gerenciador de molduras temáticas para fotos de perfil
 */
class ProfileFrameManager(private val context: Context) {

    enum class FrameType {
        NONE,           // Sem moldura
        CHRISTMAS,      //  Natal (dezembro)
        NEW_YEAR,       //  Ano Novo (janeiro)
        HALLOWEEN,      //  Halloween (outubro)
        EASTER,         //  Páscoa (março/abril)
        BIRTHDAY,       //  Aniversário
        SPRING,         //  Primavera
        SUMMER,         //  Verão
        AUTUMN,         //  Outono
        WINTER,         //  Inverno
        VALENTINES,     //  Dia dos Namorados (junho)
        PRO_GOLD,       //  Moldura PRO Dourada
        PRO_PURPLE      //  Moldura PRO Roxa
    }

    /**
     * Detecta automaticamente qual moldura usar baseado na data
     */
    fun getAutomaticFrame(): FrameType {
        val calendar = Calendar.getInstance()
        val month = calendar.get(Calendar.MONTH) + 1 // Janeiro = 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        return when {
            //  Natal (1-31 de dezembro)
            month == 12 -> FrameType.CHRISTMAS

            //  Ano Novo (1-15 de janeiro)
            month == 1 && day <= 15 -> FrameType.NEW_YEAR

            //  Halloween (15-31 de outubro)
            month == 10 && day >= 15 -> FrameType.HALLOWEEN

            //  Dia dos Namorados (1-15 de junho no Brasil)
            month == 6 && day <= 15 -> FrameType.VALENTINES

            //  Páscoa (março/abril) - simplificado
            month in 3..4 -> FrameType.EASTER

            //  Primavera (setembro a novembro no Brasil)
            month in 9..11 -> FrameType.SPRING

            //  Verão (dezembro a março no Brasil)
            month in 1..3 || month == 12 -> FrameType.SUMMER

            //  Outono (março a junho no Brasil)
            month in 3..6 -> FrameType.AUTUMN

            //  Inverno (junho a setembro no Brasil)
            month in 6..9 -> FrameType.WINTER

            else -> FrameType.NONE
        }
    }

    /**
     * Aplica moldura na ImageView
     */
    fun applyFrame(frameImageView: ImageView, frameType: FrameType) {
        val drawableRes = when (frameType) {
            FrameType.NONE -> {
                frameImageView.visibility = ImageView.GONE
                return
            }
            FrameType.CHRISTMAS -> R.drawable.ic_refresh
            FrameType.NEW_YEAR -> R.drawable.ic_refresh
            FrameType.HALLOWEEN -> R.drawable.ic_refresh
            FrameType.EASTER -> R.drawable.ic_refresh
            FrameType.BIRTHDAY -> R.drawable.ic_refresh
            FrameType.SPRING -> R.drawable.ic_refresh
            FrameType.SUMMER -> R.drawable.ic_refresh
            FrameType.AUTUMN -> R.drawable.ic_refresh
            FrameType.WINTER -> R.drawable.ic_refresh
            FrameType.VALENTINES -> R.drawable.ic_refresh
            FrameType.PRO_GOLD -> R.drawable.baseline_how_to_reg_24
            FrameType.PRO_PURPLE -> R.drawable.voltatt
        }

        frameImageView.setImageResource(drawableRes)
        frameImageView.visibility = ImageView.VISIBLE
    }

    /**
     * Detecta e aplica moldura automaticamente
     */
    fun applyAutomaticFrame(frameImageView: ImageView) {
        val frameType = getAutomaticFrame()
        applyFrame(frameImageView, frameType)
    }

    /**
     * Aplica moldura PRO baseado no status do usuário
     */
    fun applyProFrame(frameImageView: ImageView, isPro: Boolean) {
        if (isPro) {
            applyFrame(frameImageView, FrameType.PRO_PURPLE)
        } else {
            applyAutomaticFrame(frameImageView)
        }
    }
}
