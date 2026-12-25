package com.ap.pautaa.dao

import androidx.room.*
import com.ap.pautaa.entity.Nota
@Dao
interface NotaDao {

    @Query("""
        SELECT * FROM notas 
        WHERE alunoId = :alunoId 
        AND disciplinaId = :disciplinaId 
        AND campoIndice = :campoIndice
    """)
    suspend fun getNota(
        alunoId: Long,
        disciplinaId: Long,
        campoIndice: Int
    ): Nota?

    @Query("""
        SELECT * FROM notas 
        WHERE alunoId = :alunoId 
        AND disciplinaId = :disciplinaId
    """)
    suspend fun getNotasByAlunoId(
        alunoId: Long,
        disciplinaId: Long
    ): List<Nota>

    @Query("SELECT COUNT(*) FROM notas WHERE valor != ''")
    suspend fun getQuantidadeNotasPreenchidas(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNota(nota: Nota): Long

    @Update
    suspend fun updateNota(nota: Nota)

    @Delete
    suspend fun deleteNota(nota: Nota)

    @Query("""
        DELETE FROM notas 
        WHERE alunoId = :alunoId 
        AND disciplinaId = :disciplinaId 
        AND campoIndice = :campoIndice
    """)
    suspend fun deleteNotaByCampo(
        alunoId: Long,
        disciplinaId: Long,
        campoIndice: Int
    )

    @Transaction
    suspend fun saveNota(
        alunoId: Long,
        disciplinaId: Long,
        campoIndice: Int,
        valor: String
    ) {
        val existingNota = getNota(alunoId, disciplinaId, campoIndice)

        if (existingNota != null) {
            updateNota(existingNota.copy(valor = valor))
        } else {
            insertNota(
                Nota(
                    alunoId = alunoId,
                    disciplinaId = disciplinaId, //  AGORA PASSADO
                    campoIndice = campoIndice,
                    valor = valor
                )
            )
        }
    }
}


