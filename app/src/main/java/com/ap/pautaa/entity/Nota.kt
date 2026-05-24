package com.ap.pautaa.entity

import androidx.room.Entity

import androidx.room.PrimaryKey

@Entity(tableName = "notas")
data class Nota(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val alunoId: Long,
    val campoIndice: Int,  // 0-17 representing the 18 editable fields
    val valor: String,      // Store as string to preserve exact input format
    val disciplinaId: Long
)