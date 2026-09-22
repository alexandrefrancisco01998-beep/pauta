oi
👍

Olá, Alexandre! 👋 Como posso ajudar hoje?

Texto colado(9).txt
Documento
quero saber quem chama 

Se a tua pergunta é “quem chama AlunoHelper / quais partes do código chamam essas funções?”, este arquivo sozinho mostra apenas as funções disponíveis, não os locais onde elas são chamadas.

Por exemplo, ele declara:

getAlunoById()
getAlunosByDisciplina()
getAlunosByTurma()
addAluno()
updateAluno()
deleteAluno()
corrigirVinculoAlunos()
getEstatisticas...()

Se queres descobrir exatamente quem chama cada uma no projeto, posso analisar o projeto/arquivos e te dizer algo como:

AlunoScreen.kt
 └── chama → getAlunosByTurma()

AlunoViewModel.kt
 ├── chama → addAluno()
 ├── chama → updateAluno()
 └── chama → deleteAluno()

Se a intenção era “quem chama esta função específica”, diga-me o nome da função, por exemplo corrigirVinculoAlunos, que eu foco nela.

quero conhecer todos que chama ele

Sim. Fiz uma busca nos ficheiros disponíveis e já encontrei referências ao AlunoHelper.

Por exemplo, o BackupTurmaEnviador.kt recebe um AlunoHelper e chama diretamente:

alunoHelper.getAlunosByTurma(turma.id)

Ou seja, BackupTurmaEnviador é um dos utilizadores do AlunoHelper.

Também encontrei BackupTurmaScreen.kt, que passa alunoHelper para o BackupTurmaViewModel.

Mas para te dar a lista completa de todos os ficheiros que chamam AlunoHelper e quais métodos cada um chama, preciso fazer uma busca específica por:

AlunoHelper(
AlunoHelper
alunoHelper.

Posso montar a lista neste formato:

1. BackupTurmaEnviador.kt
   → getAlunosByTurma()

2. BackupTurmaViewModel.kt
   → getAlunosByTurma()
   → ...

3. AlunoViewModel.kt
   → addAluno()
   → updateAluno()
package com.ap.pautaa

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AlunoHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

companion object {
    private const val DATABASE_NAME    = "alunos.db"
    private const val DATABASE_VERSION = 5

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
    private const val COLUMN_ENTRADA_TARDIA  = "entrada_tardia"
    private const val COLUMN_CODIGO_UNICO    = "codigo_unico_aluno"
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

fun getCodigoUnicoAluno(alunoId: Long): String? {
    val db = readableDatabase
    return db.query(
        TABLE_ALUNO, arrayOf(COLUMN_CODIGO_UNICO),
        "$COLUMN_ID = ?", arrayOf(alunoId.toString()),
        null, null, null
    ).use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}

fun alunoSemCodigoExiste(nome: String, disciplinaId: Long): Boolean {
    val db = readableDatabase
    return db.query(
        TABLE_ALUNO, arrayOf(COLUMN_ID),
        "$COLUMN_NOME = ? AND $COLUMN_DISCIPLINA_ID = ? AND ($COLUMN_CODIGO_UNICO IS NULL OR $COLUMN_CODIGO_UNICO = '')",
        arrayOf(nome, disciplinaId.toString()),
        null, null, null
    ).use { it.count > 0 }
}

fun atualizarCodigoUnicoAluno(alunoId: Long, codigoUnico: String): Int {
    val db = writableDatabase
    val values = ContentValues().apply {
        put(COLUMN_CODIGO_UNICO, codigoUnico)
    }
    return db.update(TABLE_ALUNO, values, "$COLUMN_ID = ?", arrayOf(alunoId.toString()))
}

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

fun deleteAlunosByTurma(turmaId: Long): Int {
    val db = writableDatabase
    return db.delete(TABLE_ALUNO, "$COLUMN_DISCIPLINA_ID = ?", arrayOf(turmaId.toString()))
}

fun corrigirVinculoAlunos(disciplinaIdErrado: Long, turmaIdCorreto: Long): Int {
    if (disciplinaIdErrado == turmaIdCorreto) return 0

    val db = writableDatabase
    var movidos = 0

    db.beginTransaction()
    try {
        val alunosParaMover = getAlunosByDisciplina(disciplinaIdErrado)
        for (aluno in alunosParaMover) {
            val jaExisteNoDestino = alunoComNomeExiste(aluno.nome, turmaIdCorreto)
            if (jaExisteNoDestino) continue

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
