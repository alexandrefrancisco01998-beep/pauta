package com.ap.pautaa.mapas.mapas

import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.repositorio.NotaRepository

data class DisciplinaResultado(
    val nome: String,
    val avalM: Int,
    val avalHM: Int,
    val posM: Int,
    val posHM: Int,
    /** Notas médias por aluno nesta disciplina. */
    val mediaPorAluno: Map<Long, Float> = emptyMap()
)

object ResultadoAvaliacao {

    private fun ehMulher(genero: String): Boolean =
        genero != "H"

    private fun atIndice(trimestre: Int): Int =
        when (trimestre) {
            1 -> 4
            2 -> 10
            3 -> 16
            else -> 4
        }

    private fun indicesTrimestre(trimestre: Int): IntRange =
        when (trimestre) {
            1 -> 0..4
            2 -> 6..10
            3 -> 12..16
            else -> 0..4
        }

    /**
     * Lê uma nota do mapa retornado pelo NotaRepository.
     *
     * Estrutura esperada:
     * alunoId -> (indice -> valor)
     */
    private fun nota(
        notas: Map<Int, String>?,
        indice: Int
    ): Float? {
        return notas
            ?.get(indice)
            ?.replace(",", ".")
            ?.toFloatOrNull()
    }

    suspend fun calcular(
        turmaId: Long,
        trimestre: Int,
        alunoHelper: AlunoHelper,
        notaRepository: NotaRepository,
        disciplinaHelper: DisciplinaHelper,
        regras: RegrasAvaliacaoTurma = RegrasAvaliacaoTurma()
    ): List<DisciplinaResultado> {

        val alunos = alunoHelper
            .getAlunosByTurma(turmaId)

        val disciplinas = disciplinaHelper
            .getDisciplinasByTurma(turmaId)
            .sortedBy { it.id }

        val avaliados = alunos.filter {
            it.statusSaida != "saiu"
        }

        val indiceAT = atIndice(trimestre)
        val indices = indicesTrimestre(trimestre)

        return disciplinas.map { disciplina ->

            // Map<Long, Map<Int, String>>
            val todasNotas = notaRepository.getNotasByDisciplina(disciplina.id)

            val alunosAvaliados = avaliados.filter { aluno ->

                val notasAluno = todasNotas[aluno.id]

                when (regras.criterioAvaliado) {

                    CriterioAvaliado.APENAS_AT -> {
                        nota(notasAluno, indiceAT) != null
                    }

                    CriterioAvaliado.QUALQUER_NOTA_LANCADA -> {
                        indices.any { indice ->
                            nota(notasAluno, indice) != null
                        }
                    }
                }
            }

            val positivos = alunosAvaliados.filter { aluno ->

                val at = nota(
                    todasNotas[aluno.id],
                    indiceAT
                ) ?: 0f

                at >= regras.notaMinimaPositiva
            }

            val medias = alunosAvaliados.associate { aluno ->

                aluno.id to (
                        nota(
                            todasNotas[aluno.id],
                            indiceAT
                        ) ?: 0f
                        )
            }

            DisciplinaResultado(
                nome = disciplina.nome,
                avalM = alunosAvaliados.count { ehMulher(it.genero) },
                avalHM = alunosAvaliados.size,
                posM = positivos.count { ehMulher(it.genero) },
                posHM = positivos.size,
                mediaPorAluno = medias
            )
        }
    }
}