package com.ap.pautaa.sala.SQL

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.sala.Disciplina

class DisciplinaDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "disciplinas.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_DISCIPLINAS = "disciplinas"
        private const val COLUMN_ID = "id"
        private const val COLUMN_NOME = "nome"
        private const val COLUMN_PROFESSOR = "prof"
        private const val COLUMN_CARGA_HORARIA = "nomecarga"
        private const val COLUMN_DESCRICAO = "descricao"
        private const val COLUMN_TURMA_ID = "turmaId"
        private const val COLUMN_FIRESTORE_ID = "firestoreId"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_DISCIPLINAS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_NOME TEXT NOT NULL,
                $COLUMN_PROFESSOR TEXT,
                $COLUMN_CARGA_HORARIA TEXT,
                $COLUMN_DESCRICAO TEXT,
                $COLUMN_TURMA_ID INTEGER NOT NULL,
                $COLUMN_FIRESTORE_ID TEXT
            )
        """.trimIndent()

        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_DISCIPLINAS")
        onCreate(db)
    }

    // ========== CRUD OPERATIONS ==========

    fun insertDisciplina(disciplina: Disciplina): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_NOME, disciplina.nome)
            put(COLUMN_PROFESSOR, disciplina.prof)
            put(COLUMN_CARGA_HORARIA, disciplina.nomecarga)
            put(COLUMN_DESCRICAO, disciplina.descricao)
            put(COLUMN_TURMA_ID, disciplina.turmaId)
            put(COLUMN_FIRESTORE_ID, disciplina.firestoreId)
        }

        return db.insert(TABLE_DISCIPLINAS, null, values)
    }

    fun getDisciplinasByTurmaId(turmaId: Long): List<Disciplina> {
        val disciplinas = mutableListOf<Disciplina>()
        val db = readableDatabase

        val cursor = db.query(
            TABLE_DISCIPLINAS,
            null,
            "$COLUMN_TURMA_ID = ?",
            arrayOf(turmaId.toString()),
            null,
            null,
            "$COLUMN_NOME ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                disciplinas.add(
                    Disciplina(
                        id = it.getLong(it.getColumnIndexOrThrow(COLUMN_ID)),
                        nome = it.getString(it.getColumnIndexOrThrow(COLUMN_NOME)),
                        prof = it.getString(it.getColumnIndexOrThrow(COLUMN_PROFESSOR)) ?: "",
                        nomecarga = it.getString(it.getColumnIndexOrThrow(COLUMN_CARGA_HORARIA)) ?: "",
                        descricao = it.getString(it.getColumnIndexOrThrow(COLUMN_DESCRICAO)) ?: "",
                        turmaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_TURMA_ID)),
                        firestoreId = it.getString(it.getColumnIndexOrThrow(COLUMN_FIRESTORE_ID))
                    )
                )
            }
        }

        return disciplinas
    }

    fun updateDisciplina(disciplina: Disciplina): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_NOME, disciplina.nome)
            put(COLUMN_PROFESSOR, disciplina.prof)
            put(COLUMN_CARGA_HORARIA, disciplina.nomecarga)
            put(COLUMN_DESCRICAO, disciplina.descricao)
            put(COLUMN_FIRESTORE_ID, disciplina.firestoreId)
        }

        return db.update(
            TABLE_DISCIPLINAS,
            values,
            "$COLUMN_ID = ?",
            arrayOf(disciplina.id.toString())
        )
    }

    fun deleteDisciplina(id: Long): Int {
        val db = writableDatabase
        return db.delete(
            TABLE_DISCIPLINAS,
            "$COLUMN_ID = ?",
            arrayOf(id.toString())
        )
    }

    fun getDisciplinaById(id: Long): Disciplina? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_DISCIPLINAS,
            null,
            "$COLUMN_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        )

        cursor.use {
            if (it.moveToFirst()) {
                return Disciplina(
                    id = it.getLong(it.getColumnIndexOrThrow(COLUMN_ID)),
                    nome = it.getString(it.getColumnIndexOrThrow(COLUMN_NOME)),
                    prof = it.getString(it.getColumnIndexOrThrow(COLUMN_PROFESSOR)) ?: "",
                    nomecarga = it.getString(it.getColumnIndexOrThrow(COLUMN_CARGA_HORARIA)) ?: "",
                    descricao = it.getString(it.getColumnIndexOrThrow(COLUMN_DESCRICAO)) ?: "",
                    turmaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_TURMA_ID)),
                    firestoreId = it.getString(it.getColumnIndexOrThrow(COLUMN_FIRESTORE_ID))
                )
            }
        }

        return null
    }
}


