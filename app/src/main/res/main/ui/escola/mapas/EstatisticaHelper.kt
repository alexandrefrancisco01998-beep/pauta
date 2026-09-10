package com.ap.pautaa.escola.mapas

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.Aluno
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext

class EstatisticaHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "estatistica_escola.db"
        private const val DB_VERSION = 1

        private const val TAB_TURMAS = "turmas_estat"
        private const val TAB_ALUNOS = "alunos_estat"
    }

    /**
     * Emite um sinal (o escolaId afetado) sempre que uma turma ou lista de alunos
     * é gravada. Quem lê os dados (repository/UI) deve observar este flow e
     * reconsultar o SQLite a cada emissão, em vez de fazer uma leitura única.
     * replay = 1 garante que um novo coletor recebe imediatamente o último sinal,
     * evitando estados vazios só porque chegou "atrasado".
     */
    private val _alteracoes = MutableSharedFlow<String>(
        replay = 1,
        extraBufferCapacity = 64
    )
    val alteracoes: SharedFlow<String> = _alteracoes.asSharedFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TAB_TURMAS (
                turma_id      TEXT NOT NULL,
                escola_id     TEXT NOT NULL,
                nome          TEXT NOT NULL,
                classe        TEXT NOT NULL DEFAULT '',
                atualizado_em INTEGER NOT NULL,
                PRIMARY KEY (turma_id, escola_id)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TAB_ALUNOS (
                aluno_id         TEXT NOT NULL,
                turma_id         TEXT NOT NULL,
                escola_id        TEXT NOT NULL,
                nome             TEXT NOT NULL,
                genero           TEXT NOT NULL DEFAULT 'H',
                idade            INTEGER NOT NULL DEFAULT 0,
                tem_deficiencia  INTEGER NOT NULL DEFAULT 0,
                tipo_deficiencia TEXT NOT NULL DEFAULT '',
                eh_orfao         INTEGER NOT NULL DEFAULT 0,
                tipo_orfao       TEXT NOT NULL DEFAULT '',
                atualizado_em    INTEGER NOT NULL,
                PRIMARY KEY (aluno_id, turma_id)
            )
            """.trimIndent()
        )

        db.execSQL("CREATE INDEX idx_alunos_estat_turma ON $TAB_ALUNOS(turma_id, escola_id)")
        db.execSQL("CREATE INDEX idx_turmas_estat_escola ON $TAB_TURMAS(escola_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TAB_ALUNOS")
        db.execSQL("DROP TABLE IF EXISTS $TAB_TURMAS")
        onCreate(db)
    }

    suspend fun salvarTurma(escolaId: String, turmaId: String, nome: String, classe: String) =
        withContext(Dispatchers.IO) {
            val valores = ContentValues().apply {
                put("turma_id", turmaId)
                put("escola_id", escolaId)
                put("nome", nome)
                put("classe", classe)
                put("atualizado_em", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict(TAB_TURMAS, null, valores, SQLiteDatabase.CONFLICT_REPLACE)
            _alteracoes.emit(escolaId)
        }

    suspend fun salvarAlunosDaTurma(escolaId: String, turmaId: String, alunos: List<Aluno>) =
        withContext(Dispatchers.IO) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete(TAB_ALUNOS, "turma_id = ? AND escola_id = ?", arrayOf(turmaId, escolaId))
                val agora = System.currentTimeMillis()
                alunos.forEach { aluno ->
                    val valores = ContentValues().apply {
                        put("aluno_id", aluno.id.toString()) 
                        put("turma_id", turmaId)
                        put("escola_id", escolaId)
                        put("nome", aluno.nome)
                        put("genero", aluno.genero)
                        put("idade", aluno.idade)
                        put("tem_deficiencia", if (aluno.temDeficiencia) 1 else 0)
                        put("tipo_deficiencia", aluno.tipoDeficiencia)
                        put("eh_orfao", if (aluno.ehOrfao) 1 else 0)
                        put("tipo_orfao", aluno.tipoOrfao)
                        put("atualizado_em", agora)
                    }
                    db.insertWithOnConflict(TAB_ALUNOS, null, valores, SQLiteDatabase.CONFLICT_REPLACE)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            _alteracoes.emit(escolaId)
        }

    data class TurmaCache(
        val turmaId: String,
        val nome: String,
        val classe: String
    )

    suspend fun getTodosAlunosDaEscola(escolaId: String): Map<TurmaCache, List<Aluno>> =
        withContext(Dispatchers.IO) {
            val resultado = LinkedHashMap<TurmaCache, MutableList<Aluno>>()
            
            val query = """
                SELECT 
                    t.turma_id, t.nome, t.classe, 
                    a.aluno_id, a.nome, a.genero, a.idade, 
                    a.tem_deficiencia, a.tipo_deficiencia, a.eh_orfao, a.tipo_orfao
                FROM $TAB_TURMAS t
                LEFT JOIN $TAB_ALUNOS a ON t.turma_id = a.turma_id AND t.escola_id = a.escola_id
                WHERE t.escola_id = ?
                ORDER BY t.nome, a.nome
            """.trimIndent()

            readableDatabase.rawQuery(query, arrayOf(escolaId)).use { cursor ->
                val mapaTurmas = mutableMapOf<String, TurmaCache>()
                var turmaAtualId = ""
                var numeroAtual = 1

                while (cursor.moveToNext()) {
                    val turmaId = cursor.getString(0)

                    if (turmaId != turmaAtualId) {
                        turmaAtualId = turmaId
                        numeroAtual = 1
                    }

                    val turma = mapaTurmas.getOrPut(turmaId) {
                        TurmaCache(
                            turmaId = turmaId,
                            nome = cursor.getString(1),
                            classe = cursor.getString(2)
                        )
                    }

                    val listaAlunos = resultado.getOrPut(turma) { mutableListOf() }

                    if (!cursor.isNull(3)) {
                        val docId = cursor.getString(3)
                        listaAlunos += Aluno(
                            id = docId.hashCode().toLong(),
                            nome = cursor.getString(4),
                            genero = cursor.getString(5),
                            idade = cursor.getInt(6),
                            disciplinaId = turmaId.hashCode().toLong(),
                            numero = numeroAtual++,
                            temDeficiencia = cursor.getInt(7) == 1,
                            tipoDeficiencia = cursor.getString(8) ?: "",
                            ehOrfao = cursor.getInt(9) == 1,
                            tipoOrfao = cursor.getString(10) ?: ""
                        )
                    }
                }
            }
            resultado
        }
}
