package com.ap.pautaa

import android.content.Context
import java.util.Calendar

fun obterTextoHorarioSimples(context: Context, horarios: List<Horario>): String {
    // Se a turma não tem absolutamente nenhum horário configurado, dá o alerta claro
    if (horarios.isEmpty()) return context.getString(R.string.horario_sem_horario)

    val calendar = Calendar.getInstance()
    val diaSemanaAtual = calendar.get(Calendar.DAY_OF_WEEK)
    val horaAtualMinutos = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    fun parseMinutos(horaStr: String?): Int {
        if (horaStr.isNullOrBlank()) return 0
        val partes = horaStr.split(":")
        if (partes.size < 2) return 0
        return partes[0].toIntOrNull()?.times(60)?.plus(partes[1].toIntOrNull() ?: 0) ?: 0
    }

    val horariosHoje = horarios.filter { it.dia == diaSemanaAtual }
    
    if (horariosHoje.isNotEmpty()) {
        val horariosOrdenados = horariosHoje.sortedBy { parseMinutos(it.horaEntrada) }
        val primeiraAula = horariosOrdenados.first()
        val ultimaAula = horariosOrdenados.last()
        
        val inicioPrimeira = parseMinutos(primeiraAula.horaEntrada)
        val fimUltima = parseMinutos(ultimaAula.horaSaida)

        // Antes de começar a primeira aula do dia
        if (horaAtualMinutos < inicioPrimeira) {
            val disciplina = primeiraAula.disciplina ?: "Aula"
            return context.getString(R.string.horario_proxima, disciplina, primeiraAula.horaEntrada ?: "")
        }

        // A decorrer ou intervalos durante o dia
        if (horaAtualMinutos <= fimUltima) {
            for (i in 0 until horariosOrdenados.size) {
                val atual = horariosOrdenados[i]
                val inicio = parseMinutos(atual.horaEntrada)
                val fim = parseMinutos(atual.horaSaida)

                if (horaAtualMinutos in inicio..fim) {
                    val disciplina = atual.disciplina ?: "Aula"
                    return context.getString(R.string.horario_agora, disciplina)
                }

                if (i < horariosOrdenados.size - 1) {
                    val proxima = horariosOrdenados[i + 1]
                    val inicioProxima = parseMinutos(proxima.horaEntrada)
                    
                    if (horaAtualMinutos > fim && horaAtualMinutos < inicioProxima) {
                        return context.getString(R.string.horario_intervalo_ate, proxima.horaEntrada ?: "")
                    }
                }
            }
        }
    }

    // Se já passaram todas as aulas de hoje OU se hoje não tem aulas cadastradas,
    // o sistema assume o controlo proativo e busca a próxima aula válida na semana inteira.
    return buscarProximaAulaNaSemana(context, horarios, diaSemanaAtual)
}

private fun buscarProximaAulaNaSemana(context: Context, horarios: List<Horario>, diaAtual: Int): String {
    // Varrimento inteligente pelos próximos 7 dias da semana
    for (i in 1..7) {
        val proximoDia = ((diaAtual - 1 + i) % 7) + 1
        val aulasDoDia = horarios.filter { it.dia == proximoDia }.sortedBy { parseMinutosHelper(it.horaEntrada) }
        if (aulasDoDia.isNotEmpty()) {
            val proxima = aulasDoDia.first()
            val nomeDia = quandoDiaSemanaTexto(context, proximoDia)
            val disciplina = proxima.disciplina ?: "Aula"
            return "$disciplina ($nomeDia, ${proxima.horaEntrada})"
        }
    }
    return context.getString(R.string.horario_sem_aulas_hoje)
}

private fun parseMinutosHelper(horaStr: String?): Int {
    if (horaStr.isNullOrBlank()) return 0
    val partes = horaStr.split(":")
    if (partes.size < 2) return 0
    return partes[0].toIntOrNull()?.times(60)?.plus(partes[1].toIntOrNull() ?: 0) ?: 0
}

private fun quandoDiaSemanaTexto(context: Context, dia: Int): String {
    return when (dia) {
        Calendar.MONDAY -> "Seg"
        Calendar.TUESDAY -> "Ter"
        Calendar.WEDNESDAY -> "Qua"
        Calendar.THURSDAY -> "Qui"
        Calendar.FRIDAY -> "Sex"
        Calendar.SATURDAY -> "Sáb"
        else -> "Dom"
    }
}