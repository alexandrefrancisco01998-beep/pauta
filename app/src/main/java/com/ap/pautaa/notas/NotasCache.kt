package com.ap.pautaa.notas


import android.util.Log
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cache in-memory de todas as notas da turma/disciplina.
 * Carregado UMA vez no onCreate — sem IO no expand/save do aluno.
 *
 * Estrutura: Map<alunoId, Map<campoIndice, valorString>>
 */
class NotasCache(private val repo: NotaRepository) {

    // cache principal: alunoId → (campoIndice → valor)
    private val cache = HashMap<Long, HashMap<Int, String>>()

    /** Carrega TODOS os alunos de uma vez. Chamar em Dispatchers.IO. */
    suspend fun preCarregar(alunoIds: List<Long>, disciplinaId: Long) =
        withContext(Dispatchers.IO) {
            for (id in alunoIds) {
                val notas = repo.getNotasByAlunoAndDisciplina(id, disciplinaId)
                cache[id] = HashMap(notas)
            }
            Log.d("NotasCache", "Pré-carregadas notas de ${alunoIds.size} alunos")
        }

    /** Lê valor de um campo. Nunca faz IO. */
    fun get(alunoId: Long, campo: Int): String =
        cache[alunoId]?.get(campo) ?: ""

    /** Atualiza cache e persiste em background. */
    suspend fun set(
        alunoId: Long,
        disciplinaId: Long,
        campo: Int,
        valor: String
    ) {
        cache.getOrPut(alunoId) { HashMap() }[campo] = valor
        withContext(Dispatchers.IO) {
            repo.saveNota(alunoId, disciplinaId, campo, valor)
        }
    }

    /** Todos os valores de um aluno como mapa imutável. */
    fun getAluno(alunoId: Long): Map<Int, String> =
        cache[alunoId] ?: emptyMap()
}