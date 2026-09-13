package com.ap.pautaa.repositorio

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

// ================================================================
// ENTIDADE
// ================================================================
@Entity(
    tableName = "notas",
    primaryKeys = ["alunoId", "disciplinaId", "campoIndice"]
)
data class Nota(
    val alunoId: Long,
    val disciplinaId: Long,
    val campoIndice: Int,
    val valor: String
)

// ================================================================
// DAO
// ================================================================
@Dao
interface NotaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNota(nota: Nota)

    @Query("SELECT * FROM notas WHERE alunoId = :alunoId AND disciplinaId = :disciplinaId")
    suspend fun getNotasByAlunoAndDisciplina(alunoId: Long, disciplinaId: Long): List<Nota>

    @Query("""
        DELETE FROM notas
        WHERE alunoId = :alunoId
          AND disciplinaId = :disciplinaId
          AND campoIndice = :campoIndice
    """)
    suspend fun deleteNota(alunoId: Long, disciplinaId: Long, campoIndice: Int)

    @Query("DELETE FROM notas WHERE alunoId = :alunoId AND disciplinaId = :disciplinaId")
    suspend fun deleteTodasNotasAlunoDisciplina(alunoId: Long, disciplinaId: Long)
    @Query("SELECT * FROM notas WHERE disciplinaId = :disciplinaId")
    suspend fun getNotasByDisciplina(disciplinaId: Long): List<Nota>
    @Query("DELETE FROM notas WHERE disciplinaId = :disciplinaId")
    suspend fun deleteTodasNotasDisciplina(disciplinaId: Long)
}

// ================================================================
// BASE DE DADOS
// ================================================================
@Database(entities = [Nota::class], version = 1, exportSchema = false)
abstract class NotaDatabase : RoomDatabase() {

    abstract fun notaDao(): NotaDao

    companion object {
        @Volatile
        private var INSTANCE: NotaDatabase? = null

        fun getDatabase(context: Context): NotaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NotaDatabase::class.java,
                    "notas_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

// ================================================================
// REPOSITÓRIO
// ================================================================
class NotaRepository(context: Context) {

    private val notaDao: NotaDao = NotaDatabase.getDatabase(context).notaDao()

    /**
     * Guarda uma nota.
     * Se [valor] estiver em branco, apaga o registo — evita guardar strings vazias.
     */
    suspend fun saveNota(
        alunoId: Long,
        disciplinaId: Long,
        campoIndice: Int,
        valor: String
    ) {
        if (valor.isBlank()) {
            notaDao.deleteNota(alunoId, disciplinaId, campoIndice)
        } else {
            notaDao.insertNota(Nota(alunoId, disciplinaId, campoIndice, valor))
        }
    }

    /**
     * Devolve todas as notas de um aluno numa disciplina como mapa [campoIndice -> valor].
     */
    suspend fun getNotasByAlunoAndDisciplina(
        alunoId: Long,
        disciplinaId: Long
    ): Map<Int, String> {
        return notaDao
            .getNotasByAlunoAndDisciplina(alunoId, disciplinaId)
            .associate { it.campoIndice to it.valor }
    }
    suspend fun getNotasByDisciplina(disciplinaId: Long): Map<Long, Map<Int, String>> {
        return notaDao.getNotasByDisciplina(disciplinaId)
            .groupBy { it.alunoId }
            .mapValues { (_, notas) ->
                notas.associate { it.campoIndice to it.valor }
            }
    }
    /**
     * Apaga todas as notas de um aluno numa disciplina (ex.: ao remover aluno da turma).
     */
    suspend fun deleteNotasAlunoDisciplina(alunoId: Long, disciplinaId: Long) {
        notaDao.deleteTodasNotasAlunoDisciplina(alunoId, disciplinaId)
    }

    /**
     * Apaga todas as notas de uma disciplina inteira (ex.: ao remover disciplina).
     */
    suspend fun deleteNotasDisciplina(disciplinaId: Long) {
        notaDao.deleteTodasNotasDisciplina(disciplinaId)
    }
}



