package com.ap.pautaa.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.firestore.Exclude

@Entity(tableName = "turmas")
data class Turma(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val nome: String,
    val descricao: String,
    val classe: String,
    val diretor: String,
    val cor: String = "#2196F3",

    //  CAMPO ADICIONADO (Migration 7→8)
    @ColumnInfo(name = "codigo_unico")
    val codigo_unico: String? = null
)
