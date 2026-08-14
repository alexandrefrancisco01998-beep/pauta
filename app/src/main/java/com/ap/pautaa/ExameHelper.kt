package com.ap.pautaa

import android.content.Context

/**
 * Wrapper simplificado para gerenciar exames
 * Todas as operações são delegadas ao MTHelper
 */
class ExameHelper(context: Context) {

    private val mtHelper = MTHelper(context)

    /**
     * Lançar nota de exame (1ª ou 2ª chamada)
     * @param alunoId ID do aluno
     * @param disciplinaId ID da disciplina
     * @param nota Nota do exame (0 a 20)
     * @param chamada Número da chamada (1 ou 2)
     */
    fun lancarExame(
        alunoId: Long,
        disciplinaId: Long,
        nota: Float,
        chamada: Int
    ): Boolean {
        return mtHelper.lancarExame(alunoId, disciplinaId, nota, chamada)
    }

    /**
     * Obter nota de exame de um aluno específico
     */
    fun obterExameAluno(
        alunoId: Long,
        disciplinaId: Long,
        chamada: Int
    ): ExameData? {
        return mtHelper.obterExameAluno(alunoId, disciplinaId, chamada)
    }

    /**
     * Obter todos os exames de uma disciplina
     * @param chamada Se especificado, filtra por chamada (1 ou 2)
     */
    fun obterExamesDisciplina(
        disciplinaId: Long,
        chamada: Int? = null
    ): List<ExameData> {
        return mtHelper.obterExamesDisciplina(disciplinaId, chamada)
    }

    /**
     * Remover exame de um aluno
     */
    fun removerExame(
        alunoId: Long,
        disciplinaId: Long,
        chamada: Int
    ): Boolean {
        return mtHelper.removerExame(alunoId, disciplinaId, chamada)
    }

    /**
     * Obter estatísticas dos exames
     */
    fun obterEstatisticas(
        disciplinaId: Long,
        chamada: Int
    ): Map<String, Any> {
        return mtHelper.obterEstatisticasExames(disciplinaId, chamada)
    }

    /**
     * Verificar se aluno já fez exame
     */
    fun alunoFezExame(
        alunoId: Long,
        disciplinaId: Long,
        chamada: Int
    ): Boolean {
        return obterExameAluno(alunoId, disciplinaId, chamada) != null
    }

    /**
     * Obter nota final do aluno considerando MT e Exames
     * Regra: Se reprovou (MF < 10), pode fazer exame
     * Nota Final = (MF + Exame) / 2
     */
    fun calcularNotaFinalComExame(
        alunoId: Long,
        turmaId: Long,
        disciplinaId: Long
    ): Float? {
        // Obter média final (MT)
        val mtData = mtHelper.obterMTAluno(alunoId, turmaId, disciplinaId)
        val mediaFinal = mtData?.mediaFinal ?: return null

        // Se passou, não precisa de exame
        if (mediaFinal >= 10) {
            return mediaFinal
        }

        // Verificar se fez exame (tentar 1ª chamada primeiro)
        var exame = obterExameAluno(alunoId, disciplinaId, 1)

        // Se não fez 1ª chamada, tentar 2ª chamada
        if (exame == null) {
            exame = obterExameAluno(alunoId, disciplinaId, 2)
        }

        // Se não fez nenhum exame, retornar a média final
        if (exame == null) {
            return mediaFinal
        }

        // Calcular nota final com exame
        return (mediaFinal + exame.nota) / 2
    }



}