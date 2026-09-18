package com.ap.pautaa.repositorio

import android.content.Context
import android.util.Log
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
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
    private val disciplinaDao by lazy { database.disciplinaDao() }
    private val alunoHelper by lazy { AlunoHelper(context) }
    private val notaRepository by lazy { NotaRepository(context) }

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

    // Antes devolvia Long (só o id). Passa a devolver a Turma completa
    // porque o Onboarding (ver TurmaViewModel.addTurmaEAguardar) precisa da
    // Turma criada diretamente, sem ter de recarregar a lista e adivinhar
    // qual é a nova pelo nome/classe.
    suspend fun addTurma(
        nome: String,
        descricao: String,
        classe: String,
        diretor: String,
        cor: String = "rounded_white_bg"
    ): Turma {
        return withContext(Dispatchers.IO) {
            try {
                if (nome.isBlank()) {
                    throw IllegalArgumentException(context.getString(R.string.erro_nome_turma_vazio))
                }

                val nomeTrim = nome.trim()
                val classeTrim = classe.trim()

                // Impede criar duas turmas locais iguais (mesmo nome +
                // mesma classe) — cobre o caso de duplo toque no botão
                // "Criar" ou de o usuário esquecer que já criou a turma.
                // Usa a mesma checagem "sem código" do fluxo de
                // restauração, já que turma criada manualmente nunca tem
                // codigo_unico.
                val jaExiste = turmaDao
                    .getTurmasSemCodigoPorNomeEClasse(nomeTrim, classeTrim)
                    .isNotEmpty()
                if (jaExiste) {
                    throw IllegalStateException(context.getString(R.string.erro_turma_duplicada_local, nomeTrim, classeTrim))
                }

                val turma = Turma(
                    nome      = nomeTrim,
                    descricao = descricao.trim(),
                    classe    = classeTrim,
                    diretor   = diretor.trim(),
                    cor       = cor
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
                    throw IllegalArgumentException(context.getString(R.string.erro_nome_turma_vazio))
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
                // 1. Apaga as notas de cada disciplina desta turma (senão ficam
                //    presas a um disciplinaId cuja disciplina já não existe).
                disciplinaDao.buscarPorTurmaIdSync(turmaId).forEach { disciplina ->
                    notaRepository.deleteNotasDisciplina(disciplina.id)
                }

                // 2. Apaga as disciplinas desta turma (a query já existia no
                //    DAO, mas nunca era chamada a partir daqui).
                disciplinaDao.deletarPorTurmaId(turmaId)

                // 3. Apaga os alunos locais desta turma (tabela SQLite legada,
                //    gerida pelo AlunoHelper — fora do Room). Sem isto, os
                //    alunos ficam órfãos e reaparecem numa turma nova caso o
                //    ID desta turma volte a ser atribuído no futuro.
                alunoHelper.deleteAlunosByTurma(turmaId)

                // 4. Só agora apaga a turma em si.
                turmaDao.deleteTurma(turmaId)

                Log.d(TAG, "Turma com ID $turmaId excluída (com alunos, disciplinas e notas)")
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
                Log.d(TAG, "Busca por '${query}' retornou${turmas.size} turmas")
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

    /**
     * Reparo pontual para dados gravados pelo bug antigo do
     * RestaurarBackupViewModel: alunos restaurados ficaram com
     * disciplina_id = id da tabela `disciplinas` (Room) em vez de
     * disciplina_id = turmaId, que é a convenção que o resto do app usa
     * (ver AlunoHelper.getAlunosByTurma / AlunosScreen).
     *
     * Isso podia fazer uma turma NOVA "herdar" alunos de uma turma
     * restaurada antiga, por colisão acidental entre o próximo turmaId
     * livre e um disciplina_id órfão deixado pelo restore.
     *
     * Não altera nenhum schema Room — só corrige linhas na tabela SQLite
     * legada `aluno`, via AlunoHelper. Seguro para chamar mais de uma vez
     * (idempotente): turmas já corretas não têm nada a corrigir.
     *
     * Chame isto uma única vez (ex.: botão "Corrigir dados" nas
     * definições, ou automaticamente logo após abrir o app, uma vez).
     *
     * Retorna quantos alunos foram corrigidos, para poder mostrar
     * feedback ao professor (ex.: "12 alunos recolocados na turma certa").
     */
    suspend fun repararVinculoAlunosAposRestauro(): Int {
        return withContext(Dispatchers.IO) {
            var totalCorrigidos = 0
            try {
                val todasTurmas = turmaDao.getAllTurmas()

                for (turma in todasTurmas) {
                    val disciplinasDaTurma = disciplinaDao.buscarPorTurmaIdSync(turma.id)

                    for (disciplina in disciplinasDaTurma) {
                        // Se disciplina.id != turma.id, esse é exatamente o
                        // padrão do bug: os alunos dessa disciplina podem
                        // estar gravados com disciplina_id = disciplina.id
                        // em vez de disciplina_id = turma.id.
                        val corrigidos = alunoHelper.corrigirVinculoAlunos(
                            disciplinaIdErrado = disciplina.id,
                            turmaIdCorreto = turma.id
                        )
                        if (corrigidos > 0) {
                            Log.d(
                                TAG,
                                "Turma '${turma.nome}' (id=${turma.id}): " +
                                        "$corrigidos aluno(s) recolocado(s) (vinham de disciplina.id=${disciplina.id})"
                            )
                        }
                        totalCorrigidos += corrigidos
                    }
                }

                Log.d(TAG, "Reparo concluído: $totalCorrigidos aluno(s) corrigido(s) no total")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao reparar vínculo de alunos", e)
            }
            totalCorrigidos
        }
    }

    suspend fun deleteTurmaEntity(turma: Turma) {
        withContext(Dispatchers.IO) {
            try {
                // Mesma limpeza em cascata de deleteTurma(id) — este método
                // apaga pela entidade em vez do ID, mas o efeito tem de ser
                // o mesmo, senão volta a deixar alunos/disciplinas órfãos.
                disciplinaDao.buscarPorTurmaIdSync(turma.id).forEach { disciplina ->
                    notaRepository.deleteNotasDisciplina(disciplina.id)
                }
                disciplinaDao.deletarPorTurmaId(turma.id)
                alunoHelper.deleteAlunosByTurma(turma.id)

                turmaDao.deleteTurmaEntity(turma)
                Log.d(TAG, "Turma ${turma.nome} excluída (com alunos, disciplinas e notas)")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao excluir entidade turma", e)
                throw e
            }
        }
    }
}