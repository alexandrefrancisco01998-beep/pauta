package com.ap.pautaa.repositorio

import android.content.Context
import androidx.lifecycle.LiveData
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.entity.Disciplina

class DisciplinaRepository(context: Context) {
    private val disciplinaDao: DisciplinaDao = AppDatabase.getDatabase(context).disciplinaDao()
    private val alunoHelper = AlunoHelper(context)
    private val notaRepository = NotaRepository(context)

    suspend fun saveDisciplina(disciplina: Disciplina): Long {
        // 1. Salva a disciplina no Room
        val novaDisciplinaId = disciplinaDao.inserir(disciplina)

        // 2. Garante que o ID gerado pelo Room esteja limpo no SQLite nativo,
        // removendo alunos/notas "fantasmas" de backups antigos associados a esse ID
        alunoHelper.deleteAlunosByTurma(novaDisciplinaId)
        notaRepository.deleteNotasDisciplina(novaDisciplinaId)

        return novaDisciplinaId
    }

    suspend fun updateDisciplina(disciplina: Disciplina) {
        disciplinaDao.atualizar(disciplina)
    }

    suspend fun deleteDisciplina(disciplina: Disciplina) {
        // Apaga alunos e notas vinculados ao ID desta disciplina antes de apagá-la
        alunoHelper.deleteAlunosByTurma(disciplina.id)
        notaRepository.deleteNotasDisciplina(disciplina.id)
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
        // Apaga os alunos e notas de cada disciplina da turma antes de deletar as disciplinas
        val disciplinas = disciplinaDao.buscarPorTurmaIdSync(turmaId)
        disciplinas.forEach { disciplina ->
            alunoHelper.deleteAlunosByTurma(disciplina.id)
            notaRepository.deleteNotasDisciplina(disciplina.id)
        }
        disciplinaDao.deletarPorTurmaId(turmaId)
    }
}