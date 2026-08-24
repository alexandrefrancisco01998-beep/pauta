package com.ap.pautaa.mapas.mapas

import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.repositorio.NotaRepository

// ─── Data class ───────────────────────────────────────────────────────────────
data class ClasseData(
    var nome:          String = "",
    var matM:          Int = 0, var matHM:         Int = 0,
    var entM:          Int = 0, var entHM:         Int = 0,
    var totalM:        Int = 0, var totalHM:       Int = 0,
    var desM:          Int = 0, var desHM:         Int = 0,
    var transM:        Int = 0, var transHM:       Int = 0,
    var outrosM:       Int = 0, var outrosHM:      Int = 0,
    var totalSaidasM:  Int = 0, var totalSaidasHM: Int = 0,
    var avalM:         Int = 0, var avalHM:        Int = 0,
    var posM:          Int = 0, var posHM:         Int = 0,
    var percRelM:      String = "0.0", var percRelHM: String = "0.0",
    var percFimM:      String = "0.0", var percFimHM: String = "0.0",
    // ── Aprovação, calculada a partir das RegrasAvaliacaoTurma ──
    var aprovM:        Int = 0, var aprovHM:       Int = 0,
    var percAprovM:    String = "0.0", var percAprovHM: String = "0.0"
)

object AproveitamentoPedagogico {

    private fun ehMulher(genero: String) = genero != "H"

    private fun motivoEh(motivo: String, vararg chaves: String) =
        chaves.any { motivo.equals(it, ignoreCase = true) }

    private fun perc(n: Int, d: Int) =
        if (d > 0) String.format("%.1f", n * 100.0 / d) else "0.0"

    /** Decide se um aluno está aprovado, segundo a regra configurada para a turma. */
    private fun estaAprovado(
        alunoId:     Long,
        disciplinas: List<DisciplinaResultado>,
        regras:      RegrasAvaliacaoTurma
    ): Boolean {
        val medias = disciplinas.mapNotNull { it.mediaPorAluno[alunoId] }
        if (medias.isEmpty()) return false // sem notas em nenhuma disciplina → não avaliado, não aprovado

        return when (regras.criterioAprovacao) {
            CriterioAprovacao.MEDIA_GERAL ->
                (medias.sum() / medias.size) >= regras.mediaMinimaAprovacao

            CriterioAprovacao.MAX_DISCIPLINAS_NEGATIVAS -> {
                val negativas = medias.count { it < regras.notaMinimaPositiva }
                negativas <= regras.maxDisciplinasNegativas
            }

            CriterioAprovacao.TODAS_POSITIVAS ->
                medias.all { it >= regras.notaMinimaPositiva }
        }
    }

    fun calcular(
        turmaId:      Long,
        trimestre:    Int,
        turmaNome:    String,
        alunoHelper:  AlunoHelper,
        disciplinas:  List<DisciplinaResultado>,  // ← vem do ResultadoAvaliacao
        regras:       RegrasAvaliacaoTurma = RegrasAvaliacaoTurma()
    ): ClasseData {

        val alunos = alunoHelper.getAlunosByTurma(turmaId)

        // ── Matrículas ────────────────────────────────────────────
        val matriculados = alunos.filter { !it.entradaTardia }
        val matHM = matriculados.size
        val matM  = matriculados.count { ehMulher(it.genero) }

        // ── Entradas tardias ──────────────────────────────────────
        val entradas = alunos.filter { it.entradaTardia }
        val entHM = entradas.size
        val entM  = entradas.count { ehMulher(it.genero) }

        val totalHM = matHM + entHM
        val totalM  = matM  + entM

        // ── Saídas ────────────────────────────────────────────────
        val saidas         = alunos.filter { it.statusSaida == "saiu" }
        val desistencias   = saidas.filter { motivoEh(it.motivoSaida, "desistência","desistencia") }
        val transferencias = saidas.filter { motivoEh(it.motivoSaida, "transferência","transferencia") }
        val outrosSaida    = saidas.filter {
            !motivoEh(it.motivoSaida, "desistência","desistencia","transferência","transferencia")
        }

        val desHM         = desistencias.size
        val desM          = desistencias.count   { ehMulher(it.genero) }
        val transHM       = transferencias.size
        val transM        = transferencias.count { ehMulher(it.genero) }
        val outHM         = outrosSaida.size
        val outM          = outrosSaida.count    { ehMulher(it.genero) }
        val totalSaidasHM = saidas.size
        val totalSaidasM  = saidas.count { ehMulher(it.genero) }

        // ── Avaliados = disciplina com maior número de avaliados ──
        val discMaiorAval = disciplinas.maxByOrNull { it.avalHM }
        val avalHM = discMaiorAval?.avalHM ?: 0
        val avalM  = discMaiorAval?.avalM  ?: 0

        // ── Positivos = disciplina com maior número de positivos ──
        val discMaiorPos = disciplinas.maxByOrNull { it.posHM }
        val posHM = discMaiorPos?.posHM ?: 0
        val posM  = discMaiorPos?.posM  ?: 0

        // ── Aprovados = segundo a regra configurada para a turma ──
        val avaliadosParaAprovacao = alunos.filter { it.statusSaida != "saiu" }
        val aprovados = avaliadosParaAprovacao.filter { estaAprovado(it.id, disciplinas, regras) }
        val aprovHM = aprovados.size
        val aprovM  = aprovados.count { ehMulher(it.genero) }

        return ClasseData(
            nome          = turmaNome,
            matM          = matM,         matHM         = matHM,
            entM          = entM,         entHM         = entHM,
            totalM        = totalM,       totalHM       = totalHM,
            desM          = desM,         desHM         = desHM,
            transM        = transM,       transHM       = transHM,
            outrosM       = outM,         outrosHM      = outHM,
            totalSaidasM  = totalSaidasM, totalSaidasHM = totalSaidasHM,
            avalM         = avalM,        avalHM        = avalHM,
            posM          = posM,         posHM         = posHM,
            percRelM      = perc(avalM, matM),  percRelHM = perc(avalHM, matHM),
            percFimM      = perc(posM, avalM),  percFimHM = perc(posHM, avalHM),
            aprovM        = aprovM,       aprovHM       = aprovHM,
            percAprovM    = perc(aprovM, avalM), percAprovHM = perc(aprovHM, avalHM)
        )
    }
}