package com.ap.pautaa.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidade SQLite que armazena localmente (cache offline) as características
 * reais e métricas de gamificação do professor.
 */
@Entity(tableName = "professor_caracteristicas")
data class ProfessorCaracteristicasEntity(
    @PrimaryKey
    val userId: String,
    val gestao: Float = 0f,
    val avaliacoes: Float = 0f,
    val prazos: Float = 0f,
    val acompanhamento: Float = 0f,
    val assiduidade: Float = 0f,
    val planificacao: Float = 0f,
    val documentosGeradosCount: Int = 0,
    val pontosGamificacao: Int = 0,
    val nivelGamificacao: Int = 1,
    val ultimaAtualizacao: Long = System.currentTimeMillis()
)
