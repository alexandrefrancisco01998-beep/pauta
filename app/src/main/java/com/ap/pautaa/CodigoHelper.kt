package com.ap.pautaa

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

class CodigoHelper(context: Context) : SQLiteOpenHelper(
    context,
    "codigos_turmas.db",
    null,
    1
) {
    companion object {
        private const val TAG = "CodigoHelper"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE codigos_turmas (
                turma_id INTEGER PRIMARY KEY,
                codigo_unico TEXT NOT NULL,
                turma_nome TEXT NOT NULL
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS codigos_turmas")
        onCreate(db)
    }

    /**
     * Salvar código da turma
     */
    fun salvarCodigo(turmaId: Long, codigoUnico: String, turmaNome: String): Boolean {
        return try {
            val db = writableDatabase
            val values = ContentValues().apply {
                put("turma_id", turmaId)
                put("codigo_unico", codigoUnico)
                put("turma_nome", turmaNome)
            }

            val result = db.insertWithOnConflict(
                "codigos_turmas",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )

            Log.d(TAG, " Código salvo: $codigoUnico para turma $turmaNome")
            result != -1L
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao salvar código: ${e.message}", e)
            false
        }
    }

    /**
     * Buscar código por ID da turma
     */
    fun buscarCodigo(turmaId: Long): String? {
        var codigo: String? = null
        val db = readableDatabase
        val cursor = db.query(
            "codigos_turmas",
            arrayOf("codigo_unico"),
            "turma_id = ?",
            arrayOf(turmaId.toString()),
            null,
            null,
            null
        )

        if (cursor.moveToFirst()) {
            codigo = cursor.getString(0)
            Log.d(TAG, " Código encontrado: $codigo")
        } else {
            Log.d(TAG, " Nenhum código encontrado para turma $turmaId")
        }

        cursor.close()
        return codigo
    }

    /**
     * Deletar código da turma
     */
    fun deletarCodigo(turmaId: Long): Boolean {
        return try {
            val db = writableDatabase
            val rows = db.delete(
                "codigos_turmas",
                "turma_id = ?",
                arrayOf(turmaId.toString())
            )
            Log.d(TAG, " Código deletado para turma $turmaId")
            rows > 0
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao deletar: ${e.message}", e)
            false
        }
    }


    // CodigoHelper.kt - Adicionar método para buscar por turmaId

    fun buscarCodigoPorTurmaId(turmaId: Long): CodigoSalvo? {
        val db = writableDatabase
        val cursor = db.query(
            "codigos_turmas",
            arrayOf("turmaId", "codigoUnico", "turmaNome"),
            "turmaId = ?",
            arrayOf(turmaId.toString()),
            null, null, null
        )

        return if (cursor.moveToFirst()) {
            CodigoSalvo(
                turmaId = cursor.getLong(0),
                codigoUnico = cursor.getString(1),
                turmaNome = cursor.getString(2)
            )
        } else {
            null
        }.also { cursor.close() }
    }

    fun buscarTodosCodigos(): List<CodigoSalvo> {
        val lista = mutableListOf<CodigoSalvo>()
        val db = readableDatabase
        val cursor = db.query(
            "codigos_turmas",
            arrayOf("turmaId", "codigoUnico", "turmaNome"),
            null, null, null, null, null
        )

        while (cursor.moveToNext()) {
            lista.add(
                CodigoSalvo(
                    turmaId = cursor.getLong(0),
                    codigoUnico = cursor.getString(1),
                    turmaNome = cursor.getString(2)
                )
            )
        }
        cursor.close()
        return lista
    }

    data class CodigoSalvo(
        val turmaId: Long,
        val codigoUnico: String,
        val turmaNome: String
    )
}

