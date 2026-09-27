package com.ap.pautaa.entity


import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "publicacoes")
data class PublicacaoEntity(
    @PrimaryKey
    val id: String,
    val titulo: String,
    val descricao: String,
    val materia: String,
    val tipo: String,
    val imageUrl: String,
    val timestamp: Long,
    val likes: Int,
    val autorId: String,
    val duracao: String = ""
)

