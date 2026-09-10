package com.ap.pautaa.main.ui.horario

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.HorarioHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

class HorarioViewModel(application: Application) : AndroidViewModel(application) {

    private val dbHelper = HorarioHelper(application.applicationContext)

    private val _celulas = MutableStateFlow<List<CelulaHorario>>(emptyList())
    val celulas: StateFlow<List<CelulaHorario>> = _celulas.asStateFlow()

    fun carregarHorario(turmaId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val dados = dbHelper.getHorario(turmaId).map {
                CelulaHorario(
                    linha = it.linha,
                    dia = it.dia,
                    horaEntrada = it.horaEntrada ?: "00:00",
                    horaSaida = it.horaSaida ?: "00:00",
                    disciplina = it.disciplina ?: ""
                )
            }
            _celulas.value = dados
        }
    }

    fun salvarHora(turmaId: Long, linha: Int, horaEntrada: String, horaSaida: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dbHelper.addHorario(turmaId, linha, 0, horaEntrada, horaSaida, null)
            carregarHorario(turmaId)
        }
    }

    fun salvarDisciplina(turmaId: Long, linha: Int, dia: Int, texto: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val celulaHora = _celulas.value.find { it.linha == linha && it.dia == 0 }
            val horaEntrada = celulaHora?.horaEntrada ?: "00:00"
            val horaSaida = celulaHora?.horaSaida ?: "00:00"

            dbHelper.addHorario(turmaId, linha, dia, horaEntrada, horaSaida, texto.trim())
            carregarHorario(turmaId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        dbHelper.close()
    }

    companion object {
        fun obterDiaAtual() : Int {
            return when (LocalDate.now().dayOfWeek) {
                DayOfWeek.MONDAY -> 1
                DayOfWeek.TUESDAY -> 2
                DayOfWeek.WEDNESDAY -> 3
                DayOfWeek.THURSDAY -> 4
                DayOfWeek.FRIDAY -> 5
                DayOfWeek.SATURDAY -> 6
                else -> -1
            }
        }

        fun isCurrentTime(startStr: String, endStr: String): Boolean {
            return try {
                val agora = LocalTime.now()
                val inicio = LocalTime.parse(startStr)
                val fim = LocalTime.parse(endStr)
                !agora.isBefore(inicio) && !agora.isAfter(fim)
            } catch (e: DateTimeParseException) {
                false
            }
        }
    }
}