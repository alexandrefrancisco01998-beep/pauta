package com.ap.pautaa.escola.escola

import com.google.firebase.Timestamp

data class Escola(
    val id: String = "",
    val nome: String = "",
    val pedagogicoId: String = "",
    val pedagogicoNome: String = "",
    val professoresIds: List<String> = emptyList(), // IDs dos professores da escola
    val pedagogicosIds: List<String> = emptyList(), // IDs dos professores da escola
    val membrosVinculadosIds: List<String>? = emptyList(), //  NOVO
    val ultimaSincronizacao: Long? = null, //  NOVO
    val dataCriacao: Long = System.currentTimeMillis()
)
