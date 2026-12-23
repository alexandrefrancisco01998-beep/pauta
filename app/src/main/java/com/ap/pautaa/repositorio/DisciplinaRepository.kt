package com.ap.pautaa.repositorio

import android.content.Context
import androidx.lifecycle.LiveData
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.entity.Disciplina

class DisciplinaRepository(context: Context) {
    private val disciplinaDao: DisciplinaDao = AppDatabase.getDatabase(context).disciplinaDao()

    suspend fun saveDisciplina(disciplina: Disciplina): Long {
        return disciplinaDao.inserir(disciplina)
    }

    suspend fun updateDisciplina(disciplina: Disciplina) {
        val idLong = disciplina.id
        val existente = if (idLong > 0) disciplinaDao.buscarPorId(idLong) else null
        val codigoManter = disciplina.codigo_unico ?: existente?.codigo_unico
        
        disciplinaDao.atualizar(
            disciplina.copy(codigo_unico = codigoManter)
        )
    }

    suspend fun deleteDisciplina(disciplina: Disciplina) {
        disciplinaDao.deletar(disciplina)
    }

    suspend fun getDisciplinaById(id: Long): Disciplina? {
        return disciplinaDao.buscarPorId(id)
    }

    fun getAllDisciplinas(): LiveData<List<Disciplina>> {
        return disciplinaDao.buscarTodas()
    }

    fun getDisciplinasByTurmaLive(turmaId: Long): LiveData<List<Disciplina>> {
        return disciplinaDao.buscarPorTurmaId(turmaId)
    }

    suspend fun deleteDisciplinasByTurmaId(turmaId: Long) {
        disciplinaDao.deletarPorTurmaId(turmaId)
    }
}
