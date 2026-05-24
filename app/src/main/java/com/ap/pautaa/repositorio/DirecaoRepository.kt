
package com.ap.pautaa.repositorio

import android.content.Context
import android.util.Log
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.Direcao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DirecaoRepository(private val context: Context) {

    companion object {
        private const val TAG = "DirecaoRepository"
    }
    private val turmaDao = AppDatabase.getDatabase(context).direcaoDao()

    suspend fun getDirecaoByCodigo(codigoUnico: String): Direcao? {
        return turmaDao.getDirecaoByCodigo(codigoUnico)
    }

    suspend fun insertDirecao(turma: Direcao) {
        turmaDao.insertDirecao(turma)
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

    private val direcaoDao by lazy { database.direcaoDao() }

    suspend fun getAllDirecoes(): List<Direcao> {
        return withContext(Dispatchers.IO) {
            try {
                val direcoes = direcaoDao.getAllDirecoes()
                Log.d(TAG, "Direções recuperadas: ${direcoes.size}")
                direcoes
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao recuperar direções", e)
                throw e
            }
        }
    }

    suspend fun addDirecao(nome: String, descricao: String, classe: String, responsavel: String): Long {
        return withContext(Dispatchers.IO) {
            try {
                if (nome.isBlank()) {
                    throw IllegalArgumentException("Nome da direção não pode estar vazio")
                }

                val direcao = Direcao(
                    nome = nome.trim(),
                    descricao = descricao.trim(),
                    classe = classe.trim(),
                    diretor = responsavel.trim()
                )
                val id = direcaoDao.insertDirecao(direcao)
                Log.d(TAG, "Direção inserida com ID: $id")
                id
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao inserir direção", e)
                throw e
            }
        }
    }

    suspend fun updateDirecao(direcao: Direcao) {
        withContext(Dispatchers.IO) {
            try {
                if (direcao.nome.isBlank()) {
                    throw IllegalArgumentException("Nome da direção não pode estar vazio")
                }

                val updatedDirecao = direcao.copy(
                    nome = direcao.nome.trim(),
                    descricao = direcao.descricao.trim(),
                    classe = direcao.classe.trim(),
                    diretor = direcao.diretor.trim()
                )

                direcaoDao.updateDirecao(updatedDirecao)
                Log.d(TAG, "Direção atualizada: ${direcao.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao atualizar direção", e)
                throw e
            }
        }
    }

    suspend fun deleteDirecao(direcaoId: Long) {
        withContext(Dispatchers.IO) {
            try {
                direcaoDao.deleteDirecao(direcaoId)
                Log.d(TAG, "Direção com ID $direcaoId excluída")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao excluir direção", e)
                throw e
            }
        }
    }

    suspend fun getDirecaoById(direcaoId: Long): Direcao? {
        return withContext(Dispatchers.IO) {
            try {
                direcaoDao.getDirecaoById(direcaoId)
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar direção por ID", e)
                null
            }
        }
    }

    suspend fun searchDirecoes(query: String): List<Direcao> {
        return withContext(Dispatchers.IO) {
            try {
                val direcoes = direcaoDao.searchDirecoes(query.trim())
                Log.d(TAG, "Busca por '${query}' retornou ${direcoes.size} direções")
                direcoes
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar direções", e)
                emptyList()
            }
        }
    }

    suspend fun getDirecaoCount(): Int {
        return withContext(Dispatchers.IO) {
            try {
                direcaoDao.getDirecaoCount()
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao contar direções", e)
                0
            }
        }
    }

    suspend fun deleteDirecaoEntity(direcao: Direcao) {
        withContext(Dispatchers.IO) {
            try {
                direcaoDao.deleteDirecaoEntity(direcao)
                Log.d(TAG, "Direção ${direcao.nome} excluída")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao excluir entidade direção", e)
                throw e
            }
        }
    }
}
