package com.ap.pautaa.escola.mapas

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.mapas.mapas.ClasseData

/**
 * Persistência LOCAL (SQLite puro, sem Firebase) do mapa de fim de trimestre de cada
 * sala online — mesmo formato de [ClasseData] calculado por
 * [com.ap.pautaa.mapas.mapas.MapasOnlineDataSource.calcularAproveitamentoPedagogico].
 *
 * Cada vez que o professor abre/recalcula o mapa de uma sala (MapasOnlineScreen), o
 * [ClasseData] resultante é gravado aqui via [salvar]. O mapa consolidado da escola
 * (MapaAproveitamentoScreen) lê tudo daqui com [buscarPorEscola] — não busca mais
 * alunos/notas no Firestore para montar a tabela, só a lista de salas da escola.
 *
 * Uma linha por (salaId, trimestre): sempre a fotografia mais recente calculada
 * naquele aparelho para aquela sala/trimestre (INSERT OR REPLACE).
 */
class MapaEscolaDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "mapa_escola.db"
        private const val DB_VERSION = 1
        private const val TABELA = "mapa_turma"

        private const val COL_SALA_ID = "sala_id"
        private const val COL_ESCOLA_ID = "escola_id"
        private const val COL_TRIMESTRE = "trimestre"
        private const val COL_NOME = "nome"
        private const val COL_MAT_M = "mat_m"
        private const val COL_MAT_HM = "mat_hm"
        private const val COL_ENT_M = "ent_m"
        private const val COL_ENT_HM = "ent_hm"
        private const val COL_TOTAL_M = "total_m"
        private const val COL_TOTAL_HM = "total_hm"
        private const val COL_DES_M = "des_m"
        private const val COL_DES_HM = "des_hm"
        private const val COL_TRANS_M = "trans_m"
        private const val COL_TRANS_HM = "trans_hm"
        private const val COL_OUTROS_M = "outros_m"
        private const val COL_OUTROS_HM = "outros_hm"
        private const val COL_TOTAL_SAIDAS_M = "total_saidas_m"
        private const val COL_TOTAL_SAIDAS_HM = "total_saidas_hm"
        private const val COL_AVAL_M = "aval_m"
        private const val COL_AVAL_HM = "aval_hm"
        private const val COL_POS_M = "pos_m"
        private const val COL_POS_HM = "pos_hm"
        private const val COL_ATUALIZADO_EM = "atualizado_em"

        @Volatile
        private var instancia: MapaEscolaDbHelper? = null

        fun getInstance(context: Context): MapaEscolaDbHelper =
            instancia ?: synchronized(this) {
                instancia ?: MapaEscolaDbHelper(context).also { instancia = it }
            }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABELA (
                $COL_SALA_ID TEXT NOT NULL,
                $COL_ESCOLA_ID TEXT NOT NULL,
                $COL_TRIMESTRE INTEGER NOT NULL,
                $COL_NOME TEXT NOT NULL,
                $COL_MAT_M INTEGER NOT NULL DEFAULT 0,
                $COL_MAT_HM INTEGER NOT NULL DEFAULT 0,
                $COL_ENT_M INTEGER NOT NULL DEFAULT 0,
                $COL_ENT_HM INTEGER NOT NULL DEFAULT 0,
                $COL_TOTAL_M INTEGER NOT NULL DEFAULT 0,
                $COL_TOTAL_HM INTEGER NOT NULL DEFAULT 0,
                $COL_DES_M INTEGER NOT NULL DEFAULT 0,
                $COL_DES_HM INTEGER NOT NULL DEFAULT 0,
                $COL_TRANS_M INTEGER NOT NULL DEFAULT 0,
                $COL_TRANS_HM INTEGER NOT NULL DEFAULT 0,
                $COL_OUTROS_M INTEGER NOT NULL DEFAULT 0,
                $COL_OUTROS_HM INTEGER NOT NULL DEFAULT 0,
                $COL_TOTAL_SAIDAS_M INTEGER NOT NULL DEFAULT 0,
                $COL_TOTAL_SAIDAS_HM INTEGER NOT NULL DEFAULT 0,
                $COL_AVAL_M INTEGER NOT NULL DEFAULT 0,
                $COL_AVAL_HM INTEGER NOT NULL DEFAULT 0,
                $COL_POS_M INTEGER NOT NULL DEFAULT 0,
                $COL_POS_HM INTEGER NOT NULL DEFAULT 0,
                $COL_ATUALIZADO_EM INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY ($COL_SALA_ID, $COL_TRIMESTRE)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_mapa_turma_escola ON $TABELA ($COL_ESCOLA_ID, $COL_TRIMESTRE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABELA")
        onCreate(db)
    }

    /** Grava (ou substitui) o mapa calculado para (salaId, trimestre). Chamada automática. */
    fun salvar(salaId: String, escolaId: String, trimestre: Int, classe: ClasseData) {
        val valores = ContentValues().apply {
            put(COL_SALA_ID, salaId)
            put(COL_ESCOLA_ID, escolaId)
            put(COL_TRIMESTRE, trimestre)
            put(COL_NOME, classe.nome)
            put(COL_MAT_M, classe.matM); put(COL_MAT_HM, classe.matHM)
            put(COL_ENT_M, classe.entM); put(COL_ENT_HM, classe.entHM)
            put(COL_TOTAL_M, classe.totalM); put(COL_TOTAL_HM, classe.totalHM)
            put(COL_DES_M, classe.desM); put(COL_DES_HM, classe.desHM)
            put(COL_TRANS_M, classe.transM); put(COL_TRANS_HM, classe.transHM)
            put(COL_OUTROS_M, classe.outrosM); put(COL_OUTROS_HM, classe.outrosHM)
            put(COL_TOTAL_SAIDAS_M, classe.totalSaidasM); put(COL_TOTAL_SAIDAS_HM, classe.totalSaidasHM)
            put(COL_AVAL_M, classe.avalM); put(COL_AVAL_HM, classe.avalHM)
            put(COL_POS_M, classe.posM); put(COL_POS_HM, classe.posHM)
            put(COL_ATUALIZADO_EM, System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            TABELA, null, valores, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    /** Lê o mapa salvo de UMA sala/trimestre, se existir. */
    fun buscar(salaId: String, trimestre: Int): ClasseData? {
        readableDatabase.query(
            TABELA, null,
            "$COL_SALA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(salaId, trimestre.toString()),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) return cursor.toClasseData()
        }
        return null
    }

    /**
     * Lê os mapas de TODAS as salas já sincronizadas desta escola, para um trimestre —
     * é o que alimenta o MapaAproveitamentoScreen, uma linha por turma.
     *
     * 100% local: não consulta o Firestore em nenhum momento. A lista de turmas que
     * aparece é exatamente o conjunto de salas que já tiveram seu mapa calculado (e
     * portanto gravado aqui) neste aparelho — se uma sala nunca foi aberta em
     * MapasOnlineScreen, ela simplesmente não aparece até que alguém a abra uma vez.
     */
    fun buscarPorEscola(escolaId: String, trimestre: Int): List<ClasseData> {
        val resultado = mutableListOf<ClasseData>()
        readableDatabase.query(
            TABELA, null,
            "$COL_ESCOLA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(escolaId, trimestre.toString()),
            null, null, "$COL_NOME ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                resultado.add(cursor.toClasseData())
            }
        }
        return resultado
    }

    /** Data (epoch millis) da última gravação de qualquer sala desta escola/trimestre, ou null. */
    fun ultimaAtualizacao(escolaId: String, trimestre: Int): Long? {
        readableDatabase.query(
            TABELA, arrayOf("MAX($COL_ATUALIZADO_EM)"),
            "$COL_ESCOLA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(escolaId, trimestre.toString()),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val valor = cursor.getLong(0)
                return if (valor > 0) valor else null
            }
        }
        return null
    }

    private fun Cursor.toClasseData(): ClasseData = ClasseData(
        nome = getString(getColumnIndexOrThrow(COL_NOME)),
        matM = getInt(getColumnIndexOrThrow(COL_MAT_M)), matHM = getInt(getColumnIndexOrThrow(COL_MAT_HM)),
        entM = getInt(getColumnIndexOrThrow(COL_ENT_M)), entHM = getInt(getColumnIndexOrThrow(COL_ENT_HM)),
        totalM = getInt(getColumnIndexOrThrow(COL_TOTAL_M)), totalHM = getInt(getColumnIndexOrThrow(COL_TOTAL_HM)),
        desM = getInt(getColumnIndexOrThrow(COL_DES_M)), desHM = getInt(getColumnIndexOrThrow(COL_DES_HM)),
        transM = getInt(getColumnIndexOrThrow(COL_TRANS_M)), transHM = getInt(getColumnIndexOrThrow(COL_TRANS_HM)),
        outrosM = getInt(getColumnIndexOrThrow(COL_OUTROS_M)), outrosHM = getInt(getColumnIndexOrThrow(COL_OUTROS_HM)),
        totalSaidasM = getInt(getColumnIndexOrThrow(COL_TOTAL_SAIDAS_M)),
        totalSaidasHM = getInt(getColumnIndexOrThrow(COL_TOTAL_SAIDAS_HM)),
        avalM = getInt(getColumnIndexOrThrow(COL_AVAL_M)), avalHM = getInt(getColumnIndexOrThrow(COL_AVAL_HM)),
        posM = getInt(getColumnIndexOrThrow(COL_POS_M)), posHM = getInt(getColumnIndexOrThrow(COL_POS_HM)),
        percRelM = percStr(getInt(getColumnIndexOrThrow(COL_AVAL_M)), getInt(getColumnIndexOrThrow(COL_MAT_M))),
        percRelHM = percStr(getInt(getColumnIndexOrThrow(COL_AVAL_HM)), getInt(getColumnIndexOrThrow(COL_MAT_HM))),
        percFimM = percStr(getInt(getColumnIndexOrThrow(COL_POS_M)), getInt(getColumnIndexOrThrow(COL_AVAL_M))),
        percFimHM = percStr(getInt(getColumnIndexOrThrow(COL_POS_HM)), getInt(getColumnIndexOrThrow(COL_AVAL_HM)))
    )

    private fun percStr(n: Int, d: Int): String {
        if (d <= 0) return "0.0"
        val valor = n * 100.0 / d
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
    }
}

/**
 * Ponto de acesso usado pela UI — mesmo formato dos outros repositórios locais do app
 * (ex.: NivelCumprimentoRepository), escondendo o SQLiteOpenHelper.
 */
object MapaEscolaRepository {

    /** Chamada automática toda vez que MapasOnlineScreen recalcula o mapa de uma sala. */
    fun salvar(context: Context, salaId: String, escolaId: String, trimestre: Int, classe: ClasseData) {
        MapaEscolaDbHelper.getInstance(context).salvar(salaId, escolaId, trimestre, classe)
    }

    fun buscar(context: Context, salaId: String, trimestre: Int): ClasseData? =
        MapaEscolaDbHelper.getInstance(context).buscar(salaId, trimestre)

    /** 100% local — nunca toca o Firestore. Uma linha por turma já sincronizada neste aparelho. */
    fun buscarPorEscola(context: Context, escolaId: String, trimestre: Int): List<ClasseData> =
        MapaEscolaDbHelper.getInstance(context).buscarPorEscola(escolaId, trimestre)

    fun ultimaAtualizacao(context: Context, escolaId: String, trimestre: Int): Long? =
        MapaEscolaDbHelper.getInstance(context).ultimaAtualizacao(escolaId, trimestre)
}

/**
 * Soma os [ClasseData] de várias turmas num único total geral da escola — mesmas
 * fórmulas de percentual do AproveitamentoPedagogico, aplicadas aos somatórios.
 */
fun List<ClasseData>.somarTotalEscola(nome: String = "Total"): ClasseData {
    fun perc(n: Int, d: Int): String {
        if (d <= 0) return "0.0"
        val valor = n * 100.0 / d
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
    }

    val matM = sumOf { it.matM }; val matHM = sumOf { it.matHM }
    val entM = sumOf { it.entM }; val entHM = sumOf { it.entHM }
    val totalM = sumOf { it.totalM }; val totalHM = sumOf { it.totalHM }
    val desM = sumOf { it.desM }; val desHM = sumOf { it.desHM }
    val transM = sumOf { it.transM }; val transHM = sumOf { it.transHM }
    val outrosM = sumOf { it.outrosM }; val outrosHM = sumOf { it.outrosHM }
    val totalSaidasM = sumOf { it.totalSaidasM }; val totalSaidasHM = sumOf { it.totalSaidasHM }
    val avalM = sumOf { it.avalM }; val avalHM = sumOf { it.avalHM }
    val posM = sumOf { it.posM }; val posHM = sumOf { it.posHM }

    return ClasseData(
        nome = nome,
        matM = matM, matHM = matHM,
        entM = entM, entHM = entHM,
        totalM = totalM, totalHM = totalHM,
        desM = desM, desHM = desHM,
        transM = transM, transHM = transHM,
        outrosM = outrosM, outrosHM = outrosHM,
        totalSaidasM = totalSaidasM, totalSaidasHM = totalSaidasHM,
        avalM = avalM, avalHM = avalHM,
        posM = posM, posHM = posHM,
        percRelM = perc(avalM, matM), percRelHM = perc(avalHM, matHM),
        percFimM = perc(posM, avalM), percFimHM = perc(posHM, avalHM)
    )
}
