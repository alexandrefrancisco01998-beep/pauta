package com.ap.pautaa.entity


data class DisciplinaSql(
    var id: Long = 0,
    val nome: String,
    val prof: String,
    val nomecarga: String,
    val descricao: String,
    val turmaId: Long
)
