package com.ap.pautaa.entity

import androidx.room.ColumnInfo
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
    val turmaId: Long,  // Referência para a turma a que pertence esta disciplina

    // CAMPO ADICIONADO (Migration 10→11) — mesmo padrão de
    // Turma.codigo_unico: identificador estável devolvido pela nuvem no
    // primeiro backup, gravado aqui para que uma restauração futura
    // consiga reconhecer "esta disciplina já existe" e não crie uma
    // cópia a cada backup+restauração.
    @ColumnInfo(name = "codigo_unico")
    val codigo_unico: String? = null
)



