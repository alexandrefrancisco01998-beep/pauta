package com.ap.pautaa.entity


import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.parcelize.Parcelize

@Parcelize
@Entity(tableName = "direcoes")
data class Direcao(
    @PrimaryKey(autoGenerate = true) //  Agora é autoGenerate = true
    val id: Long = 0, //  Tipo correto: Long

    val nome: String = "",
    val descricao: String = "",
    val codigo: String = "",
    val diretor: String = "",
    val classe: String = "",
    val professorId: String = "",
    val dataCriacao: Long = System.currentTimeMillis(),
    val quantidadeAlunos: Int = 0,
    val ativa: Boolean = true,
    val cor: String = "#2196F3",

    //  CAMPO ADICIONADO (Migration 7→8)
    @ColumnInfo(name = "codigo_unico")
    val codigo_unico: String? = null
) : Parcelable