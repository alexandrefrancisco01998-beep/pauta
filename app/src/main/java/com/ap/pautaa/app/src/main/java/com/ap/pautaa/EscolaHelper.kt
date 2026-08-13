package com.ap.pautaa

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues

class EscolaHelper(context: Context) :
    SQLiteOpenHelper(context, "escola.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE escola (id INTEGER PRIMARY KEY, nome TEXT NOT NULL DEFAULT '')")
        db.execSQL("INSERT INTO escola (id, nome) VALUES (1, '')")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS escola")
        onCreate(db)
    }

    fun getNomeEscola(): String? {
        val db = readableDatabase
        return db.rawQuery("SELECT nome FROM escola WHERE id = 1", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0).takeIf { it.isNotEmpty() }
            else null
        }
    }

    fun salvarNomeEscola(nome: String) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", 1)
            put("nome", nome)
        }
        db.insertWithOnConflict(
            "escola",
            null,
            cv,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}
