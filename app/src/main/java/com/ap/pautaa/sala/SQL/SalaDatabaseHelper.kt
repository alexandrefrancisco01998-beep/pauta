
package com.ap.pautaa.sala.SQL

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.sala.MembroSala
import com.ap.pautaa.sala.Sala
import com.google.firebase.Timestamp
import org.json.JSONObject
import org.json.JSONArray

/**
 * Helper do banco de dados SQLite para gerenciar salas
 */
class SalaDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        private const val DATABASE_NAME = "salas.db"
        private const val DATABASE_VERSION = 1

        // Tabela de Salas
        const val TABLE_SALAS = "salas"
        const val COLUMN_ID = "id"
        const val COLUMN_CODIGO = "codigo"
        const val COLUMN_NOME = "nome"
        const val COLUMN_DESCRICAO = "descricao"
        const val COLUMN_CRIADOR_ID = "criador_id"
        const val COLUMN_CRIADOR_NOME = "criador_nome"
        const val COLUMN_CRIADOR_FOTO = "criador_foto"
        const val COLUMN_MEMBROS = "membros"
        const val COLUMN_TOTAL_MEMBROS = "total_membros"
        const val COLUMN_CATEGORIA = "categoria"
        const val COLUMN_PRIVACIDADE = "privacidade"
        const val COLUMN_DATA_CRIACAO = "data_criacao"
        const val COLUMN_ULTIMA_ATIVIDADE = "ultima_atividade"
        const val COLUMN_COR = "cor"
        const val COLUMN_ATIVA = "ativa"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        val createTable = """
            CREATE TABLE $TABLE_SALAS (
                $COLUMN_ID TEXT PRIMARY KEY,
                $COLUMN_CODIGO TEXT NOT NULL UNIQUE,
                $COLUMN_NOME TEXT NOT NULL,
                $COLUMN_DESCRICAO TEXT,
                $COLUMN_CRIADOR_ID TEXT NOT NULL,
                $COLUMN_CRIADOR_NOME TEXT,
                $COLUMN_CRIADOR_FOTO TEXT,
                $COLUMN_MEMBROS TEXT,
                $COLUMN_TOTAL_MEMBROS INTEGER DEFAULT 0,
                $COLUMN_CATEGORIA TEXT DEFAULT 'Geral',
                $COLUMN_PRIVACIDADE TEXT DEFAULT 'publica',
                $COLUMN_DATA_CRIACAO INTEGER NOT NULL,
                $COLUMN_ULTIMA_ATIVIDADE INTEGER NOT NULL,
                $COLUMN_COR TEXT DEFAULT 'bottom_nav_glow',
                $COLUMN_ATIVA INTEGER DEFAULT 1
            )
        """.trimIndent()

        db?.execSQL(createTable)

        // Índices para melhor performance
        db?.execSQL("CREATE INDEX idx_codigo ON $TABLE_SALAS($COLUMN_CODIGO)")
        db?.execSQL("CREATE INDEX idx_criador_id ON $TABLE_SALAS($COLUMN_CRIADOR_ID)")
        db?.execSQL("CREATE INDEX idx_ativa ON $TABLE_SALAS($COLUMN_ATIVA)")
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        db?.execSQL("DROP TABLE IF EXISTS $TABLE_SALAS")
        onCreate(db)
    }

    /**
     * Converte Map de membros para JSON
     */
    private fun membrosToJson(membros: Map<String, MembroSala>): String {
        val jsonArray = JSONArray()
        membros.forEach { (userId, membro) ->
            val jsonObject = JSONObject().apply {
                put("userId", membro.userId)
                put("nome", membro.nome)
                put("foto", membro.foto)
                put("tipo", membro.tipo)
                put("dataEntrada", membro.dataEntrada.seconds)
            }
            jsonArray.put(jsonObject)
        }
        return jsonArray.toString()
    }

    /**
     * Converte JSON para Map de membros
     */
    private fun jsonToMembros(json: String?): Map<String, MembroSala> {
        if (json.isNullOrEmpty()) return emptyMap()

        val membrosMap = mutableMapOf<String, MembroSala>()
        try {
            val jsonArray = JSONArray(json)
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                val userId = jsonObject.getString("userId")
                val membro = MembroSala(
                    userId = userId,
                    nome = jsonObject.optString("nome", ""),
                    foto = jsonObject.optString("foto", ""),
                    tipo = jsonObject.optString("tipo", "membro"),
                    dataEntrada = Timestamp(jsonObject.getLong("dataEntrada"), 0)
                )
                membrosMap[userId] = membro
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return membrosMap
    }

    /**
     * Converte Cursor para Sala
     */
    fun cursorToSala(cursor: android.database.Cursor): Sala {
        return Sala(
            id = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ID)),
            codigo = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CODIGO)),
            nome = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NOME)),
            descricao = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DESCRICAO)) ?: "",
            criadorId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CRIADOR_ID)),
            criadorNome = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CRIADOR_NOME)) ?: "",
            criadorFoto = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CRIADOR_FOTO)) ?: "",
            membros = jsonToMembros(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MEMBROS))),
            totalMembros = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_TOTAL_MEMBROS)),
            categoria = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CATEGORIA)),
            privacidade = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PRIVACIDADE)),
            dataCriacao = Timestamp(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_DATA_CRIACAO)), 0),
            ultimaAtividade = Timestamp(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ULTIMA_ATIVIDADE)), 0),
            cor = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_COR)),
            ativa = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_ATIVA)) == 1
        )
    }

    /**
     * Cria ContentValues a partir de uma Sala
     */
    fun salaToContentValues(sala: Sala): ContentValues {
        return ContentValues().apply {
            put(COLUMN_ID, sala.id)
            put(COLUMN_CODIGO, sala.codigo)
            put(COLUMN_NOME, sala.nome)
            put(COLUMN_DESCRICAO, sala.descricao)
            put(COLUMN_CRIADOR_ID, sala.criadorId)
            put(COLUMN_CRIADOR_NOME, sala.criadorNome)
            put(COLUMN_CRIADOR_FOTO, sala.criadorFoto)
            put(COLUMN_MEMBROS, membrosToJson(sala.membros))
            put(COLUMN_TOTAL_MEMBROS, sala.totalMembros)
            put(COLUMN_CATEGORIA, sala.categoria)
            put(COLUMN_PRIVACIDADE, sala.privacidade)
            put(COLUMN_DATA_CRIACAO, sala.dataCriacao.seconds)
            put(COLUMN_ULTIMA_ATIVIDADE, sala.ultimaAtividade.seconds)
            put(COLUMN_COR, sala.cor)
            put(COLUMN_ATIVA, if (sala.ativa) 1 else 0)
        }
    }
}

/**
 * Classe para gerenciar operações CRUD de Salas no SQLite
 */
class SalaSql(context: Context) {

    private val dbHelper = SalaDatabaseHelper(context)

    /**
     * Insere uma sala no banco de dados
     */
    fun inserirSala(sala: Sala): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            val values = dbHelper.salaToContentValues(sala)
            val resultado = db.insertWithOnConflict(
                SalaDatabaseHelper.TABLE_SALAS,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
            resultado != -1L
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Insere múltiplas salas de uma vez
     */
    fun inserirSalas(salas: List<Sala>): Boolean {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            salas.forEach { sala ->
                val values = dbHelper.salaToContentValues(sala)
                db.insertWithOnConflict(
                    SalaDatabaseHelper.TABLE_SALAS,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.endTransaction()
            db.close()
        }
    }

    /**
     * Busca todas as salas do banco
     */
    fun buscarTodasSalas(): List<Sala> {
        val salas = mutableListOf<Sala>()
        val db = dbHelper.readableDatabase

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            null,
            null,
            null,
            null,
            "${SalaDatabaseHelper.COLUMN_ULTIMA_ATIVIDADE} DESC"
        )

        cursor.use {
            if (it.moveToFirst()) {
                do {
                    salas.add(dbHelper.cursorToSala(it))
                } while (it.moveToNext())
            }
        }

        db.close()
        return salas
    }

    /**
     * Busca salas ativas
     */
    fun buscarSalasAtivas(): List<Sala> {
        val salas = mutableListOf<Sala>()
        val db = dbHelper.readableDatabase

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            "${SalaDatabaseHelper.COLUMN_ATIVA} = 1",
            null,
            null,
            null,
            "${SalaDatabaseHelper.COLUMN_ULTIMA_ATIVIDADE} DESC"
        )

        cursor.use {
            if (it.moveToFirst()) {
                do {
                    salas.add(dbHelper.cursorToSala(it))
                } while (it.moveToNext())
            }
        }

        db.close()
        return salas
    }

    /**
     * Busca salas por criador
     */
    fun buscarSalasPorCriador(criadorId: String): List<Sala> {
        val salas = mutableListOf<Sala>()
        val db = dbHelper.readableDatabase

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            "${SalaDatabaseHelper.COLUMN_CRIADOR_ID} = ?",
            arrayOf(criadorId),
            null,
            null,
            "${SalaDatabaseHelper.COLUMN_DATA_CRIACAO} DESC"
        )

        cursor.use {
            if (it.moveToFirst()) {
                do {
                    salas.add(dbHelper.cursorToSala(it))
                } while (it.moveToNext())
            }
        }

        db.close()
        return salas
    }

    /**
     * Busca uma sala por ID
     */
    fun buscarSalaPorId(salaId: String): Sala? {
        val db = dbHelper.readableDatabase
        var sala: Sala? = null

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            "${SalaDatabaseHelper.COLUMN_ID} = ?",
            arrayOf(salaId),
            null,
            null,
            null
        )

        cursor.use {
            if (it.moveToFirst()) {
                sala = dbHelper.cursorToSala(it)
            }
        }

        db.close()
        return sala
    }

    /**
     * Busca uma sala por código
     */
    fun buscarSalaPorCodigo(codigo: String): Sala? {
        val db = dbHelper.readableDatabase
        var sala: Sala? = null

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            "${SalaDatabaseHelper.COLUMN_CODIGO} = ?",
            arrayOf(codigo),
            null,
            null,
            null
        )

        cursor.use {
            if (it.moveToFirst()) {
                sala = dbHelper.cursorToSala(it)
            }
        }

        db.close()
        return sala
    }

    /**
     * Atualiza uma sala existente
     */
    fun atualizarSala(sala: Sala): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            val values = dbHelper.salaToContentValues(sala)
            val linhasAfetadas = db.update(
                SalaDatabaseHelper.TABLE_SALAS,
                values,
                "${SalaDatabaseHelper.COLUMN_ID} = ?",
                arrayOf(sala.id)
            )
            linhasAfetadas > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Atualiza apenas a última atividade da sala
     */
    fun atualizarUltimaAtividade(salaId: String, timestamp: Timestamp = Timestamp.now()): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            val values = ContentValues().apply {
                put(SalaDatabaseHelper.COLUMN_ULTIMA_ATIVIDADE, timestamp.seconds)
            }
            val linhasAfetadas = db.update(
                SalaDatabaseHelper.TABLE_SALAS,
                values,
                "${SalaDatabaseHelper.COLUMN_ID} = ?",
                arrayOf(salaId)
            )
            linhasAfetadas > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Atualiza os membros de uma sala
     */
    fun atualizarMembros(salaId: String, membros: Map<String, MembroSala>): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            val jsonMembros = JSONArray()
            membros.forEach { (userId, membro) ->
                val jsonObject = JSONObject().apply {
                    put("userId", membro.userId)
                    put("nome", membro.nome)
                    put("foto", membro.foto)
                    put("tipo", membro.tipo)
                    put("dataEntrada", membro.dataEntrada.seconds)
                }
                jsonMembros.put(jsonObject)
            }

            val values = ContentValues().apply {
                put(SalaDatabaseHelper.COLUMN_MEMBROS, jsonMembros.toString())
                put(SalaDatabaseHelper.COLUMN_TOTAL_MEMBROS, membros.size)
            }

            val linhasAfetadas = db.update(
                SalaDatabaseHelper.TABLE_SALAS,
                values,
                "${SalaDatabaseHelper.COLUMN_ID} = ?",
                arrayOf(salaId)
            )
            linhasAfetadas > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Desativa uma sala (soft delete)
     */
    fun desativarSala(salaId: String): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            val values = ContentValues().apply {
                put(SalaDatabaseHelper.COLUMN_ATIVA, 0)
            }
            val linhasAfetadas = db.update(
                SalaDatabaseHelper.TABLE_SALAS,
                values,
                "${SalaDatabaseHelper.COLUMN_ID} = ?",
                arrayOf(salaId)
            )
            linhasAfetadas > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Deleta uma sala do banco
     */
    fun deletarSala(salaId: String): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            val linhasAfetadas = db.delete(
                SalaDatabaseHelper.TABLE_SALAS,
                "${SalaDatabaseHelper.COLUMN_ID} = ?",
                arrayOf(salaId)
            )
            linhasAfetadas > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Limpa todas as salas do banco
     */
    fun limparTodasSalas(): Boolean {
        val db = dbHelper.writableDatabase
        return try {
            db.delete(SalaDatabaseHelper.TABLE_SALAS, null, null)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            db.close()
        }
    }

    /**
     * Verifica se uma sala existe pelo código
     */
    fun salaExistePorCodigo(codigo: String): Boolean {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            arrayOf(SalaDatabaseHelper.COLUMN_ID),
            "${SalaDatabaseHelper.COLUMN_CODIGO} = ?",
            arrayOf(codigo),
            null,
            null,
            null
        )

        val existe = cursor.count > 0
        cursor.close()
        db.close()
        return existe
    }

    /**
     * Verifica se uma sala existe pelo ID
     */
    fun salaExiste(salaId: String): Boolean {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            arrayOf(SalaDatabaseHelper.COLUMN_ID),
            "${SalaDatabaseHelper.COLUMN_ID} = ?",
            arrayOf(salaId),
            null,
            null,
            null
        )

        val existe = cursor.count > 0
        cursor.close()
        db.close()
        return existe
    }

    /**
     * Conta o total de salas no banco
     */
    fun contarSalas(): Int {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            "SELECT COUNT(*) FROM ${SalaDatabaseHelper.TABLE_SALAS}",
            null
        )

        var count = 0
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0)
        }

        cursor.close()
        db.close()
        return count
    }

    /**
     * Conta salas ativas
     */
    fun contarSalasAtivas(): Int {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            "SELECT COUNT(*) FROM ${SalaDatabaseHelper.TABLE_SALAS} WHERE ${SalaDatabaseHelper.COLUMN_ATIVA} = 1",
            null
        )

        var count = 0
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0)
        }

        cursor.close()
        db.close()
        return count
    }

    /**
     * Busca salas por categoria
     */
    fun buscarSalasPorCategoria(categoria: String): List<Sala> {
        val salas = mutableListOf<Sala>()
        val db = dbHelper.readableDatabase

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            "${SalaDatabaseHelper.COLUMN_CATEGORIA} = ? AND ${SalaDatabaseHelper.COLUMN_ATIVA} = 1",
            arrayOf(categoria),
            null,
            null,
            "${SalaDatabaseHelper.COLUMN_ULTIMA_ATIVIDADE} DESC"
        )

        cursor.use {
            if (it.moveToFirst()) {
                do {
                    salas.add(dbHelper.cursorToSala(it))
                } while (it.moveToNext())
            }
        }

        db.close()
        return salas
    }

    /**
     * Busca salas públicas
     */
    fun buscarSalasPublicas(): List<Sala> {
        val salas = mutableListOf<Sala>()
        val db = dbHelper.readableDatabase

        val cursor = db.query(
            SalaDatabaseHelper.TABLE_SALAS,
            null,
            "${SalaDatabaseHelper.COLUMN_PRIVACIDADE} = 'publica' AND ${SalaDatabaseHelper.COLUMN_ATIVA} = 1",
            null,
            null,
            null,
            "${SalaDatabaseHelper.COLUMN_ULTIMA_ATIVIDADE} DESC"
        )

        cursor.use {
            if (it.moveToFirst()) {
                do {
                    salas.add(dbHelper.cursorToSala(it))
                } while (it.moveToNext())
            }
        }

        db.close()
        return salas
    }

    /**
     * Sincroniza salas do Firestore com o cache local
     */
    fun sincronizarSalas(salasFirestore: List<Sala>): Boolean {
        return inserirSalas(salasFirestore)
    }

    /**
     * Busca salas do cache local
     */
    fun buscarSalasCache(): List<Sala> {
        return buscarSalasAtivas()
    }

    /**
     * Verifica se há salas em cache
     */
    fun temCache(): Boolean {
        return contarSalasAtivas() > 0
    }
}

