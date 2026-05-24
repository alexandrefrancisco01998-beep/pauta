package com.ap.pautaa.sala

/**
 * Modelo de dados para um aluno com suporte ao Firestore
 */
data class Aluno(
    val id: Long = 0,
    val nome: String = "",
    val genero: String = "M", // "H" para homem, "M" para mulher
    val idade: Int = 0,
    val disciplinaId: Long = 0,
    val turmaId: Long = 0,
    val numero: Int = 0,
    val temDeficiencia: Boolean = false,
    val tipoDeficiencia: String = "",
    val ehOrfao: Boolean = false,
    val tipoOrfao: String = "",
    val media: Double = 0.0,
    val notas: MutableList<Double?> = MutableList(12) { null },
    val codigoUnicoAluno: String? = null,
    val firestoreId: String? = null // ID do documento no Firestore
) {
    // Construtor sem argumentos para Firestore
    constructor() : this(
        id = 0,
        nome = "",
        genero = "M",
        idade = 0,
        disciplinaId = 0,
        turmaId = 0,
        numero = 0,
        temDeficiencia = false,
        tipoDeficiencia = "",
        ehOrfao = false,
        tipoOrfao = "",
        media = 0.0,
        notas = MutableList(12) { null },
        codigoUnicoAluno = null,
        firestoreId = null
    )
}