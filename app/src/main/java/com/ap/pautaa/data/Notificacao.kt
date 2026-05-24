package com.ap.pautaa.data

data class Notificacao(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "",
    val permutaId: String = "",
    val interessadoId: String = "",
    val createdAt: java.util.Date? = null,
    val isRead: Boolean = false
)