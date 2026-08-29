package com.ap.pautaa.main.ui.notas

import android.util.Log
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

    private companion object {
        /** Alunos pré-carregados em paralelo por lote — turmas de 200+ não fazem
         *  200 idas sequenciais à base de dados, mas também não disparam tudo
         *  de uma vez (evita saturar o pool de conexões do Room/SQLite). */
        const val TAMANHO_LOTE = 25
    }

    /** Carrega TODOS os alunos de uma vez, em lotes paralelos. Chamar em Dispatchers.IO. */
    suspend fun preCarregar(alunoIds: List<Long>, disciplinaId: Long) = withContext(Dispatchers.IO) {
        alunoIds.chunked(TAMANHO_LOTE).forEach { lote ->
            lote.map { id ->
                async { id to repo.getNotasByAlunoAndDisciplina(id, disciplinaId) }
            }.awaitAll().forEach { (id, notas) -> cache[id] = HashMap(notas) }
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
