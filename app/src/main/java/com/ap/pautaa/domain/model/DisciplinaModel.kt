package com.ap.pautaa.domain.model

data class DisciplinaModel(
    val id: String = "",
    val nome: String,
    val professor: String = "",
    val cargaHoraria: String = "",
    val detalhes: String = "",
    val turmaId: Long = 0L,
    val codigoUnico: String? = null
) {
    val descricaoFormatada: String
        get() = professor.ifBlank { "Pauta e notas" }

    val inicial: String
        get() = nome.trim().take(1).uppercase()
}
