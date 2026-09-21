package com.ap.pautaa

import android.content.Context
import java.util.Calendar

fun obterTextoHorarioSimples(context: Context, horarios: List<Horario>): String {
    // Se a turma não tem absolutamente nenhum horário configurado
    if (horarios.isEmpty()) return context.getString(R.string.horario_sem_horario)

    val calendar = Calendar.getInstance()
    // Ajuste do Calendar.DAY_OF_WEEK para corresponder ao padrão do app (Segunda = 1 ... Sábado = 6)
    // No Java Calendar, Domingo = 1, Segunda = 2, ..., Sábado = 7. 
    // Mapeando para o padrão do app: Segunda(2)->1, Terça(3)->2, ..., Sábado(7)->6, Domingo(1)->7
    val diaJava = calendar.get(Calendar.DAY_OF_WEEK)
    val diaSemanaAtual = when (diaJava) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAAY -> 4 // Nota: mantenha o seu enum/mapeamento existente se diferir, ex: Calendar.THURSDAY -> 4
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 7 // Domingo ou outro
    }

    val horaAtualMinutos = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    fun parseMinutos(horaStr: String?): Int {
        if (horaStr.isNullOrBlank()) return 0
        val partes = horaStr.split(":")
        if (partes.size < 2) return 0
        return (partes[0].toIntOrNull() ?: 0) * 60 + (partes[1].toIntOrNull() ?: 0)
    }

    // Filtra rigorosamente apenas os horários do dia atual da semana
    val horariosHoje = horarios.filter { it.dia == diaSemanaAtual }

    if (horariosHoje.isNotEmpty()) {
        val horariosOrdenados = horariosHoje.sortedBy { parseMinutos(it.horaEntrada) }
        val primeiraAula = horariosOrdenados.first()
        val ultimaAula = horariosOrdenados.last()

        val inicioPrimeira = parseMinutos(primeiraAula.horaEntrada)
        val fimUltima = parseMinutos(ultimaAula.horaSaida)

        // 1. Antes da primeira aula do dia
        if (horaAtualMinutos < inicioPrimeira) {
            val disciplina = primeiraAula.disciplina?.takeIf { it.isNotBlank() } ?: "Aula"
            return context.getString(R.string.horario_proxima, disciplina, primeiraAula.horaEntrada ?: "")
        }

        // 2. Durante o período de aulas (a decorrer ou intervalos)
        if (horaAtualMinutos <= fimUltima) {
            for (i in horariosOrdenados.indices) {
                val atual = horariosOrdenados[i]
                val inicio = parseMinutos(atual.horaEntrada)
                val fim = parseMinutos(atual.horaSaida)

                // Verifica se a hora atual está estritamente dentro da aula
                if (horaAtualMinutos in inicio..fim) {
                    val disciplina = atual.disciplina?.takeIf { it.isNotBlank() } ?: "Aula"
                    return context.getString(R.string.horario_agora, disciplina)
                }

                // Verifica se está no intervalo entre esta aula e a próxima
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

    // 3. Se já passaram todas as aulas de hoje OU se hoje não há aulas cadastradas, 
    // busca de forma transparente a próxima aula válida na semana inteira sem inventar dados.
    return buscarProximaAulaNaSemana(context, horarios, diaSemanaAtual)
}

private fun buscarProximaAulaNaSemana(context: Context, horarios: List<Horario>, diaAtual: Int): String {
    fun parseMinutosHelper(horaStr: String?): Int {
        if (horaStr.isNullOrBlank()) return 0
        val partes = horaStr.split(":")
        if (partes.size < 2) return 0
        return (partes[0].toIntOrNull() ?: 0) * 60 + (partes[1].toIntOrNull() ?: 0)
    }

    // Varredura inteligente pelos próximos 6 dias seguintes
    for (i in 1..6) {
        val proximoDia = ((diaAtual - 1 + i) % 6) + 1 // Considerando ciclo de 6 dias úteis/semana (1 a 6)
        val aulasDoDia = horarios.filter { it.dia == proximoDia }.sortedBy { parseMinutosHelper(it.horaEntrada) }
        
        if (aulasDoDia.isNotEmpty()) {
            val proxima = aulasDoDia.first()
            val nomeDia = quandoDiaSemanaTexto(context, proximoDia)
            val disciplina = proxima.disciplina?.takeIf { it.isNotBlank() } ?: "Aula"
            return "$disciplina ($nomeDia, ${proxima.horaEntrada})"
        }
    }
    
    // Retorno seguro caso a turma não possua nenhuma aula em toda a semana cadastrada
    return context.getString(R.string.horario_sem_aulas_hoje)
}

private fun quandoDiaSemanaTexto(context: Context, dia: Int): String {
    return when (dia) {
        1 -> "Seg"
        2 -> "Ter"
        3 -> "Qua"
        4 -> "Qui"
        5 -> "Sex"
        6 -> "Sáb"
        else -> "Dom"
    }
}