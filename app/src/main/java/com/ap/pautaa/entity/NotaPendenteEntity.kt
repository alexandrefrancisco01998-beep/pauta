package com.ap.pautaa.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notas_pendentes")
data class NotaPendenteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val alunoId: Long,
    val alunoNome: String,
    val codigoUnicoAluno: String?,
    val disciplinaId: Long,
    val disciplinaNome: String,
    val codigoUnicoDisciplina: String?,
    val turmaId: Long,
    val turmaNome: String,
    val codigoUnicoTurma: String?,
    val professorNome: String,
    val campo: Int,
    val valorNovo: String,
    val criadoEm: Long = System.currentTimeMillis(),
    val tentativas: Int = 0
)
