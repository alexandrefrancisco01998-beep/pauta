package com.ap.pautaa
import android.content.Context
import androidx.lifecycle.LiveData
import kotlinx.coroutines.runBlocking
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.entity.Disciplina


class DisciplinaHelper(context: Context) {

    private val disciplinaDao: DisciplinaDao

    init {
        // Assumindo que você tem um AppDatabase configurado
        val database = AppDatabase.getDatabase(context)
        disciplinaDao = database.disciplinaDao()
    }

    // Método síncrono para buscar disciplinas por turma (para usar no PDF)
    fun getDisciplinasByTurma(turmaId: Long): List<Disciplina> {
        return runBlocking {
            // Como o DAO retorna LiveData, precisamos de uma consulta direta
            disciplinaDao.buscarPorTurmaIdSync(turmaId)
        }
    }

    // Método assíncrono para observar disciplinas
    fun getDisciplinasByTurmaLiveData(turmaId: Long): LiveData<List<Disciplina>> {
        return disciplinaDao.buscarPorTurmaId(turmaId)
    }

    // Outros métodos úteis
    suspend fun inserir(disciplina: Disciplina): Long {
        return disciplinaDao.inserir(disciplina)
    }

    suspend fun atualizar(disciplina: Disciplina) {
        disciplinaDao.atualizar(disciplina)
    }

    suspend fun deletar(disciplina: Disciplina) {
        disciplinaDao.deletar(disciplina)
    }

    suspend fun buscarPorId(id: Long): Disciplina? {
        return disciplinaDao.buscarPorId(id)
    }

    fun buscarTodas(): LiveData<List<Disciplina>> {
        return disciplinaDao.buscarTodas()
    }

    suspend fun deletarPorTurmaId(turmaId: Long) {
        disciplinaDao.deletarPorTurmaId(turmaId)
    }
}
