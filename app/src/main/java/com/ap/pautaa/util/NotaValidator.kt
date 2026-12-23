package com.ap.pautaa.util

object NotaValidator {

    /**
     * Valida se uma nota é válida (0 a 20 ou vazia/espaço para eliminação).
     */
    fun isNotaValida(valor: String?): Boolean {
        if (valor == null || valor.isBlank()) return true
        val v = valor.trim().replace(',', '.').toFloatOrNull() ?: return false
        return v in 0.0f..20.0f
    }

    /**
     * Formata e limpa o valor da nota se for válido, ou retorna null se inválido.
     */
    fun normalizarNota(valor: String?): String? {
        if (valor == null || valor.isBlank()) return ""
        val v = valor.trim().replace(',', '.').toFloatOrNull() ?: return null
        if (v < 0.0f || v > 20.0f) return null
        return valor.trim()
    }
}
