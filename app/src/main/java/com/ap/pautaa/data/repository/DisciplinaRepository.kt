package com.ap.pautaa.data.repository

import com.ap.pautaa.domain.model.DisciplinaModel
import kotlinx.coroutines.flow.Flow

interface DisciplinaRepository {
    fun getDisciplinas(parentId: String): Flow<List<DisciplinaModel>>
    suspend fun adicionarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit>
    suspend fun atualizarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit>
    suspend fun deletarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit>
}