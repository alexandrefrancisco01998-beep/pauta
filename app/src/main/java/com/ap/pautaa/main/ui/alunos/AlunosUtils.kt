package com.ap.pautaa.main.ui.alunos

import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun timestamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

fun nomeExportacao(nomeClasse: String, nomeTurma: String, filtro: FiltroExportacao): String {
    val sufixo = when (filtro) {
        FiltroExportacao.TODOS      -> "todos"
        FiltroExportacao.MASCULINO  -> "masculino"
        FiltroExportacao.FEMININO   -> "feminino"
    }
    return "lista_${nomeClasse}_${sufixo}_${timestamp()}.pdf"
}

fun handleMassAdd(
    alunoHelper: AlunoHelper,
    turmaId: Long,
    nomeClasse: String,
    nomes: List<Pair<String, String>>,
    onDone: () -> Unit
) {
    val numClasse = Regex("\\d+").find(nomeClasse)?.value?.toIntOrNull() ?: 0
    fun gerarIdade(classe: Int): Int = when (classe) {
        in 1..2  -> (6..8).random()
        in 3..5  -> (9..11).random()
        in 6..7  -> (12..14).random()
        in 8..12 -> (15..19).random()
        else     -> (10..14).random()
    }
    val existentes = alunoHelper.getAlunosByDisciplina(turmaId).map { it.nome.trim().lowercase() }.toSet()
    val jaAdicionados = mutableSetOf<String>()
    nomes.forEach { (nomeRaw, genero) ->
        val nome = nomeRaw.trim()
        val lower = nome.lowercase()
        if (lower.isNotEmpty() && lower !in existentes && lower !in jaAdicionados) {
            jaAdicionados += lower
            alunoHelper.addAluno(
                Aluno(
                    id = 0, nome = nome, idade = gerarIdade(numClasse), genero = genero,
                    disciplinaId = turmaId
                )
            )
        }
    }
    onDone()
}
