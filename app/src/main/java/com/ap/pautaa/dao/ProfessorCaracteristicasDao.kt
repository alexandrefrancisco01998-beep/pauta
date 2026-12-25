package com.ap.pautaa.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ap.pautaa.entity.ProfessorCaracteristicasEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfessorCaracteristicasDao {

    @Query("SELECT * FROM professor_caracteristicas WHERE userId = :userId")
    suspend fun getCaracteristicas(userId: String): ProfessorCaracteristicasEntity?

    @Query("SELECT * FROM professor_caracteristicas WHERE userId = :userId")
    fun getCaracteristicasFlow(userId: String): Flow<ProfessorCaracteristicasEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: ProfessorCaracteristicasEntity): Long

    @Query("DELETE FROM professor_caracteristicas WHERE userId = :userId")
    suspend fun deleteByUserId(userId: String)
}
