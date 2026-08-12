package com.ap.pautaa.dao


import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ap.pautaa.entity.Disciplina

@Dao

interface DisciplinaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserir(disciplina: Disciplina): Long

    @Update
    suspend fun atualizar(disciplina: Disciplina)

    @Delete
    suspend fun deletar(disciplina: Disciplina)

    @Query("SELECT * FROM disciplinas WHERE id = :id")
    suspend fun buscarPorId(id: Long): Disciplina?

    @Query("SELECT * FROM disciplinas WHERE turmaId = :turmaId")
    fun buscarPorTurmaId(turmaId: Long): LiveData<List<Disciplina>>

    // Método síncrono para buscar disciplinas por turma (para usar no PDF)
    @Query("SELECT * FROM disciplinas WHERE turmaId = :turmaId ORDER BY nome ASC")
    suspend fun buscarPorTurmaIdSync(turmaId: Long): List<Disciplina>

    @Query("SELECT * FROM disciplinas ORDER BY nome ASC")
    fun buscarTodas(): LiveData<List<Disciplina>>

    @Query("DELETE FROM disciplinas WHERE turmaId = :turmaId")
    suspend fun deletarPorTurmaId(turmaId: Long)


        @Query("SELECT * FROM disciplinas ORDER BY nome ASC")
        suspend fun buscarTodasSync(): List<Disciplina>


        @Query("SELECT COUNT(*) FROM disciplinas")
        suspend fun contarDisciplinas(): Int

        @Query("SELECT COUNT(*) FROM disciplinas WHERE turmaId = :turmaId")
        suspend fun contarDisciplinasPorTurma(turmaId: Long): Int

}



