package com.ap.pautaa

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AlunoHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME    = "alunos.db"
        private const val DATABASE_VERSION = 5           // ← incrementado para 5 (codigo_unico_aluno)

        const val TABLE_ALUNO                    = "aluno"
        private const val COLUMN_ID              = "id"
        private const val COLUMN_NOME            = "nome"
        private const val COLUMN_GENERO          = "genero"
        private const val COLUMN_IDADE           = "idade"
        const val COLUMN_DISCIPLINA_ID           = "disciplina_id"
        private const val COLUMN_NUMERO          = "numero"
        private const val COLUMN_TEM_DEFICIENCIA  = "tem_deficiencia"
        private const val COLUMN_TIPO_DEFICIENCIA = "tipo_deficiencia"
        private const val COLUMN_EH_ORFAO        = "eh_orfao"
        private const val COLUMN_TIPO_ORFAO      = "tipo_orfao"
        private const val COLUMN_STATUS_SAIDA    = "status_saida"
        private const val COLUMN_MOTIVO_SAIDA    = "motivo_saida"
        private const val COLUMN_ENTRADA_TARDIA  = "entrada_tardia"  // ← novo
        private const val COLUMN_CODIGO_UNICO    = "codigo_unico_aluno"  // ← novo (v5)
    }

    override fun onCreate(db: SQLiteDatabase?) {
        val createTable = """
            CREATE TABLE $TABLE_ALUNO (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_NOME TEXT,
                $COLUMN_GENERO TEXT,
                $COLUMN_IDADE INTEGER,
                $COLUMN_DISCIPLINA_ID INTEGER,
                $COLUMN_NUMERO INTEGER,
                $COLUMN_TEM_DEFICIENCIA INTEGER DEFAULT 0,
                $COLUMN_TIPO_DEFICIENCIA TEXT DEFAULT '',
                $COLUMN_EH_ORFAO INTEGER DEFAULT 0,
                $COLUMN_TIPO_ORFAO TEXT DEFAULT '',
                $COLUMN_STATUS_SAIDA TEXT DEFAULT 'entrou',
                $COLUMN_MOTIVO_SAIDA TEXT DEFAULT '',
                $COLUMN_ENTRADA_TARDIA INTEGER DEFAULT 0,
                $COLUMN_CODIGO_UNICO TEXT DEFAULT NULL
            )
        """.trimIndent()
        db?.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_TEM_DEFICIENCIA INTEGER DEFAULT 0")
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_TIPO_DEFICIENCIA TEXT DEFAULT ''")
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_EH_ORFAO INTEGER DEFAULT 0")
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_TIPO_ORFAO TEXT DEFAULT ''")
        }
        if (oldVersion < 3) {
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_STATUS_SAIDA TEXT DEFAULT 'entrou'")
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_MOTIVO_SAIDA TEXT DEFAULT ''")
        }
        if (oldVersion < 4) {
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_ENTRADA_TARDIA INTEGER DEFAULT 0")
        }
        if (oldVersion < 5) {
            db?.execSQL("ALTER TABLE $TABLE_ALUNO ADD COLUMN $COLUMN_CODIGO_UNICO TEXT DEFAULT NULL")
        }
    }

    // ─── Cursor → Aluno ────────────────────────────────────────────────────────

    private fun cursorToAluno(cursor: android.database.Cursor, disciplinaId: Long): Aluno {
        val id     = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID))
        val nome   = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NOME))
        val genero = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_GENERO))
        val idade  = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_IDADE))
        val numero = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_NUMERO))

        val temDeficiencia = cursor.getColumnIndex(COLUMN_TEM_DEFICIENCIA)
            .takeIf { it >= 0 }?.let { cursor.getInt(it) == 1 } ?: false
        val tipoDeficiencia = cursor.getColumnIndex(COLUMN_TIPO_DEFICIENCIA)
            .takeIf { it >= 0 }?.let { cursor.getString(it) ?: "" } ?: ""
        val ehOrfao = cursor.getColumnIndex(COLUMN_EH_ORFAO)
            .takeIf { it >= 0 }?.let { cursor.getInt(it) == 1 } ?: false
        val tipoOrfao = cursor.getColumnIndex(COLUMN_TIPO_ORFAO)
            .takeIf { it >= 0 }?.let { cursor.getString(it) ?: "" } ?: ""
        val statusSaida = cursor.getColumnIndex(COLUMN_STATUS_SAIDA)
            .takeIf { it >= 0 }?.let { cursor.getString(it) ?: "entrou" } ?: "entrou"
        val motivoSaida = cursor.getColumnIndex(COLUMN_MOTIVO_SAIDA)
            .takeIf { it >= 0 }?.let { cursor.getString(it) ?: "" } ?: ""
        val entradaTardia = cursor.getColumnIndex(COLUMN_ENTRADA_TARDIA)
            .takeIf { it >= 0 }?.let { cursor.getInt(it) == 1 } ?: false
        val codigoUnicoAluno = cursor.getColumnIndex(COLUMN_CODIGO_UNICO)
            .takeIf { it >= 0 }?.let { cursor.getString(it) }

        return Aluno(
            id, nome, genero, idade, disciplinaId, numero,
            temDeficiencia, tipoDeficiencia, ehOrfao, tipoOrfao,
            codigoUnicoAluno = codigoUnicoAluno,
            statusSaida = statusSaida, motivoSaida = motivoSaida,
            entradaTardia = entradaTardia
        )
    }

    // ─── Queries ───────────────────────────────────────────────────────────────

    fun getAlunoById(id: Long): Aluno? {
        val db = readableDatabase
        return db.query(
            TABLE_ALUNO, null,
            "$COLUMN_ID = ?", arrayOf(id.toString()),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val disciplinaId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_DISCIPLINA_ID))
                cursorToAluno(cursor, disciplinaId)
            } else null
        }
    }

    fun getAlunosByDisciplina(disciplinaId: Long): List<Aluno> {
        val db     = readableDatabase
        val alunos = mutableListOf<Aluno>()
        db.query(
            TABLE_ALUNO, null,
            "$COLUMN_DISCIPLINA_ID = ?", arrayOf(disciplinaId.toString()),
            null, null, "$COLUMN_NOME ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) alunos.add(cursorToAluno(cursor, disciplinaId))
        }
        return alunos
    }

    fun getAlunosByTurma(turmaId: Long): List<Aluno> = getAlunosByDisciplina(turmaId)

    /**
     * Busca um aluno pelo código único devolvido pela nuvem — usado na
     * restauração para reconhecer que um aluno já existe localmente e
     * evitar criar uma cópia. Mesmo papel de TurmaDao.getTurmaByCodigo.
     */
    fun getAlunoByCodigoUnico(codigoUnico: String): Aluno? {
        val db = readableDatabase
        return db.query(
            TABLE_ALUNO, null,
            "$COLUMN_CODIGO_UNICO = ?", arrayOf(codigoUnico),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val disciplinaId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_DISCIPLINA_ID))
                cursorToAluno(cursor, disciplinaId)
            } else null
        }
    }

    /**
     * Fallback para alunos criados/restaurados antes desta correção, que
     * por isso ainda não têm codigo_unico_aluno gravado. Mesma lógica do
     * fallback por nome usado nas disciplinas e turmas.
     */
    fun alunoSemCodigoExiste(nome: String, disciplinaId: Long): Boolean {
        val db = readableDatabase
        return db.query(
            TABLE_ALUNO, arrayOf(COLUMN_ID),
            "$COLUMN_NOME = ? AND $COLUMN_DISCIPLINA_ID = ? AND ($COLUMN_CODIGO_UNICO IS NULL OR $COLUMN_CODIGO_UNICO = '')",
            arrayOf(nome, disciplinaId.toString()),
            null, null, null
        ).use { it.count > 0 }
    }

    /**
     * Grava o código único devolvido pelo servidor após o backup — sem
     * isto o aluno fica sempre sem código, e getAlunoByCodigoUnico nunca
     * encontra nada numa restauração futura.
     */
    fun atualizarCodigoUnico(alunoId: Long, codigoUnico: String): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_CODIGO_UNICO, codigoUnico)
        }
        return db.update(TABLE_ALUNO, values, "$COLUMN_ID = ?", arrayOf(alunoId.toString()))
    }

    // ─── Inserção ──────────────────────────────────────────────────────────────

    fun addAluno(aluno: Aluno): Long {
        val db = writableDatabase

        val nextNumero = db.rawQuery(
            "SELECT MAX($COLUMN_NUMERO) FROM $TABLE_ALUNO WHERE $COLUMN_DISCIPLINA_ID = ?",
            arrayOf(aluno.disciplinaId.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) + 1 else 1 }

        val values = ContentValues().apply {
            put(COLUMN_NOME,            aluno.nome)
            put(COLUMN_GENERO,          aluno.genero)
            put(COLUMN_IDADE,           aluno.idade)
            put(COLUMN_DISCIPLINA_ID,   aluno.disciplinaId)
            put(COLUMN_NUMERO,          nextNumero)
            put(COLUMN_TEM_DEFICIENCIA, if (aluno.temDeficiencia) 1 else 0)
            put(COLUMN_TIPO_DEFICIENCIA,aluno.tipoDeficiencia)
            put(COLUMN_EH_ORFAO,        if (aluno.ehOrfao) 1 else 0)
            put(COLUMN_TIPO_ORFAO,      aluno.tipoOrfao)
            put(COLUMN_STATUS_SAIDA,    aluno.statusSaida)
            put(COLUMN_MOTIVO_SAIDA,    aluno.motivoSaida)
            put(COLUMN_ENTRADA_TARDIA,  if (aluno.entradaTardia) 1 else 0)
            put(COLUMN_CODIGO_UNICO,    aluno.codigoUnicoAluno)
        }
        return db.insert(TABLE_ALUNO, null, values)
    }

    // ─── Actualização ──────────────────────────────────────────────────────────

    fun updateAluno(aluno: Aluno): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_NOME,            aluno.nome)
            put(COLUMN_GENERO,          aluno.genero)
            put(COLUMN_IDADE,           aluno.idade)
            put(COLUMN_TEM_DEFICIENCIA, if (aluno.temDeficiencia) 1 else 0)
            put(COLUMN_TIPO_DEFICIENCIA,aluno.tipoDeficiencia)
            put(COLUMN_EH_ORFAO,        if (aluno.ehOrfao) 1 else 0)
            put(COLUMN_TIPO_ORFAO,      aluno.tipoOrfao)
            put(COLUMN_STATUS_SAIDA,    aluno.statusSaida)
            put(COLUMN_MOTIVO_SAIDA,    aluno.motivoSaida)
            put(COLUMN_ENTRADA_TARDIA,  if (aluno.entradaTardia) 1 else 0)
        }
        return db.update(TABLE_ALUNO, values, "$COLUMN_ID = ?", arrayOf(aluno.id.toString()))
    }

    fun updateStatusSaida(alunoId: Long, status: String, motivo: String): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_STATUS_SAIDA, status)
            put(COLUMN_MOTIVO_SAIDA, motivo)
        }
        return db.update(TABLE_ALUNO, values, "$COLUMN_ID = ?", arrayOf(alunoId.toString()))
    }

    /**
     * Atualiza entrada tardia e limpa status de saída — chamado pelo dialog do adapter.
     */
    fun updateEntradaTardia(alunoId: Long, entradaTardia: Boolean): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_ENTRADA_TARDIA, if (entradaTardia) 1 else 0)
            put(COLUMN_STATUS_SAIDA, "entrou")
            put(COLUMN_MOTIVO_SAIDA, "")
        }
        return db.update(TABLE_ALUNO, values, "$COLUMN_ID = ?", arrayOf(alunoId.toString()))
    }

    fun getStatusSaida(alunoId: Long): Pair<String, String> {
        val db = readableDatabase
        return db.query(
            TABLE_ALUNO,
            arrayOf(COLUMN_STATUS_SAIDA, COLUMN_MOTIVO_SAIDA),
            "$COLUMN_ID = ?", arrayOf(alunoId.toString()),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val status = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_STATUS_SAIDA)) ?: "entrou"
                val motivo = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MOTIVO_SAIDA)) ?: ""
                Pair(status, motivo)
            } else Pair("entrou", "")
        }
    }

    // ─── Eliminação ────────────────────────────────────────────────────────────

    fun deleteAluno(alunoId: Long) {
        val db = writableDatabase

        val disciplinaId = db.query(
            TABLE_ALUNO, arrayOf(COLUMN_DISCIPLINA_ID),
            "$COLUMN_ID = ?", arrayOf(alunoId.toString()),
            null, null, null
        ).use { c ->
            if (c.moveToFirst()) c.getLong(c.getColumnIndexOrThrow(COLUMN_DISCIPLINA_ID)) else -1L
        }

        db.delete(TABLE_ALUNO, "$COLUMN_ID = ?", arrayOf(alunoId.toString()))

        if (disciplinaId != -1L) {
            getAlunosByDisciplina(disciplinaId).forEachIndexed { index, aluno ->
                db.update(
                    TABLE_ALUNO,
                    ContentValues().apply { put(COLUMN_NUMERO, index + 1) },
                    "$COLUMN_ID = ?", arrayOf(aluno.id.toString())
                )
            }
        }
    }

    /**
     * Apaga todos os alunos ligados a uma turma (disciplina_id) — chamado
     * quando a turma é excluída, para evitar alunos órfãos que reaparecem
     * "dentro" de uma turma nova caso o ID volte a ser reaproveitado
     * (ex.: reconstrução da base de dados Room das turmas).
     */
    fun deleteAlunosByTurma(turmaId: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_ALUNO, "$COLUMN_DISCIPLINA_ID = ?", arrayOf(turmaId.toString()))
    }

    /**
     * Corrige o vínculo de alunos gravados com um disciplina_id errado
     * (ex.: o id da tabela `disciplinas` do Room, em vez do turmaId).
     *
     * Usado por uma rotina de reparo pontual — não é parte do fluxo normal.
     * Move cada aluno de [disciplinaIdErrado] para [turmaIdCorreto],
     * pulando quem teria nome duplicado no destino (para não juntar dois
     * alunos "Maria" achando que são a mesma pessoa).
     *
     * Retorna quantos alunos foram efetivamente movidos.
     */
    fun corrigirVinculoAlunos(disciplinaIdErrado: Long, turmaIdCorreto: Long): Int {
        if (disciplinaIdErrado == turmaIdCorreto) return 0 // já está certo, nada a fazer

        val db = writableDatabase
        var movidos = 0

        db.beginTransaction()
        try {
            val alunosParaMover = getAlunosByDisciplina(disciplinaIdErrado)
            for (aluno in alunosParaMover) {
                val jaExisteNoDestino = alunoComNomeExiste(aluno.nome, turmaIdCorreto)
                if (jaExisteNoDestino) {
                    // Provável duplicata (ex.: o aluno já foi recriado
                    // manualmente depois do restore). Não mexe, para não
                    // apagar/mesclar dados às cegas — fica para revisão manual.
                    continue
                }

                val nextNumero = db.rawQuery(
                    "SELECT MAX($COLUMN_NUMERO) FROM $TABLE_ALUNO WHERE $COLUMN_DISCIPLINA_ID = ?",
                    arrayOf(turmaIdCorreto.toString())
                ).use { c -> if (c.moveToFirst()) c.getInt(0) + 1 else 1 }

                val values = ContentValues().apply {
                    put(COLUMN_DISCIPLINA_ID, turmaIdCorreto)
                    put(COLUMN_NUMERO, nextNumero)
                }
                val linhasAfetadas = db.update(
                    TABLE_ALUNO, values,
                    "$COLUMN_ID = ?", arrayOf(aluno.id.toString())
                )
                if (linhasAfetadas > 0) movidos++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return movidos
    }

    // ─── Utilitários ───────────────────────────────────────────────────────────

    fun alunoComNomeExiste(nome: String, disciplinaId: Long): Boolean {
        val db = readableDatabase
        return db.query(
            TABLE_ALUNO, arrayOf(COLUMN_ID),
            "$COLUMN_NOME = ? AND $COLUMN_DISCIPLINA_ID = ?",
            arrayOf(nome, disciplinaId.toString()),
            null, null, null
        ).use { it.count > 0 }
    }

    fun temAlunoCriada(): Boolean {
        val db = readableDatabase
        return db.rawQuery("SELECT COUNT(*) FROM $TABLE_ALUNO", null)
            .use { c -> if (c.moveToFirst()) c.getInt(0) >= 45 else false }
    }

    // ─── Estatísticas ──────────────────────────────────────────────────────────

    fun getEstatisticasPorSexoEIdade(disciplinaId: Long): Map<String, Map<Int, Int>> {
        val db        = readableDatabase
        val resultado = mutableMapOf<String, MutableMap<Int, Int>>()
        val query = """
            SELECT $COLUMN_GENERO, $COLUMN_IDADE, COUNT(*) as total
            FROM $TABLE_ALUNO
            WHERE $COLUMN_DISCIPLINA_ID = ?
            GROUP BY $COLUMN_GENERO, $COLUMN_IDADE
        """.trimIndent()
        db.rawQuery(query, arrayOf(disciplinaId.toString())).use { c ->
            while (c.moveToNext()) {
                val genero = c.getString(c.getColumnIndexOrThrow(COLUMN_GENERO))
                val idade  = c.getInt(c.getColumnIndexOrThrow(COLUMN_IDADE))
                val total  = c.getInt(c.getColumnIndexOrThrow("total"))
                resultado.getOrPut(genero) { mutableMapOf() }[idade] = total
            }
        }
        return resultado
    }

    fun getEstatisticasDeficiencia(disciplinaId: Long): Map<String, Int> {
        val db        = readableDatabase
        val resultado = mutableMapOf<String, Int>()
        val query = """
            SELECT $COLUMN_TIPO_DEFICIENCIA, COUNT(*) as total
            FROM $TABLE_ALUNO
            WHERE $COLUMN_DISCIPLINA_ID = ? AND $COLUMN_TEM_DEFICIENCIA = 1
            GROUP BY $COLUMN_TIPO_DEFICIENCIA
        """.trimIndent()
        db.rawQuery(query, arrayOf(disciplinaId.toString())).use { c ->
            while (c.moveToNext()) {
                resultado[c.getString(c.getColumnIndexOrThrow(COLUMN_TIPO_DEFICIENCIA))] =
                    c.getInt(c.getColumnIndexOrThrow("total"))
            }
        }
        return resultado
    }

    fun getEstatisticasOrfandade(disciplinaId: Long): Map<String, Int> {
        val db        = readableDatabase
        val resultado = mutableMapOf<String, Int>()
        val query = """
            SELECT $COLUMN_TIPO_ORFAO, COUNT(*) as total
            FROM $TABLE_ALUNO
            WHERE $COLUMN_DISCIPLINA_ID = ? AND $COLUMN_EH_ORFAO = 1
            GROUP BY $COLUMN_TIPO_ORFAO
        """.trimIndent()
        db.rawQuery(query, arrayOf(disciplinaId.toString())).use { c ->
            while (c.moveToNext()) {
                resultado[c.getString(c.getColumnIndexOrThrow(COLUMN_TIPO_ORFAO))] =
                    c.getInt(c.getColumnIndexOrThrow("total"))
            }
        }
        return resultado
    }

    fun getEstatisticasSaidas(disciplinaId: Long): Map<String, Int> {
        val db        = readableDatabase
        val resultado = mutableMapOf<String, Int>()
        val query = """
            SELECT $COLUMN_MOTIVO_SAIDA, COUNT(*) as total
            FROM $TABLE_ALUNO
            WHERE $COLUMN_DISCIPLINA_ID = ? AND $COLUMN_STATUS_SAIDA = 'saiu'
            GROUP BY $COLUMN_MOTIVO_SAIDA
        """.trimIndent()
        db.rawQuery(query, arrayOf(disciplinaId.toString())).use { c ->
            while (c.moveToNext()) {
                resultado[c.getString(c.getColumnIndexOrThrow(COLUMN_MOTIVO_SAIDA))] =
                    c.getInt(c.getColumnIndexOrThrow("total"))
            }
        }
        return resultado
    }
}
