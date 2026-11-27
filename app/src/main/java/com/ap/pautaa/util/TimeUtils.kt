package com.ap.pautaa.util

/**
 * Utilitário leve para formatação de presença e tempo decorrido desde o último acesso ("lastActive").
 * Processo 100% em memória (sem consumo de dados nem custos extras).
 */
object TimeUtils {

    fun formatarTempoOnline(isOnline: Boolean, lastActive: Long): String {
        if (isOnline) return "Online agora"
        if (lastActive <= 0L) return "Ativo recentemente"

        val diffMs = System.currentTimeMillis() - lastActive
        if (diffMs < 0) return "Online agora"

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
