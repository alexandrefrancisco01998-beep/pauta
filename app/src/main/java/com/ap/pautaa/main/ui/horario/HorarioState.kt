package com.ap.pautaa.main.ui.horario


data class CelulaHorario(
    val linha: Int,
    val dia: Int,
    val horaEntrada: String,
    val horaSaida: String,
    val disciplina: String
)