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
    var falecidosM:    Int = 0, var falecidosHM:   Int = 0,
    var totalSaidasM:  Int = 0, var totalSaidasHM: Int = 0,
    var avalM:         Int = 0, var avalHM:        Int = 0,
    var posM:          Int = 0, var posHM:         Int = 0,
    var percRelM:      String = "0.0", var percRelHM: String = "0.0",
    var percFimM:      String = "0.0", var percFimHM: String = "0.0"
)

object AproveitamentoPedagogico {

    private fun ehMulher(genero: String) = genero != "H"

    private fun motivoEh(motivo: String, vararg chaves: String) =
        chaves.any { motivo.equals(it, ignoreCase = true) }

    private fun perc(n: Int, d: Int): String {
        if (d <= 0) return "0.0"
        val valor = n * 100.0 / d
        // Evita "100.0" — quando dá cheio, mostra "100" sem casas decimais.
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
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
        // Motivos gravados pelo DialogoEntradaSaida (MotivoSaida.label):
        //   "Desistente"  → coluna Desistentes
        //   "Transferido" → coluna Transferidos
        //   "Falecido"    → coluna Falecidos
        val saidas         = alunos.filter { it.statusSaida == "saiu" }
        val desistencias   = saidas.filter { motivoEh(it.motivoSaida, "Desistente", "desistência", "desistencia") }
        val transferencias = saidas.filter { motivoEh(it.motivoSaida, "Transferido", "transferência", "transferencia") }
        val falecidos      = saidas.filter { motivoEh(it.motivoSaida, "Falecido", "falecido") }

        val desHM         = desistencias.size
        val desM          = desistencias.count   { ehMulher(it.genero) }
        val transHM       = transferencias.size
        val transM        = transferencias.count { ehMulher(it.genero) }
        val falHM         = falecidos.size
        val falM          = falecidos.count      { ehMulher(it.genero) }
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

        return ClasseData(
            nome          = turmaNome,
            matM          = matM,         matHM         = matHM,
            entM          = entM,         entHM         = entHM,
            totalM        = totalM,       totalHM       = totalHM,
            desM          = desM,         desHM         = desHM,
            transM        = transM,       transHM       = transHM,
            falecidosM    = falM,         falecidosHM   = falHM,
            totalSaidasM  = totalSaidasM, totalSaidasHM = totalSaidasHM,
            avalM         = avalM,        avalHM        = avalHM,
            posM          = posM,         posHM         = posHM,
            percRelM      = perc(avalM, matM),  percRelHM = perc(avalHM, matHM),
            percFimM      = perc(posM, avalM),  percFimHM = perc(posHM, avalHM)
        )
    }
}