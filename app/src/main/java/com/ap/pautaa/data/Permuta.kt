package com.ap.pautaa.data

data class Permuta(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhone: String = "",
    val fromLocation: String = "",
    val toLocations: List<String> = emptyList(),
    val status: String = "ativo",
    val description: String = "",
    val createdAt: java.util.Date? = null,
    val updatedAt: java.util.Date? = null,
    val isActive: Boolean = true

)