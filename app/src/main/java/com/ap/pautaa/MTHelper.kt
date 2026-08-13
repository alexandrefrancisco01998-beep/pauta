package com.ap.pautaa

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues
import android.database.Cursor
import android.util.Log
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MTData(
    val alunoId: Long,
    val disciplinaId: Long,

    val mt1: Float? = null,
    val mt2: Float? = null,
    val mt3: Float? = null,
    val mediaFinal: Float? = null,

    //  opcionais
    val alunoNome: String? = null,
    val turmaId: Long? = null,
    val disciplinaNome: String? = null
)

data class ExameData(
    val id: Long,
    val alunoId: Long,
    val disciplinaId: Long,
    val nota: Float,
    val chamada: Int,
    val dataLancamento: Long
)

class MTHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "mt_database.db"
        private const val DATABASE_VERSION = 2 // Atualizado para incluir exames
        private const val TABLE_MT = "mt_notas"
        private const val TABLE_EXAMES = "exames"

        // Colunas da tabela MT
        private const val COLUMN_ID = "id"
        private const val COLUMN_ALUNO_ID = "aluno_id"
        private const val COLUMN_ALUNO_NOME = "aluno_nome"
        private const val COLUMN_TURMA_ID = "turma_id"
        private const val COLUMN_DISCIPLINA_ID = "disciplina_id"
        private const val COLUMN_DISCIPLINA_NOME = "disciplina_nome"
        private const val COLUMN_MT1 = "mt1"
        private const val COLUMN_MT2 = "mt2"
        private const val COLUMN_MT3 = "mt3"
        private const val COLUMN_MEDIA_FINAL = "media_final"
        private const val COLUMN_DATA_ATUALIZACAO = "data_atualizacao"

        // Colunas da tabela EXAMES
        private const val COLUMN_EXAME_ID = "id"
        private const val COLUMN_EXAME_ALUNO_ID = "aluno_id"
        private const val COLUMN_EXAME_DISCIPLINA_ID = "disciplina_id"
        private const val COLUMN_EXAME_NOTA = "nota"
        private const val COLUMN_EXAME_CHAMADA = "chamada"
        private const val COLUMN_EXAME_DATA = "data_lancamento"
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Criar tabela MT
        val createTableMT = """
            CREATE TABLE $TABLE_MT (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_ALUNO_ID INTEGER NOT NULL,
                $COLUMN_ALUNO_NOME TEXT NOT NULL,
                $COLUMN_TURMA_ID INTEGER NOT NULL,
                $COLUMN_DISCIPLINA_ID INTEGER NOT NULL,
                $COLUMN_DISCIPLINA_NOME TEXT NOT NULL,
                $COLUMN_MT1 REAL,
                $COLUMN_MT2 REAL,
                $COLUMN_MT3 REAL,
                $COLUMN_MEDIA_FINAL REAL,
                $COLUMN_DATA_ATUALIZACAO INTEGER DEFAULT (strftime('%s','now')),
                UNIQUE($COLUMN_ALUNO_ID, $COLUMN_TURMA_ID, $COLUMN_DISCIPLINA_ID)
            )
        """.trimIndent()

        // Criar tabela EXAMES
        val createTableExames = """
            CREATE TABLE $TABLE_EXAMES (
                $COLUMN_EXAME_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_EXAME_ALUNO_ID INTEGER NOT NULL,
                $COLUMN_EXAME_DISCIPLINA_ID INTEGER NOT NULL,
                $COLUMN_EXAME_NOTA REAL NOT NULL,
                $COLUMN_EXAME_CHAMADA INTEGER NOT NULL CHECK($COLUMN_EXAME_CHAMADA IN (1, 2)),
                $COLUMN_EXAME_DATA INTEGER NOT NULL,
                UNIQUE($COLUMN_EXAME_ALUNO_ID, $COLUMN_EXAME_DISCIPLINA_ID, $COLUMN_EXAME_CHAMADA)
            )
        """.trimIndent()

        db.execSQL(createTableMT)
        db.execSQL(createTableExames)

        // Criar índices para melhor performance
        db.execSQL("CREATE INDEX idx_turma_disciplina ON $TABLE_MT($COLUMN_TURMA_ID, $COLUMN_DISCIPLINA_ID)")
        db.execSQL("CREATE INDEX idx_aluno ON $TABLE_MT($COLUMN_ALUNO_ID)")
        db.execSQL("CREATE INDEX idx_exame_aluno ON $TABLE_EXAMES($COLUMN_EXAME_ALUNO_ID)")
        db.execSQL("CREATE INDEX idx_exame_disciplina ON $TABLE_EXAMES($COLUMN_EXAME_DISCIPLINA_ID)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        when (oldVersion) {
            1 -> {
                // Migração da versão 1 para 2 - adicionar tabela de exames
                val createTableExames = """
                    CREATE TABLE $TABLE_EXAMES (
                        $COLUMN_EXAME_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                        $COLUMN_EXAME_ALUNO_ID INTEGER NOT NULL,
                        $COLUMN_EXAME_DISCIPLINA_ID INTEGER NOT NULL,
                        $COLUMN_EXAME_NOTA REAL NOT NULL,
                        $COLUMN_EXAME_CHAMADA INTEGER NOT NULL CHECK($COLUMN_EXAME_CHAMADA IN (1, 2)),
                        $COLUMN_EXAME_DATA INTEGER NOT NULL,
                        UNIQUE($COLUMN_EXAME_ALUNO_ID, $COLUMN_EXAME_DISCIPLINA_ID, $COLUMN_EXAME_CHAMADA)
                    )
                """.trimIndent()
                db.execSQL(createTableExames)
                db.execSQL("CREATE INDEX idx_exame_aluno ON $TABLE_EXAMES($COLUMN_EXAME_ALUNO_ID)")
                db.execSQL("CREATE INDEX idx_exame_disciplina ON $TABLE_EXAMES($COLUMN_EXAME_DISCIPLINA_ID)")
            }
        }
    }

    // ==================== FUNÇÕES PARA MT ====================

    /**
     * Salva ou atualiza as notas MT de um aluno específico
     */
    fun salvarMTAluno(
        alunoId: Long,
        alunoNome: String,
        turmaId: Long,
        disciplinaId: Long,
        disciplinaNome: String,
        mt1: Float? = null,
        mt2: Float? = null,
        mt3: Float? = null
    ): Boolean {
        return try {
            val db = writableDatabase

            // Calcular média final se houver pelo menos uma nota MT
            val mediaFinal = calcularMediaFinal(mt1, mt2, mt3)

            val values = ContentValues().apply {
                put(COLUMN_ALUNO_ID, alunoId)
                put(COLUMN_ALUNO_NOME, alunoNome)
                put(COLUMN_TURMA_ID, turmaId)
                put(COLUMN_DISCIPLINA_ID, disciplinaId)
                put(COLUMN_DISCIPLINA_NOME, disciplinaNome)
                put(COLUMN_MT1, mt1)
                put(COLUMN_MT2, mt2)
                put(COLUMN_MT3, mt3)
                put(COLUMN_MEDIA_FINAL, mediaFinal)
                put(COLUMN_DATA_ATUALIZACAO, System.currentTimeMillis() / 1000)
            }

            val result = db.insertWithOnConflict(
                TABLE_MT,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )

            Log.d("MTHelper", "MT salvo para aluno $alunoId: MT1=$mt1, MT2=$mt2, MT3=$mt3, MF=$mediaFinal")
            result != -1L

        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao salvar MT do aluno $alunoId", e)
            false
        }
    }

    /**
     * Atualiza apenas uma nota MT específica de um trimestre
     */
    fun atualizarMTTrimestre(
        alunoId: Long,
        alunoNome: String,
        turmaId: Long,
        disciplinaId: Long,
        disciplinaNome: String,
        trimestre: Int,
        valorMT: Float?
    ): Boolean {
        if (trimestre !in 1..3) {
            Log.e("MTHelper", "Trimestre inválido: $trimestre")
            return false
        }

        return try {
            // Primeiro, verificar se o registro já existe
            val mtAtual = obterMTAluno(alunoId, turmaId, disciplinaId)

            val mt1 = if (trimestre == 1) valorMT else mtAtual?.mt1
            val mt2 = if (trimestre == 2) valorMT else mtAtual?.mt2
            val mt3 = if (trimestre == 3) valorMT else mtAtual?.mt3

            // Salvar com os novos valores
            salvarMTAluno(alunoId, alunoNome, turmaId, disciplinaId, disciplinaNome, mt1, mt2, mt3)

        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao atualizar MT do trimestre $trimestre para aluno $alunoId", e)
            false
        }
    }

    /**
     * Obtém os dados MT de um aluno específico
     */
    fun obterMTAluno(alunoId: Long, turmaId: Long, disciplinaId: Long): MTData? {
        return try {
            val db = readableDatabase
            val cursor = db.query(
                TABLE_MT,
                null,
                "$COLUMN_ALUNO_ID = ? AND $COLUMN_TURMA_ID = ? AND $COLUMN_DISCIPLINA_ID = ?",
                arrayOf(alunoId.toString(), turmaId.toString(), disciplinaId.toString()),
                null,
                null,
                null
            )

            cursor.use {
                if (it.moveToFirst()) {
                    MTData(
                        alunoId = it.getLong(it.getColumnIndexOrThrow(COLUMN_ALUNO_ID)),
                        alunoNome = it.getString(it.getColumnIndexOrThrow(COLUMN_ALUNO_NOME)),
                        turmaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_TURMA_ID)),
                        disciplinaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_DISCIPLINA_ID)),
                        disciplinaNome = it.getString(it.getColumnIndexOrThrow(COLUMN_DISCIPLINA_NOME)),
                        mt1 = it.getFloatOrNull(COLUMN_MT1),
                        mt2 = it.getFloatOrNull(COLUMN_MT2),
                        mt3 = it.getFloatOrNull(COLUMN_MT3),
                        mediaFinal = it.getFloatOrNull(COLUMN_MEDIA_FINAL)
                    )
                } else null
            }
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter MT do aluno $alunoId", e)
            null
        }
    }

    /**
     * Obtém todos os alunos de uma turma específica e disciplina específica
     */
    fun obterMTTurmaDisciplina(turmaId: Long, disciplinaId: Long): List<MTData> {
        return try {
            val db = readableDatabase
            val mtList = mutableListOf<MTData>()

            val cursor = db.query(
                TABLE_MT,
                null,
                "$COLUMN_TURMA_ID = ? AND $COLUMN_DISCIPLINA_ID = ?",
                arrayOf(turmaId.toString(), disciplinaId.toString()),
                null,
                null,
                "$COLUMN_ALUNO_NOME ASC"
            )

            cursor.use {
                while (it.moveToNext()) {
                    val mtData = MTData(
                        alunoId = it.getLong(it.getColumnIndexOrThrow(COLUMN_ALUNO_ID)),
                        alunoNome = it.getString(it.getColumnIndexOrThrow(COLUMN_ALUNO_NOME)),
                        turmaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_TURMA_ID)),
                        disciplinaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_DISCIPLINA_ID)),
                        disciplinaNome = it.getString(it.getColumnIndexOrThrow(COLUMN_DISCIPLINA_NOME)),
                        mt1 = it.getFloatOrNull(COLUMN_MT1),
                        mt2 = it.getFloatOrNull(COLUMN_MT2),
                        mt3 = it.getFloatOrNull(COLUMN_MT3),
                        mediaFinal = it.getFloatOrNull(COLUMN_MEDIA_FINAL)
                    )
                    mtList.add(mtData)
                }
            }

            mtList
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter MT da turma $turmaId, disciplina $disciplinaId", e)
            emptyList()
        }
    }

    /**
     * Obtém todos os alunos de uma turma (independente da disciplina)
     */
    fun obterMTTurma(turmaId: Long): List<MTData> {
        return try {
            val db = readableDatabase
            val mtList = mutableListOf<MTData>()

            val cursor = db.query(
                TABLE_MT,
                null,
                "$COLUMN_TURMA_ID = ?",
                arrayOf(turmaId.toString()),
                null,
                null,
                "$COLUMN_ALUNO_NOME ASC, $COLUMN_DISCIPLINA_NOME ASC"
            )

            cursor.use {
                while (it.moveToNext()) {
                    val mtData = MTData(
                        alunoId = it.getLong(it.getColumnIndexOrThrow(COLUMN_ALUNO_ID)),
                        alunoNome = it.getString(it.getColumnIndexOrThrow(COLUMN_ALUNO_NOME)),
                        turmaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_TURMA_ID)),
                        disciplinaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_DISCIPLINA_ID)),
                        disciplinaNome = it.getString(it.getColumnIndexOrThrow(COLUMN_DISCIPLINA_NOME)),
                        mt1 = it.getFloatOrNull(COLUMN_MT1),
                        mt2 = it.getFloatOrNull(COLUMN_MT2),
                        mt3 = it.getFloatOrNull(COLUMN_MT3),
                        mediaFinal = it.getFloatOrNull(COLUMN_MEDIA_FINAL)
                    )
                    mtList.add(mtData)
                }
            }

            mtList
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter MT da turma $turmaId", e)
            emptyList()
        }
    }

    /**
     * Obtém estatísticas da turma/disciplina
     */
    fun obterEstatisticasTurma(turmaId: Long, disciplinaId: Long): Map<String, Any> {
        return try {
            val db = readableDatabase
            val stats = mutableMapOf<String, Any>()

            val cursor = db.rawQuery("""
                SELECT 
                    COUNT(*) as total_alunos,
                    AVG($COLUMN_MEDIA_FINAL) as media_turma,
                    MIN($COLUMN_MEDIA_FINAL) as menor_media,
                    MAX($COLUMN_MEDIA_FINAL) as maior_media,
                    COUNT(CASE WHEN $COLUMN_MEDIA_FINAL >= 10 THEN 1 END) as aprovados,
                    COUNT(CASE WHEN $COLUMN_MEDIA_FINAL < 10 THEN 1 END) as reprovados
                FROM $TABLE_MT 
                WHERE $COLUMN_TURMA_ID = ? AND $COLUMN_DISCIPLINA_ID = ? 
                AND $COLUMN_MEDIA_FINAL IS NOT NULL
            """, arrayOf(turmaId.toString(), disciplinaId.toString()))

            cursor.use {
                if (it.moveToFirst()) {
                    stats["total_alunos"] = it.getInt(0)
                    stats["media_turma"] = it.getDouble(1)
                    stats["menor_media"] = it.getDouble(2)
                    stats["maior_media"] = it.getDouble(3)
                    stats["aprovados"] = it.getInt(4)
                    stats["reprovados"] = it.getInt(5)
                }
            }

            stats
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter estatísticas", e)
            emptyMap()
        }
    }

    /**
     * Remove um registro específico
     */
    fun removerMTAluno(alunoId: Long, turmaId: Long, disciplinaId: Long): Boolean {
        return try {
            val db = writableDatabase
            val result = db.delete(
                TABLE_MT,
                "$COLUMN_ALUNO_ID = ? AND $COLUMN_TURMA_ID = ? AND $COLUMN_DISCIPLINA_ID = ?",
                arrayOf(alunoId.toString(), turmaId.toString(), disciplinaId.toString())
            )
            result > 0
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao remover MT do aluno $alunoId", e)
            false
        }
    }

    /**
     * Limpa todos os dados de uma turma/disciplina
     */
    fun limparMTTurmaDisciplina(turmaId: Long, disciplinaId: Long): Boolean {
        return try {
            val db = writableDatabase
            val result = db.delete(
                TABLE_MT,
                "$COLUMN_TURMA_ID = ? AND $COLUMN_DISCIPLINA_ID = ?",
                arrayOf(turmaId.toString(), disciplinaId.toString())
            )
            Log.d("MTHelper", "Removidos $result registros da turma $turmaId, disciplina $disciplinaId")
            true
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao limpar MT da turma/disciplina", e)
            false
        }
    }

    // ==================== FUNÇÕES PARA EXAMES ====================

    /**
     * Lançar nota de exame (1ª ou 2ª chamada)
     */
    fun lancarExame(
        alunoId: Long,
        disciplinaId: Long,
        nota: Float,
        chamada: Int
    ): Boolean {
        if (chamada !in 1..2) {
            Log.e("MTHelper", "Chamada inválida: $chamada. Deve ser 1 ou 2")
            return false
        }

        if (nota < 0 || nota > 20) {
            Log.e("MTHelper", "Nota inválida: $nota. Deve estar entre 0 e 20")
            return false
        }

        return try {
            val db = writableDatabase

            val values = ContentValues().apply {
                put(COLUMN_EXAME_ALUNO_ID, alunoId)
                put(COLUMN_EXAME_DISCIPLINA_ID, disciplinaId)
                put(COLUMN_EXAME_NOTA, nota)
                put(COLUMN_EXAME_CHAMADA, chamada)
                put(COLUMN_EXAME_DATA, System.currentTimeMillis())
            }

            val result = db.insertWithOnConflict(
                TABLE_EXAMES,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )

            Log.d("MTHelper", "Exame lançado: Aluno=$alunoId, Disciplina=$disciplinaId, Nota=$nota, Chamada=$chamada")
            result != -1L

        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao lançar exame", e)
            false
        }
    }

    /**
     * Obter nota de exame de um aluno
     */
    fun obterExameAluno(alunoId: Long, disciplinaId: Long, chamada: Int): ExameData? {
        return try {
            val db = readableDatabase
            val cursor = db.query(
                TABLE_EXAMES,
                null,
                "$COLUMN_EXAME_ALUNO_ID = ? AND $COLUMN_EXAME_DISCIPLINA_ID = ? AND $COLUMN_EXAME_CHAMADA = ?",
                arrayOf(alunoId.toString(), disciplinaId.toString(), chamada.toString()),
                null,
                null,
                null
            )

            cursor.use {
                if (it.moveToFirst()) {
                    ExameData(
                        id = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_ID)),
                        alunoId = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_ALUNO_ID)),
                        disciplinaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_DISCIPLINA_ID)),
                        nota = it.getFloat(it.getColumnIndexOrThrow(COLUMN_EXAME_NOTA)),
                        chamada = it.getInt(it.getColumnIndexOrThrow(COLUMN_EXAME_CHAMADA)),
                        dataLancamento = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_DATA))
                    )
                } else null
            }
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter exame do aluno", e)
            null
        }
    }

    /**
     * Obter todos os exames de uma disciplina
     */
    fun obterExamesDisciplina(disciplinaId: Long, chamada: Int? = null): List<ExameData> {
        return try {
            val db = readableDatabase
            val examesList = mutableListOf<ExameData>()

            val selection = if (chamada != null) {
                "$COLUMN_EXAME_DISCIPLINA_ID = ? AND $COLUMN_EXAME_CHAMADA = ?"
            } else {
                "$COLUMN_EXAME_DISCIPLINA_ID = ?"
            }

            val selectionArgs = if (chamada != null) {
                arrayOf(disciplinaId.toString(), chamada.toString())
            } else {
                arrayOf(disciplinaId.toString())
            }

            val cursor = db.query(
                TABLE_EXAMES,
                null,
                selection,
                selectionArgs,
                null,
                null,
                "$COLUMN_EXAME_CHAMADA ASC, $COLUMN_EXAME_ALUNO_ID ASC"
            )

            cursor.use {
                while (it.moveToNext()) {
                    val exameData = ExameData(
                        id = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_ID)),
                        alunoId = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_ALUNO_ID)),
                        disciplinaId = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_DISCIPLINA_ID)),
                        nota = it.getFloat(it.getColumnIndexOrThrow(COLUMN_EXAME_NOTA)),
                        chamada = it.getInt(it.getColumnIndexOrThrow(COLUMN_EXAME_CHAMADA)),
                        dataLancamento = it.getLong(it.getColumnIndexOrThrow(COLUMN_EXAME_DATA))
                    )
                    examesList.add(exameData)
                }
            }

            examesList
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter exames da disciplina", e)
            emptyList()
        }
    }

    /**
     * Remover exame
     */
    fun removerExame(alunoId: Long, disciplinaId: Long, chamada: Int): Boolean {
        return try {
            val db = writableDatabase
            val result = db.delete(
                TABLE_EXAMES,
                "$COLUMN_EXAME_ALUNO_ID = ? AND $COLUMN_EXAME_DISCIPLINA_ID = ? AND $COLUMN_EXAME_CHAMADA = ?",
                arrayOf(alunoId.toString(), disciplinaId.toString(), chamada.toString())
            )
            result > 0
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao remover exame", e)
            false
        }
    }

    /**
     * Obter estatísticas de exames
     */
    fun obterEstatisticasExames(disciplinaId: Long, chamada: Int): Map<String, Any> {
        return try {
            val db = readableDatabase
            val stats = mutableMapOf<String, Any>()

            val cursor = db.rawQuery("""
                SELECT 
                    COUNT(*) as total_realizados,
                    AVG($COLUMN_EXAME_NOTA) as media_exames,
                    MIN($COLUMN_EXAME_NOTA) as menor_nota,
                    MAX($COLUMN_EXAME_NOTA) as maior_nota,
                    COUNT(CASE WHEN $COLUMN_EXAME_NOTA >= 10 THEN 1 END) as aprovados,
                    COUNT(CASE WHEN $COLUMN_EXAME_NOTA < 10 THEN 1 END) as reprovados
                FROM $TABLE_EXAMES 
                WHERE $COLUMN_EXAME_DISCIPLINA_ID = ? AND $COLUMN_EXAME_CHAMADA = ?
            """, arrayOf(disciplinaId.toString(), chamada.toString()))

            cursor.use {
                if (it.moveToFirst()) {
                    stats["total_realizados"] = it.getInt(0)
                    stats["media_exames"] = it.getDouble(1)
                    stats["menor_nota"] = it.getDouble(2)
                    stats["maior_nota"] = it.getDouble(3)
                    stats["aprovados"] = it.getInt(4)
                    stats["reprovados"] = it.getInt(5)
                }
            }

            stats
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao obter estatísticas de exames", e)
            emptyMap()
        }
    }

    // ==================== FUNÇÕES AUXILIARES ====================

    private fun calcularMediaFinal(mt1: Float?, mt2: Float?, mt3: Float?): Float? {
        val notas = listOfNotNull(mt1, mt2, mt3)
        return if (notas.isNotEmpty()) {
            notas.sum() / notas.size
        } else null
    }

    private fun Cursor.getFloatOrNull(columnName: String): Float? {
        val columnIndex = getColumnIndexOrThrow(columnName)
        return if (isNull(columnIndex)) null else getFloat(columnIndex)
    }

    /**
     * Limpar todos os dados do banco
     */
    fun limparTodosDados() {
        val db = writableDatabase
        try {
            db.execSQL("DELETE FROM $TABLE_EXAMES")
            db.execSQL("DELETE FROM $TABLE_MT")
            Log.d("MTHelper", "Todos os dados foram limpos")
        } catch (e: Exception) {
            Log.e("MTHelper", "Erro ao limpar dados", e)
        }
    }

    /**
     * Obter tamanho do banco em MB
     */
    fun obterTamanhoBanco(context: Context): Double {
        val dbFile = context.getDatabasePath(DATABASE_NAME)
        return if (dbFile.exists()) {
            dbFile.length() / (1024.0 * 1024.0)
        } else {
            0.0
        }
    }

    /**
     * Garante que a tabela MT está sincronizada com as notas brutas.
     * Chama antes de gerar qualquer PDF que dependa de MT.
     */
    suspend fun sincronizarMTTurma(
        turmaId: Long,
        notaRepository: NotaRepository,
        alunoHelper: AlunoHelper,
        disciplinaHelper: DisciplinaHelper
    ) = withContext(Dispatchers.IO) {

        val alunos = alunoHelper.getAlunosByTurma(turmaId)
        val disciplinas = disciplinaHelper.getDisciplinasByTurma(turmaId)

        alunos.forEach { aluno ->
            disciplinas.forEach { disciplina ->
                val notas = notaRepository
                    .getNotasByAlunoAndDisciplina(aluno.id, disciplina.id)

                for (trimestre in 1..3) {
                    val base  = (trimestre - 1) * 6
                    val macs  = notas[base + 3]?.replace(",", ".")?.toFloatOrNull()
                    val at    = notas[base + 4]?.replace(",", ".")?.toFloatOrNull()

                    // Só calcula se tiver pelo menos um dos dois valores
                    if (macs != null || at != null) {
                        val mt = Math.round(
                            ((macs ?: 0f) * 2f + (at ?: 0f)) / 3f
                        ).toFloat()

                        atualizarMTTrimestre(
                            alunoId        = aluno.id,
                            alunoNome      = aluno.nome,
                            turmaId        = turmaId,
                            disciplinaId   = disciplina.id,
                            disciplinaNome = disciplina.nome,
                            trimestre      = trimestre,
                            valorMT        = mt
                        )
                    }
                }
            }
        }
    }


}
