package com.ap.pautaa

import android.content.Context

/**
 * Wrapper simplificado para gerenciar exames.
 * Todas as operações são delegadas ao MTHelper.
 */
class ExameHelper(context: Context) {

    private val mtHelper = MTHelper(context)

    fun lancarExame(
        alunoId: Long,
        disciplinaId: Long,
        nota: Float,
        chamada: Int
    ): Boolean {
        return mtHelper.lancarExame(
            alunoId,
            disciplinaId,
            nota,
            chamada
        )
    }

    fun obterExameAluno(
        alunoId: Long,
        disciplinaId: Long,
        chamada: Int
    ): ExameData? {
        return mtHelper.obterExameAluno(
            alunoId,
            disciplinaId,
            chamada
        )
    }

    fun obterExamesDisciplina(
        disciplinaId: Long,
        chamada: Int? = null
    ): List<ExameData> {
        return mtHelper.obterExamesDisciplina(
            disciplinaId,
            chamada
        )
    }

    fun removerExame(
        alunoId: Long,
        disciplinaId: Long,
        chamada: Int
    ): Boolean {
        return mtHelper.removerExame(
            alunoId,
            disciplinaId,
            chamada
        )
    }

    fun obterEstatisticas(
        disciplinaId: Long,
        chamada: Int
    ): Map<String, Any> {
        return mtHelper.obterEstatisticasExames(
            disciplinaId,
            chamada
        )
    }

    fun alunoFezExame(
        alunoId: Long,
        disciplinaId: Long,
        chamada: Int
    ): Boolean {
        return obterExameAluno(
            alunoId,
            disciplinaId,
            chamada
        ) != null
    }

    fun calcularNotaFinalComExame(
        alunoId: Long,
        turmaId: Long,
        disciplinaId: Long
    ): Float? {

        val mtData = mtHelper.obterMTAluno(
            alunoId,
            turmaId,
            disciplinaId
        )

        val mediaFinal = mtData?.mediaFinal ?: return null

        if (mediaFinal >= 10) {
            return mediaFinal
        }

        var exame = obterExameAluno(
            alunoId,
            disciplinaId,
            1
        )

        if (exame == null) {
            exame = obterExameAluno(
                alunoId,
                disciplinaId,
                2
            )
        }

        if (exame == null) {
            return mediaFinal
        }

        return (mediaFinal + exame.nota) / 2
    }
}
