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

    // Chave estável — mesma lógica de TurmaDao.getTurmaByCodigo(). Usada
    // na restauração para reconhecer uma disciplina que já existe
    // localmente e evitar criar uma cópia.
    @Query("SELECT * FROM disciplinas WHERE codigo_unico = :codigoUnico LIMIT 1")
    suspend fun buscarPorCodigo(codigoUnico: String): Disciplina?

    // Grava o código devolvido pelo servidor após o backup — sem isto a
    // disciplina fica sempre sem código, e buscarPorCodigo nunca
    // encontra nada numa restauração futura.
    @Query("UPDATE disciplinas SET codigo_unico = :codigoUnico WHERE id = :disciplinaId")
    suspend fun atualizarCodigoUnico(disciplinaId: Long, codigoUnico: String)

    // Fallback para disciplinas criadas/restauradas antes desta correção
    // e que por isso ainda não têm codigo_unico gravado. Mesma lógica do
    // fallback por nome+classe usado em TurmaDao.
    @Query("SELECT * FROM disciplinas WHERE turmaId = :turmaId AND nome = :nome AND (codigo_unico IS NULL OR codigo_unico = '')")
    suspend fun buscarSemCodigoPorNomeNaTurma(turmaId: Long, nome: String): List<Disciplina>

    // Método síncrono para buscar disciplinas por turma preservando a ordem de cadastro/orientação
    @Query("SELECT * FROM disciplinas WHERE turmaId = :turmaId ORDER BY id ASC")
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



