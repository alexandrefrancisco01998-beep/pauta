package com.ap.pautaa

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class HorarioHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "horario.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_NAME = "horarios"
        private const val COLUMN_ID = "id"
        private const val COLUMN_TURMA_ID = "turmaId"
        private const val COLUMN_LINHA = "linha"
        private const val COLUMN_DIA = "dia"
        private const val COLUMN_HORA_ENTRADA = "horaEntrada"
        private const val COLUMN_HORA_SAIDA = "horaSaida"
        private const val COLUMN_DISCIPLINA = "disciplina"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_NAME (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TURMA_ID INTEGER,
                $COLUMN_LINHA INTEGER,
                $COLUMN_DIA INTEGER,
                $COLUMN_HORA_ENTRADA TEXT,
                $COLUMN_HORA_SAIDA TEXT,
                $COLUMN_DISCIPLINA TEXT
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    // Adicionar ou atualizar o horário
    fun addHorario(
        turmaId: Long,
        linha: Int,
        dia: Int,
        horaEntrada: String?,
        horaSaida: String?,
        disciplina: String?
    ) {
        val db = writableDatabase

        val values = ContentValues().apply {
            put(COLUMN_TURMA_ID, turmaId)
            put(COLUMN_LINHA, linha)
            put(COLUMN_DIA, dia)
            put(COLUMN_HORA_ENTRADA, horaEntrada)
            put(COLUMN_HORA_SAIDA, horaSaida)
            put(COLUMN_DISCIPLINA, disciplina)
        }

        // Atualizar se já existir
        val affectedRows = db.update(
            TABLE_NAME, values,
            "$COLUMN_TURMA_ID = ? AND $COLUMN_LINHA = ? AND $COLUMN_DIA = ?",
            arrayOf(turmaId.toString(), linha.toString(), dia.toString())
        )

        // Inserir se não existir
        if (affectedRows == 0) {
            db.insert(TABLE_NAME, null, values)
        }

        db.close()
    }

    // Obter todos os horários de uma turma
    fun getHorario(turmaId: Long): List<Horario> {
        val db = readableDatabase
        val lista = mutableListOf<Horario>()
        val cursor = db.query(
            TABLE_NAME,
            arrayOf(COLUMN_LINHA, COLUMN_DIA, COLUMN_HORA_ENTRADA, COLUMN_HORA_SAIDA, COLUMN_DISCIPLINA),
            "$COLUMN_TURMA_ID = ?",
            arrayOf(turmaId.toString()),
            null, null, null
        )

        while (cursor.moveToNext()) {
            val linha = cursor.getInt(0)
            val dia = cursor.getInt(1)
            val horaEntrada = cursor.getString(2)
            val horaSaida = cursor.getString(3)
            val disciplina = cursor.getString(4)
            lista.add(Horario(linha, dia, horaEntrada, horaSaida, disciplina))
        }
        cursor.close()
        db.close()
        return lista
    }
}

// Classe de dados para representar os horários
data class Horario(
    val linha: Int,
    val dia: Int,
    val horaEntrada: String?,
    val horaSaida: String?,
    val disciplina: String?
)



