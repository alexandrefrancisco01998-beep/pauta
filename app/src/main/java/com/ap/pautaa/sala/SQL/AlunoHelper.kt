
package com.ap.pautaa.sala.SQL

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.ap.pautaa.sala.Aluno

class AlunoHelper(context: Context) {
    private val dbHelper = DatabaseHelper(context)

    val readableDatabase: SQLiteDatabase
        get() = dbHelper.readableDatabase

    fun addAlunoWithFirestoreId(aluno: Aluno, salaId: String): Long {
        val db = dbHelper.writableDatabase

        try {
            val values = ContentValues().apply {
                put("nome", aluno.nome)
                put("idade", aluno.idade)
                put("genero", aluno.genero)
                put("numero", aluno.numero)
                put("temDeficiencia", if (aluno.temDeficiencia) 1 else 0)
                put("tipoDeficiencia", aluno.tipoDeficiencia)
                put("ehOrfao", if (aluno.ehOrfao) 1 else 0)
                put("tipoOrfao", aluno.tipoOrfao)
                put("media", aluno.media)
                put("codigoUnicoAluno", aluno.codigoUnicoAluno)
                put("firestoreId", aluno.firestoreId)
                put("salaId", salaId)

                val notasJson = aluno.notas.joinToString(",") { it?.toString() ?: "null" }
                put("notas", notasJson)
            }

            val id = db.insert("alunos", null, values)

            if (id == -1L) {
                android.util.Log.e("AlunoHelper", " Falha ao inserir aluno: ${aluno.nome}")
            } else {
                android.util.Log.d("AlunoHelper", " Aluno inserido: ${aluno.nome} (ID: $id, SalaId: $salaId)")
            }

            return id

        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao adicionar aluno: ${e.message}")
            e.printStackTrace()
            return -1
        } finally {
            db.close()
        }
    }

    fun updateAlunoWithFirestoreId(aluno: Aluno): Int {
        val db = dbHelper.writableDatabase

        try {
            val values = ContentValues().apply {
                put("nome", aluno.nome)
                put("idade", aluno.idade)
                put("genero", aluno.genero)
                put("numero", aluno.numero)
                put("temDeficiencia", if (aluno.temDeficiencia) 1 else 0)
                put("tipoDeficiencia", aluno.tipoDeficiencia)
                put("ehOrfao", if (aluno.ehOrfao) 1 else 0)
                put("tipoOrfao", aluno.tipoOrfao)
                put("media", aluno.media)
                put("codigoUnicoAluno", aluno.codigoUnicoAluno)

                val notasJson = aluno.notas.joinToString(",") { it?.toString() ?: "null" }
                put("notas", notasJson)
            }

            val rowsUpdated = if (aluno.id > 0) {
                db.update("alunos", values, "id = ?", arrayOf(aluno.id.toString()))
            } else if (!aluno.firestoreId.isNullOrEmpty()) {
                db.update("alunos", values, "firestoreId = ?", arrayOf(aluno.firestoreId))
            } else {
                0
            }

            android.util.Log.d("AlunoHelper", "Aluno atualizado: ${aluno.nome} ($rowsUpdated linhas)")
            return rowsUpdated

        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao atualizar aluno: ${e.message}")
            e.printStackTrace()
            return 0
        } finally {
            db.close()
        }
    }

    fun getAlunosBySalaId(salaId: String): List<Aluno> {
        android.util.Log.d("AlunoHelper", "=== Buscando alunos para salaId: '$salaId' ===")

        val alunos = mutableListOf<Aluno>()
        val db = dbHelper.readableDatabase

        try {
            val cursor = db.query(
                "alunos",
                null,
                "salaId = ?",
                arrayOf(salaId),
                null,
                null,
                "nome ASC"
            )

            android.util.Log.d("AlunoHelper", "Cursor count: ${cursor.count}")

            cursor.use {
                while (it.moveToNext()) {
                    try {
                        val aluno = cursorToAluno(it)
                        alunos.add(aluno)
                        android.util.Log.d("AlunoHelper", "  - ${aluno.nome}")
                    } catch (e: Exception) {
                        android.util.Log.e("AlunoHelper", "Erro ao converter aluno: ${e.message}")
                        e.printStackTrace()
                    }
                }
            }

            android.util.Log.d("AlunoHelper", "Total de alunos encontrados: ${alunos.size}")

        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao buscar alunos: ${e.message}")
            e.printStackTrace()
        } finally {
            db.close()
        }

        return alunos
    }

    fun deleteAlunoByFirestoreId(firestoreId: String): Int {
        val db = dbHelper.writableDatabase

        try {
            val rowsDeleted = db.delete("alunos", "firestoreId = ?", arrayOf(firestoreId))
            android.util.Log.d("AlunoHelper", "Aluno deletado (FirestoreId: $firestoreId): $rowsDeleted linhas")
            return rowsDeleted
        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao deletar aluno: ${e.message}")
            e.printStackTrace()
            return 0
        } finally {
            db.close()
        }
    }

    fun deleteAluno(id: Long): Int {
        val db = dbHelper.writableDatabase

        try {
            val rowsDeleted = db.delete("alunos", "id = ?", arrayOf(id.toString()))
            android.util.Log.d("AlunoHelper", "Aluno deletado (ID: $id): $rowsDeleted linhas")
            return rowsDeleted
        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao deletar aluno: ${e.message}")
            e.printStackTrace()
            return 0
        } finally {
            db.close()
        }
    }

    fun getAlunoByFirestoreId(firestoreId: String): Aluno? {
        val db = dbHelper.readableDatabase

        try {
            val cursor = db.query(
                "alunos",
                null,
                "firestoreId = ?",
                arrayOf(firestoreId),
                null,
                null,
                null
            )

            var aluno: Aluno? = null
            cursor.use {
                if (it.moveToFirst()) {
                    aluno = cursorToAluno(it)
                }
            }

            return aluno

        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao buscar aluno: ${e.message}")
            e.printStackTrace()
            return null
        } finally {
            db.close()
        }
    }

    private fun cursorToAluno(cursor: Cursor): Aluno {
        val id = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
        val nome = cursor.getString(cursor.getColumnIndexOrThrow("nome"))
        val idade = cursor.getInt(cursor.getColumnIndexOrThrow("idade"))
        val genero = cursor.getString(cursor.getColumnIndexOrThrow("genero"))
        val numero = cursor.getInt(cursor.getColumnIndexOrThrow("numero"))
        val temDeficiencia = cursor.getInt(cursor.getColumnIndexOrThrow("temDeficiencia")) == 1
        val tipoDeficiencia = cursor.getString(cursor.getColumnIndexOrThrow("tipoDeficiencia")) ?: ""
        val ehOrfao = cursor.getInt(cursor.getColumnIndexOrThrow("ehOrfao")) == 1
        val tipoOrfao = cursor.getString(cursor.getColumnIndexOrThrow("tipoOrfao")) ?: ""
        val media = cursor.getDouble(cursor.getColumnIndexOrThrow("media"))
        val codigoUnicoAluno = cursor.getString(cursor.getColumnIndexOrThrow("codigoUnicoAluno"))
        val firestoreId = cursor.getString(cursor.getColumnIndexOrThrow("firestoreId"))

        //  SOLUÇÃO: Declarar o tipo explicitamente
        val notasString = cursor.getString(cursor.getColumnIndexOrThrow("notas")) ?: ""
        val notas: MutableList<Double?> = if (notasString.isNotEmpty()) {
            notasString.split(",").map {
                if (it == "null") null else it.toDoubleOrNull()
            }.toMutableList()
        } else {
            MutableList(12) { null }
        }

        return Aluno(
            id = id,
            nome = nome,
            idade = idade,
            genero = genero,
            disciplinaId = 0L,
            turmaId = 0L,
            numero = numero,
            temDeficiencia = temDeficiencia,
            tipoDeficiencia = tipoDeficiencia,
            ehOrfao = ehOrfao,
            tipoOrfao = tipoOrfao,
            media = media,
            notas = notas,
            codigoUnicoAluno = codigoUnicoAluno,
            firestoreId = firestoreId
        )
    }

    fun deleteAllAlunosBySalaId(salaId: String): Int {
        val db = dbHelper.writableDatabase

        try {
            val rowsDeleted = db.delete("alunos", "salaId = ?", arrayOf(salaId))
            android.util.Log.d("AlunoHelper", "Todos os alunos da sala $salaId deletados: $rowsDeleted linhas")
            return rowsDeleted
        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao deletar alunos: ${e.message}")
            e.printStackTrace()
            return 0
        } finally {
            db.close()
        }
    }

    fun getAllAlunos(): List<Aluno> {
        val alunos = mutableListOf<Aluno>()
        val db = dbHelper.readableDatabase

        try {
            val cursor = db.query(
                "alunos",
                null,
                null,
                null,
                null,
                null,
                "nome ASC"
            )

            cursor.use {
                while (it.moveToNext()) {
                    alunos.add(cursorToAluno(it))
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao buscar todos os alunos: ${e.message}")
            e.printStackTrace()
        } finally {
            db.close()
        }

        return alunos
    }

    fun getAllSalaIds(): List<String> {
        val salaIds = mutableListOf<String>()
        val db = dbHelper.readableDatabase

        try {
            val cursor = db.rawQuery("SELECT DISTINCT salaId FROM alunos WHERE salaId IS NOT NULL AND salaId != ''", null)

            cursor.use {
                while (it.moveToNext()) {
                    val salaId = it.getString(0)
                    salaIds.add(salaId)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AlunoHelper", "Erro ao buscar salaIds: ${e.message}")
            e.printStackTrace()
        } finally {
            db.close()
        }

        return salaIds
    }
}