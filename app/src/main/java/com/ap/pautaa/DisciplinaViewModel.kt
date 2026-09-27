package com.ap.pautaa

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.repositorio.DisciplinaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DisciplinaViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DisciplinaRepository(application)

    fun inserirDisciplina(disciplina: Disciplina) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDisciplina(disciplina)
        }
    }

    fun atualizarDisciplina(disciplina: Disciplina) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateDisciplina(disciplina)
        }
    }

    fun deletarDisciplina(disciplina: Disciplina) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteDisciplina(disciplina)
        }
    }

    fun buscarDisciplinasPorTurmaId(turmaId: Long): LiveData<List<Disciplina>> {
        return repository.getDisciplinasByTurmaLive(turmaId)
    }

    fun deletarDisciplinasPorTurmaId(turmaId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteDisciplinasByTurmaId(turmaId)
        }
    }
}
