package com.ap.pautaa.data


import java.util.*

data class Interessado(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhone: String = "",
    val permutaId: String = "",
    val fromLocation: String = "",
    val toLocation: String = "",
    val message: String = "",
    val createdAt: Date? = null,
    val isViewed: Boolean = false
) {
    override fun toString(): String {
        return "Interessado(id='$id', userName='$userName', fromLocation='$fromLocation', toLocation='$toLocation')"
    }
}