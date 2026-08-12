package com.ap.pautaa.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "disciplinas")
data class Disciplina(
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0,
    val nome: String,
    val prof: String,
    val nomecarga: String,
    val descricao: String,
    val turmaId: Long  // Referência para a turma a que pertence esta disciplina
)



