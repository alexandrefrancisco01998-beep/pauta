package com.ap.pautaa.escola.escola

data class Escola(
    val id: String = "",
    val nome: String = "",
    val pedagogicoId: String = "",
    val pedagogicoNome: String = "",
    val professoresIds: List<String> = emptyList(),
    val pedagogicosIds: List<String> = emptyList(),
    val membrosVinculadosIds: List<String>? = emptyList(),
    val ultimaSincronizacao: Long? = null,
    val dataCriacao: Long = System.currentTimeMillis()
)