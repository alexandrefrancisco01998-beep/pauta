package com.ap.pautaa

import android.content.Context
import java.util.Calendar

fun obterTextoHorarioSimples(context: Context, horarios: List<Horario>): String {
    if (horarios.isEmpty()) return context.getString(R.string.horario_sem_horario)

    val calendar = Calendar.getInstance()
    val diaSemanaAtual = calendar.get(Calendar.DAY_OF_WEEK)
    val horaAtualMinutos = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    val horariosHoje = horarios.filter { it.dia == diaSemanaAtual }
    if (horariosHoje.isEmpty()) return context.getString(R.string.horario_sem_aulas_hoje)

    fun parseMinutos(horaStr: String?): Int {
        if (horaStr.isNullOrBlank()) return 0
        val partes = horaStr.split(":")
        if (partes.size < 2) return 0
        return partes[0].toIntOrNull()?.times(60)?.plus(partes[1].toIntOrNull() ?: 0) ?: 0
    }

    val horariosOrdenados = horariosHoje.sortedBy { parseMinutos(it.horaEntrada) }
    
    val primeiraAula = horariosOrdenados.first()
    val ultimaAula = horariosOrdenados.last()
    
    val inicioPrimeira = parseMinutos(primeiraAula.horaEntrada)
    val fimUltima = parseMinutos(ultimaAula.horaSaida)

    if (horaAtualMinutos < inicioPrimeira) {
        val disciplina = primeiraAula.disciplina ?: "Aula"
        return context.getString(R.string.horario_proxima, disciplina, primeiraAula.horaEntrada ?: "")
    }

    if (horaAtualMinutos > fimUltima) {
        return context.getString(R.string.horario_fim_aulas)
    }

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

    return context.getString(R.string.horario_de_aulas)
}