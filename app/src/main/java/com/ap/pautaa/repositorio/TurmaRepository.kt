package com.ap.pautaa.repositorio

import android.content.Context
import android.util.Log
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.Turma
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TurmaRepository(private val context: Context) {

    companion object {
        private const val TAG = "TurmaRepository"
    }

    private val database: AppDatabase by lazy {
        try {
            AppDatabase.getDatabase(context)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao obter database, tentando limpar instância", e)
            AppDatabase.clearInstance()
            AppDatabase.getDatabase(context)
        }
    }

    private val turmaDao by lazy { database.turmaDao() }

    suspend fun getAllTurmas(): List<Turma> {
        return withContext(Dispatchers.IO) {
            try {
                val turmas = turmaDao.getAllTurmas()
                Log.d(TAG, "Turmas recuperadas: ${turmas.size}")
                turmas
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao recuperar turmas", e)
                throw e
            }
        }
    }

    suspend fun addTurma(
        nome: String,
        descricao: String,
        classe: String,
        diretor: String,
        cor: String = "rounded_white_bg"
    ): Long {
        return withContext(Dispatchers.IO) {
            try {
                if (nome.isBlank()) {
                    throw IllegalArgumentException("Nome da turma não pode estar vazio")
                }

                val turma = Turma(
                    nome      = nome.trim(),
                    descricao = descricao.trim(),
                    classe    = classe.trim(),
                    diretor   = diretor.trim(),
                    cor       = cor
                )
                val id = turmaDao.insertTurma(turma)
                Log.d(TAG, "Turma inserida com ID: $id")
                id
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao inserir turma", e)
                throw e
            }
        }
    }

    suspend fun updateTurma(turma: Turma) {
        withContext(Dispatchers.IO) {
            try {
                if (turma.nome.isBlank()) {
                    throw IllegalArgumentException("Nome da turma não pode estar vazio")
                }

                val updatedTurma = turma.copy(
                    nome      = turma.nome.trim(),
                    descricao = turma.descricao.trim(),
                    classe    = turma.classe.trim(),
                    diretor   = turma.diretor.trim()
                )

                turmaDao.updateTurma(updatedTurma)
                Log.d(TAG, "Turma atualizada: ${turma.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao atualizar turma", e)
                throw e
            }
        }
    }

    suspend fun deleteTurma(turmaId: Long) {
        withContext(Dispatchers.IO) {
            try {
                turmaDao.deleteTurma(turmaId)
                Log.d(TAG, "Turma com ID $turmaId excluída")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao excluir turma", e)
                throw e
            }
        }
    }

    suspend fun getTurmaById(turmaId: Long): Turma? {
        return withContext(Dispatchers.IO) {
            try {
                turmaDao.getTurmaById(turmaId)
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar turma por ID", e)
                null
            }
        }
    }

    suspend fun searchTurmas(query: String): List<Turma> {
        return withContext(Dispatchers.IO) {
            try {
                val turmas = turmaDao.searchTurmas(query.trim())
                Log.d(TAG, "Busca por '${query}' retornou ${turmas.size} turmas")
                turmas
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar turmas", e)
                emptyList()
            }
        }
    }

    suspend fun getTurmaCount(): Int {
        return withContext(Dispatchers.IO) {
            try {
                turmaDao.getTurmaCount()
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao contar turmas", e)
                0
            }
        }
    }

    suspend fun deleteTurmaEntity(turma: Turma) {
        withContext(Dispatchers.IO) {
            try {
                turmaDao.deleteTurmaEntity(turma)
                Log.d(TAG, "Turma ${turma.nome} excluída")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao excluir entidade turma", e)
                throw e
            }
        }
    }
}