package com.ap.pautaa.dao


import androidx.room.*
import com.ap.pautaa.entity.PublicacaoEntity

@Dao
interface PublicacaoDao {

    @Query("SELECT * FROM publicacoes ORDER BY timestamp DESC LIMIT 20")
    suspend fun getAllPublicacoes(): List<PublicacaoEntity>

    @Query("SELECT * FROM publicacoes WHERE tipo IN (:tipos) ORDER BY timestamp DESC")
    suspend fun getPublicacoesByTipo(tipos: List<String>): List<PublicacaoEntity>

    @Query("SELECT * FROM publicacoes WHERE titulo LIKE '%' || :query || '%' OR materia LIKE '%' || :query || '%' OR descricao LIKE '%' || :query || '%'")
    suspend fun searchPublicacoes(query: String): List<PublicacaoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(publicacoes: List<PublicacaoEntity>)

    @Query("DELETE FROM publicacoes")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM publicacoes")
    suspend fun getCount(): Int

    @Transaction
    suspend fun updateCache(publicacoes: List<PublicacaoEntity>) {
        deleteAll()
        insertAll(publicacoes)
    }
}
