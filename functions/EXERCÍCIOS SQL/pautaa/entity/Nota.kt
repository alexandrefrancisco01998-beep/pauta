package com.ap.pautaa.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notas")
data class Nota(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val alunoId: Long,
    val campoIndice: Int,
    val valor: String,
    val disciplinaId: Long
)