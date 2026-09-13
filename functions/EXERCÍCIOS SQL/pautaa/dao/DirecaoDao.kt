
package com.ap.pautaa.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import com.ap.pautaa.entity.Direcao

@Dao
interface DirecaoDao {

    @Query("SELECT * FROM direcoes ORDER BY nome ASC")
    suspend fun getAllDirecoes(): List<Direcao>

    @Query("SELECT * FROM direcoes WHERE id = :direcaoId")
    suspend fun getDirecaoById(direcaoId: Long): Direcao?

    @Query("SELECT * FROM direcoes WHERE nome LIKE '%' || :searchQuery || '%' ORDER BY nome ASC")
    suspend fun searchDirecoes(searchQuery: String): List<Direcao>

    //  Buscar por código único (CORRIGIDO)
    @Query("SELECT * FROM direcoes WHERE codigo_unico = :codigoUnico LIMIT 1")
    suspend fun getDirecaoByCodigo(codigoUnico: String): Direcao?

    @Insert
    suspend fun insertDirecao(direcao: Direcao): Long

    @Update
    suspend fun updateDirecao(direcao: Direcao)

    @Query("DELETE FROM direcoes WHERE id = :direcaoId")
    suspend fun deleteDirecao(direcaoId: Long)

    @Delete
    suspend fun deleteDirecaoEntity(direcao: Direcao)

    @Query("SELECT COUNT(*) FROM direcoes")
    suspend fun getDirecaoCount(): Int

    //  REMOVIDO: Métodos duplicados/incorretos
    // getTurmaByCodigo estava buscando em "direcoes" mas usando Turma
    // deleteTurmaById estava deletando de "turmas" mas no DirecaoDao


}