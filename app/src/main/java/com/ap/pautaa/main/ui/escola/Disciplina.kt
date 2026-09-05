package com.ap.pautaa.escola

data class Disciplina(
    val id: Long = 0,
    val nome: String,
    val prof: String = "",
    val nomecarga: String = "",
    val descricao: String = "",
    val turmaId: Long,
    val firestoreId: String? = null
)