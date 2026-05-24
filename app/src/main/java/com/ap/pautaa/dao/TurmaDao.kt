
// 2. TurmaDao.kt - Data Access Object
package com.ap.pautaa.dao



import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import com.ap.pautaa.entity.Turma

@Dao
interface TurmaDao {

    @Query("SELECT * FROM turmas ORDER BY nome ASC")
    suspend fun getAllTurmas(): List<Turma>

    @Query("SELECT * FROM turmas WHERE id = :turmaId")
    suspend fun getTurmaById(turmaId: Long): Turma?

    @Query("SELECT * FROM turmas WHERE nome LIKE '%' || :searchQuery || '%' ORDER BY nome ASC")
    suspend fun searchTurmas(searchQuery: String): List<Turma>

    //  Buscar por código único
    @Query("SELECT * FROM turmas WHERE codigo_unico = :codigoUnico LIMIT 1")
    suspend fun getTurmaByCodigo(codigoUnico: String): Turma?

    @Insert
    suspend fun insertTurma(turma: Turma): Long

    @Update
    suspend fun updateTurma(turma: Turma)

    @Query("DELETE FROM turmas WHERE id = :turmaId")
    suspend fun deleteTurma(turmaId: Long)

    @Delete
    suspend fun deleteTurmaEntity(turma: Turma)

    @Query("SELECT COUNT(*) FROM turmas")
    suspend fun getTurmaCount(): Int
}
