package com.ap.pautaa

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Aluno(
    val id: Long,
    val nome: String,
    val genero: String,
    val idade: Int,
    val disciplinaId: Long,
    val numero: Int = 0,
    val temDeficiencia: Boolean = false,
    val tipoDeficiencia: String = "",
    val ehOrfao: Boolean = false,
    val tipoOrfao: String = "",
    val media: Double = 0.0,
    val notas: MutableList<Float?> = MutableList(12) { null },
    val codigoUnicoAluno: String? = null,
    val statusSaida: String = "entrou",
    val motivoSaida: String = "",
    val entradaTardia: Boolean = false   // ← novo: entrou depois de 03/03
) : Parcelable
