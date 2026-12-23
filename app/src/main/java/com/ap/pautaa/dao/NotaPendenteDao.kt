package com.ap.pautaa.dao

import androidx.room.*
import com.ap.pautaa.entity.NotaPendenteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotaPendenteDao {

    @Query("SELECT * FROM notas_pendentes ORDER BY criadoEm ASC")
    suspend fun getTodasPendentes(): List<NotaPendenteEntity>

    @Query("SELECT COUNT(*) FROM notas_pendentes")
    fun getQuantidadePendentesFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notas_pendentes")
    suspend fun getQuantidadePendentes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(item: NotaPendenteEntity): Long

    @Query("""
        DELETE FROM notas_pendentes 
        WHERE alunoId = :alunoId 
        AND disciplinaId = :disciplinaId 
        AND campo = :campo
    """)
    suspend fun deleteByChave(alunoId: Long, disciplinaId: Long, campo: Int)

    @Query("DELETE FROM notas_pendentes WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM notas_pendentes")
    suspend fun deleteAll()
}
