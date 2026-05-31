package com.ap.pautaa.mapas.mapas

import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.repositorio.NotaRepository

data class DisciplinaResultado(
    val nome:  String,
    val avalM: Int, val avalHM: Int,
    val posM:  Int, val posHM:  Int
)

object ResultadoAvaliacao {

    private fun ehMulher(genero: String) = genero != "H"

    private fun atIndice(trimestre: Int) = when (trimestre) {
        1 -> 4; 2 -> 10; 3 -> 16; else -> 4
    }

    suspend fun calcular(
        turmaId:          Long,
        trimestre:        Int,
        alunoHelper:      AlunoHelper,
        notaRepository:   NotaRepository,
        disciplinaHelper: DisciplinaHelper
    ): List<DisciplinaResultado> {

        val alunos      = alunoHelper.getAlunosByTurma(turmaId)
        val disciplinas = disciplinaHelper.getDisciplinasByTurma(turmaId).sortedBy { it.id }
        val avaliados   = alunos.filter { it.statusSaida != "saiu" }
        val atIdx       = atIndice(trimestre)

        return disciplinas.map { disc ->

            // 1 query por disciplina — devolve todos os alunos de uma vez
            val todasNotas = notaRepository.getNotasByDisciplina(disc.id)

            val comAT = avaliados.filter { aluno ->
                todasNotas[aluno.id]?.get(atIdx)
                    ?.replace(",", ".")
                    ?.toFloatOrNull() != null
            }

            val positivos = comAT.filter { aluno ->
                val at = todasNotas[aluno.id]?.get(atIdx)
                    ?.replace(",", ".")
                    ?.toFloatOrNull() ?: 0f
                at >= 7f
            }

            DisciplinaResultado(
                nome   = disc.nome,
                avalM  = comAT.count { ehMulher(it.genero) },
                avalHM = comAT.size,
                posM   = positivos.count { ehMulher(it.genero) },
                posHM  = positivos.size
            )
        }
    }
}