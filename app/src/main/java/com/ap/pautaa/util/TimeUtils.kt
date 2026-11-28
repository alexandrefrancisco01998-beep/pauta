package com.ap.pautaa.util

/**
 * Utilitário leve para formatação de presença e tempo decorrido desde o último acesso ("lastActive").
 * Processo 100% em memória (sem consumo de dados nem custos extras).
 */
object TimeUtils {

    fun formatarTempoOnline(isOnline: Boolean, lastActive: Long): String {
        val agora = System.currentTimeMillis()
        val LIMITE_ONLINE_MS = 3 * 60 * 1000L // 3 minutos
        val realmenteOnline = isOnline && lastActive > 0L && (agora - lastActive < LIMITE_ONLINE_MS)

        if (realmenteOnline) return "Online agora"
        if (lastActive <= 0L) return "Ativo recentemente"

        val diffMs = (agora - lastActive).coerceAtLeast(0L)
        val minutos = diffMs / (1000 * 60)
        val horas = minutos / 60
        val dias = horas / 24

        return when {
            minutos < 1 -> "Há poucos segundos"
            minutos < 60 -> "Há ${minutos}m"
            horas < 24 -> "Há ${horas}h"
            dias == 1L -> "Ontem"
            dias < 7 -> "Há ${dias}d"
            else -> "Há mais de 1 sem"
        }
    }
}
