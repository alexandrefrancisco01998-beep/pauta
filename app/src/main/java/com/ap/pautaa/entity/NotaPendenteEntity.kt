package com.ap.pautaa.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "notas_pendentes",
    indices = [Index(value = ["queueKey"], unique = true)]
)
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
    val tentativas: Int = 0,
    val queueKey: String = "$turmaId:$disciplinaId:$alunoId:$campo",
    val operationId: String = UUID.randomUUID().toString()
)
