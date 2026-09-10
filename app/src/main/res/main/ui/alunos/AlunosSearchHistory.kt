package com.ap.pautaa.main.ui.alunos

import android.content.Context

/**
 * Histórico de pesquisas recentes da tela de Alunos — máx. 5 termos, sem
 * duplicados, mais recente primeiro. Persistido em SharedPreferences (uma
 * string separada por "\n"; suficiente para 5 termos curtos, sem precisar
 * de JSON/DataStore).
 *
 * Guardado por turma (chave inclui turmaId) para não misturar sugestões de
 * turmas diferentes.
 */
private const val PREFS_NOME = "alunos_search_history"
private const val MAX_ITENS = 5

object AlunosSearchHistory {

    private fun chave(turmaId: Long) = "historico_$turmaId"

    fun carregar(context: Context, turmaId: Long): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        val bruto = prefs.getString(chave(turmaId), null) ?: return emptyList()
        return bruto.split("\n").filter { it.isNotBlank() }
    }

    /**
     * Adiciona [query] ao topo do histórico, removendo duplicados
     * (case-insensitive) e mantendo no máximo [MAX_ITENS] itens.
     */
    fun adicionar(context: Context, turmaId: Long, query: String): List<String> {
        val termo = query.trim()
        if (termo.isEmpty()) return carregar(context, turmaId)

        val atual = carregar(context, turmaId)
        val atualizado = (listOf(termo) + atual.filterNot { it.equals(termo, ignoreCase = true) })
            .take(MAX_ITENS)

        context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
            .edit()
            .putString(chave(turmaId), atualizado.joinToString("\n"))
            .apply()

        return atualizado
    }
}
