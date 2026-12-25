package com.ap.pautaa.presenca

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.perfil.repositorio.ProfessorCaracteristicasEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PresencaHelper(private val context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "presencas.db"
        private const val DATABASE_VERSION = 2
        private const val TABLE_PRESENCA = "presenca"

        private const val COLUMN_ID = "id"
        private const val COLUMN_ALUNO_ID = "aluno_id"
        private const val COLUMN_TURMA_ID = "turma_id"
        private const val COLUMN_DATA = "data"
        private const val COLUMN_PRESENTE = "presente"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        val createTable = """
            CREATE TABLE $TABLE_PRESENCA (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_ALUNO_ID INTEGER NOT NULL,
                $COLUMN_TURMA_ID INTEGER NOT NULL,
                $COLUMN_DATA INTEGER NOT NULL,
                $COLUMN_PRESENTE INTEGER NOT NULL DEFAULT 1
            )
        """.trimIndent()
        db?.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        db?.execSQL("DROP TABLE IF EXISTS $TABLE_PRESENCA")
        onCreate(db)
    }

    fun marcarPresenca(alunoId: Long, turmaId: Long, data: Long, presente: Boolean): Long {
        val db = writableDatabase

        // Verificar se já existe registro para esta data
        val cursor = db.query(
            TABLE_PRESENCA,
            arrayOf(COLUMN_ID),
            "$COLUMN_ALUNO_ID = ? AND $COLUMN_TURMA_ID = ? AND $COLUMN_DATA = ?",
            arrayOf(alunoId.toString(), turmaId.toString(), data.toString()),
            null, null, null
        )

        val values = ContentValues().apply {
            put(COLUMN_ALUNO_ID, alunoId)
            put(COLUMN_TURMA_ID, turmaId)
            put(COLUMN_DATA, data)
            put(COLUMN_PRESENTE, if (presente) 1 else 0)
        }

        val resultado = if (cursor.moveToFirst()) {
            // Atualizar registro existente
            val id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID))
            db.update(TABLE_PRESENCA, values, "$COLUMN_ID = ?", arrayOf(id.toString())).toLong()
            id
        } else {
            // Inserir novo registro
            db.insert(TABLE_PRESENCA, null, values)
        }

        cursor.close()
        try {
            CoroutineScope(Dispatchers.IO).launch {
                ProfessorCaracteristicasEngine.registarChamadaRealizada(context)
            }
        } catch (e: Exception) {}
        return resultado
    }

    /** Remove o registo do dia — usado para voltar ao estado "não marcado". */
    fun apagarPresenca(alunoId: Long, turmaId: Long, data: Long) {
        val db = writableDatabase
        db.delete(
            TABLE_PRESENCA,
            "$COLUMN_ALUNO_ID = ? AND $COLUMN_TURMA_ID = ? AND $COLUMN_DATA = ?",
            arrayOf(alunoId.toString(), turmaId.toString(), data.toString())
        )
    }

    fun getTotalPresencaPorAluno(alunoId: Long): Pair<Int, Int> {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_PRESENCA,
            arrayOf(COLUMN_PRESENTE),
            "$COLUMN_ALUNO_ID = ?",
            arrayOf(alunoId.toString()),
            null, null, null
        )

        var totalPresente = 0
        var totalFalta = 0

        while (cursor.moveToNext()) {
            val presente = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_PRESENTE))
            if (presente == 1) totalPresente++ else totalFalta++
        }

        cursor.close()
        return Pair(totalPresente, totalFalta)
    }

    fun getPresencaHoje(alunoId: Long, turmaId: Long): Boolean? {
        val db = readableDatabase
        val dataHoje = getDataHoje()

        val cursor = db.query(
            TABLE_PRESENCA,
            arrayOf(COLUMN_PRESENTE),
            "$COLUMN_ALUNO_ID = ? AND $COLUMN_TURMA_ID = ? AND $COLUMN_DATA = ?",
            arrayOf(alunoId.toString(), turmaId.toString(), dataHoje.toString()),
            null, null, null
        )

        val resultado = if (cursor.moveToFirst()) {
            cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_PRESENTE)) == 1
        } else {
            null
        }

        cursor.close()
        return resultado
    }

    fun getPresencaDia(alunoId: Long, turmaId: Long, data: Long): Boolean? {
        val db = readableDatabase

        val cursor = db.query(
            TABLE_PRESENCA,
            arrayOf(COLUMN_PRESENTE),
            "$COLUMN_ALUNO_ID = ? AND $COLUMN_TURMA_ID = ? AND $COLUMN_DATA = ?",
            arrayOf(alunoId.toString(), turmaId.toString(), data.toString()),
            null, null, null
        )

        val resultado = if (cursor.moveToFirst()) {
            cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_PRESENTE)) == 1
        } else {
            null
        }

        cursor.close()
        return resultado
    }

    /**
     * Carrega toda a presença de uma turma num único cursor, indexada por
     * "alunoId_data", para evitar uma query por célula em grids grandes.
     */
    fun getPresencaTurma(turmaId: Long): Map<String, Boolean> {
        val db = readableDatabase
        val resultado = mutableMapOf<String, Boolean>()
        db.query(
            TABLE_PRESENCA,
            arrayOf(COLUMN_ALUNO_ID, COLUMN_DATA, COLUMN_PRESENTE),
            "$COLUMN_TURMA_ID = ?",
            arrayOf(turmaId.toString()),
            null, null, null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val alunoId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ALUNO_ID))
                val data = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_DATA))
                val presente = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_PRESENTE)) == 1
                resultado["${alunoId}_$data"] = presente
            }
        }
        return resultado
    }

    fun getPresencaPorPeriodo(alunoId: Long, dataInicio: Long, dataFim: Long): Pair<Int, Int> {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_PRESENCA,
            arrayOf(COLUMN_PRESENTE),
            "$COLUMN_ALUNO_ID = ? AND $COLUMN_DATA >= ? AND $COLUMN_DATA <= ?",
            arrayOf(alunoId.toString(), dataInicio.toString(), dataFim.toString()),
            null, null, null
        )

        var totalPresente = 0
        var totalFalta = 0

        while (cursor.moveToNext()) {
            val presente = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_PRESENTE))
            if (presente == 1) totalPresente++ else totalFalta++
        }

        cursor.close()
        return Pair(totalPresente, totalFalta)
    }

    private fun getDataHoje(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}