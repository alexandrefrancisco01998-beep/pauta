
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

    // Grava o código único devolvido pelo servidor após o backup, para
    // que uma futura restauração consiga casar esta turma via
    // getTurmaByCodigo() e não crie uma cópia duplicada.
    @Query("UPDATE turmas SET codigo_unico = :codigoUnico WHERE id = :turmaId")
    suspend fun atualizarCodigoUnico(turmaId: Long, codigoUnico: String)

    // Fallback para quando a turma foi enviada ao backup ANTES desta
    // correção e por isso ainda não tem codigo_unico gravado
    // localmente. Usado só para achar candidatas a duplicata por
    // nome + classe; a decisão final continua no ViewModel.
    @Query("SELECT * FROM turmas WHERE nome = :nome AND classe = :classe AND (codigo_unico IS NULL OR codigo_unico = '')")
    suspend fun getTurmasSemCodigoPorNomeEClasse(nome: String, classe: String): List<Turma>

    @Query("DELETE FROM turmas WHERE id = :turmaId")
    suspend fun deleteTurma(turmaId: Long)

    @Delete
    suspend fun deleteTurmaEntity(turma: Turma)

    @Query("SELECT COUNT(*) FROM turmas")
    suspend fun getTurmaCount(): Int
}
