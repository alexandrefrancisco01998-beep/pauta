package com.ap.pautaa.entity


import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "classe_table")
data class Nive(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nome: String,
    val matM: Int?,
    val matF: Int?,
    val entM: Int?,
    val entF: Int?,
    val desM: Int?,
    val desF: Int?,
    val transM: Int?,
    val transF: Int?,
    val outrosM: Int?,
    val outrosF: Int?,
    val avalM: Int?,
    val avalF: Int?,
    val posM: Int?,
    val posF: Int?,
    val percRelM: Double?,
    val percRelF: Double?,
    val percFimM: Double?,
    val percFimF: Double?
)
