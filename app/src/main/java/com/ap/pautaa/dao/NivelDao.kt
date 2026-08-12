package com.ap.pautaa.dao


import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ap.pautaa.entity.Nive

@Dao
interface NivelDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(classe: Nive)

    @Query("SELECT * FROM classe_table ORDER BY id ASC")
    suspend fun getAll(): List<Nive>

    @Query("DELETE FROM classe_table")
    suspend fun deleteAll()
}
