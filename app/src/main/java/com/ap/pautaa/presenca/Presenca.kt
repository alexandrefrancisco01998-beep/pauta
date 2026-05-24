package com.ap.pautaa.presenca


data class Presenca(
    val id: Long = 0,
    val alunoId: Long,
    val turmaId: Long,
    val mes: Int,
    val ano: Int,
    val diasPresente: Int = 0,
    val diasFalta: Int = 0
)
