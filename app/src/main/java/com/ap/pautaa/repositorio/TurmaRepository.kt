package com.ap.pautaa.repositorio

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.pro.Feature
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TurmaRepository(context: Context) {

    companion object {
        private const val TAG = "TurmaRepository"
    }

    // Retém estritamente o ApplicationContext para evitar vazamento de memória se passado Context de Activity
    private val appContext: Context = context.applicationContext

    private val database: AppDatabase by lazy {
        try {
            AppDatabase.getDatabase(appContext)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao obter database, tentando limpar instância", e)
            AppDatabase.clearInstance()
            AppDatabase.getDatabase(appContext)
        }
    }

    private val turmaDao by lazy { database.turmaDao() }
    private val disciplinaDao by lazy { database.disciplinaDao() }
    private val alunoHelper by lazy { AlunoHelper(appContext) }
    private val notaRepository by lazy { NotaRepository(appContext) }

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
    ): Turma {
        return withContext(Dispatchers.IO) {
            try {
                val count = turmaDao.getTurmaCount()
                val user = FirebaseAuth.getInstance().currentUser
                val hasPaidPlan = user != null && ProStatusChecker.hasAccess(user.uid, Feature.PDFS_TURMAS)
                if (count >= 1 && !hasPaidPlan) {
                    throw IllegalStateException("O plano Grátis permite apenas 1 turma. Faça upgrade para criar mais turmas.")
                }

                if (nome.isBlank()) {
                    throw IllegalArgumentException(appContext.getString(R.string.erro_nome_turma_vazio))
                }

                val nomeTrim = nome.trim()
                val classeTrim = classe.trim()

                val jaExiste = turmaDao
                    .getTurmasSemCodigoPorNomeEClasse(nomeTrim, classeTrim)
                    .isNotEmpty()

                if (jaExiste) {
                    throw IllegalStateException(
                        appContext.getString(R.string.erro_turma_duplicada_local, nomeTrim, classeTrim)
                    )
                }

                val turma = Turma(
                    nome = nomeTrim,
                    descricao = descricao.trim(),
                    classe = classeTrim,
                    diretor = diretor.trim(),
                    cor = cor
                )
                val id = turmaDao.insertTurma(turma)
                Log.d(TAG, "Turma inserida com ID: $id")
                turma.copy(id = id)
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
                    throw IllegalArgumentException(appContext.getString(R.string.erro_nome_turma_vazio))
                }

                val updatedTurma = turma.copy(
                    nome = turma.nome.trim(),
                    descricao = turma.descricao.trim(),
                    classe = turma.classe.trim(),
                    diretor = turma.diretor.trim()
                )

                turmaDao.updateTurma(updatedTurma)
                Log.d(TAG, "Turma atualizada: ${turma.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao atualizar turma", e)
                throw e
            }
        }
    }

    /**
     * Executa a exclusão em cascata (Notas -> Disciplinas -> Alunos SQLite Legado -> Turma)
     * envolvida em uma transação para garantir que falhas não deixem o banco corrompido.
     */
    suspend fun deleteTurma(turmaId: Long) {
        withContext(Dispatchers.IO) {
            try {
                database.withTransaction {
                    // 1. Apaga as notas de cada disciplina desta turma
                    disciplinaDao.buscarPorTurmaIdSync(turmaId).forEach { disciplina ->
                        notaRepository.deleteNotasDisciplina(disciplina.id)
                    }

                    // 2. Apaga as disciplinas vinculadas
                    disciplinaDao.deletarPorTurmaId(turmaId)

                    // 3. Apaga os alunos locais da tabela SQLite legada
                    alunoHelper.deleteAlunosByTurma(turmaId)

                    // 4. Apaga a turma
                    turmaDao.deleteTurma(turmaId)
                }

                Log.d(TAG, "Turma com ID $turmaId excluída com sucesso (cascata completa)")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao excluir turma $turmaId", e)
                throw e
            }
        }
    }

    suspend fun deleteTurmaEntity(turma: Turma) {
        deleteTurma(turma.id)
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
                Log.d(TAG, "Busca por '$query' retornou ${turmas.size} turmas")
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

    suspend fun repararVinculoAlunosAposRestauro(): Int {
        return withContext(Dispatchers.IO) {
            var totalCorrigidos = 0
            try {
                val todasTurmas = turmaDao.getAllTurmas()

                for (turma in todasTurmas) {
                    val disciplinasDaTurma = disciplinaDao.buscarPorTurmaIdSync(turma.id)

                    for (disciplina in disciplinasDaTurma) {
                        if (disciplina.id != turma.id) {
                            val corrigidos = alunoHelper.corrigirVinculoAlunos(
                                disciplinaIdErrado = disciplina.id,
                                turmaIdCorreto = turma.id
                            )
                            if (corrigidos > 0) {
                                Log.d(
                                    TAG,
                                    "Turma '${turma.nome}' (id=${turma.id}): $corrigidos aluno(s) recolocado(s)"
                                )
                            }
                            totalCorrigidos += corrigidos
                        }
                    }
                }

                Log.d(TAG, "Reparo concluído: $totalCorrigidos aluno(s) corrigido(s)")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao reparar vínculo de alunos", e)
            }
            totalCorrigidos
        }
    }
}