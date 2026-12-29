package com.ap.pautaa.escola.mapas

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.mapas.mapas.ApAd
import com.ap.pautaa.mapas.mapas.ClasseData
import com.ap.pautaa.mapas.mapas.DisciplinaResultado
import com.ap.pautaa.mapas.mapas.LinhaNivelCumprimento
import com.ap.pautaa.mapas.mapas.NivelCumprimento

/**
 * Persistência LOCAL (SQLite puro, sem Firebase) das 3 tabelas que aparecem no mapa de
 * fim de trimestre de cada sala online — os mesmos blocos de [com.ap.pautaa.main.ui.mapas.MapasOnlineScreen]:
 *   1. Aproveitamento pedagógico  → [ClasseData]
 *   2. Resultado de avaliação     → [DisciplinaResultado] (uma linha por disciplina)
 *   3. Nível de cumprimento       → [NivelCumprimento] (uma linha por disciplina, 6 classes)
 *
 * Cada vez que o professor abre/recalcula o mapa de uma sala, os 3 blocos são gravados
 * aqui via [salvar]. O mapa consolidado da escola (MapaAproveitamentoScreen) lê tudo
 * daqui — nunca consulta o Firestore para montar as tabelas.
 */
class MapaEscolaDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "mapa_escola.db"
        private const val DB_VERSION = 2

        private const val TABELA_TURMA = "mapa_turma"
        private const val TABELA_DISCIPLINA = "mapa_disciplina"
        private const val TABELA_NIVEL = "mapa_nivel_cumprimento"

        // Comuns às 3 tabelas
        private const val COL_SALA_ID = "sala_id"
        private const val COL_ESCOLA_ID = "escola_id"
        private const val COL_TRIMESTRE = "trimestre"
        private const val COL_ATUALIZADO_EM = "atualizado_em"

        // mapa_turma (Aproveitamento pedagógico)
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
        private const val COL_FALECIDOS_M = "outros_m"
        private const val COL_FALECIDOS_HM = "outros_hm"
        private const val COL_TOTAL_SAIDAS_M = "total_saidas_m"
        private const val COL_TOTAL_SAIDAS_HM = "total_saidas_hm"
        private const val COL_AVAL_M = "aval_m"
        private const val COL_AVAL_HM = "aval_hm"
        private const val COL_POS_M = "pos_m"
        private const val COL_POS_HM = "pos_hm"

        // mapa_disciplina (Resultado de avaliação)
        private const val COL_DISCIPLINA = "disciplina"
        private const val COL_D_AVAL_M = "aval_m"
        private const val COL_D_AVAL_HM = "aval_hm"
        private const val COL_D_POS_M = "pos_m"
        private const val COL_D_POS_HM = "pos_hm"

        // mapa_nivel_cumprimento (Nível de cumprimento)
        private const val COL_CLASSE_INDEX = "classe_index"
        private const val COL_AP = "ap"
        private const val COL_AD = "ad"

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
            CREATE TABLE $TABELA_TURMA (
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
                $COL_FALECIDOS_M INTEGER NOT NULL DEFAULT 0,
                $COL_FALECIDOS_HM INTEGER NOT NULL DEFAULT 0,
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
        db.execSQL("CREATE INDEX idx_mapa_turma_escola ON $TABELA_TURMA ($COL_ESCOLA_ID, $COL_TRIMESTRE)")

        db.execSQL(
            """
            CREATE TABLE $TABELA_DISCIPLINA (
                $COL_SALA_ID TEXT NOT NULL,
                $COL_ESCOLA_ID TEXT NOT NULL,
                $COL_TRIMESTRE INTEGER NOT NULL,
                $COL_NOME TEXT NOT NULL,
                $COL_DISCIPLINA TEXT NOT NULL,
                $COL_D_AVAL_M INTEGER NOT NULL DEFAULT 0,
                $COL_D_AVAL_HM INTEGER NOT NULL DEFAULT 0,
                $COL_D_POS_M INTEGER NOT NULL DEFAULT 0,
                $COL_D_POS_HM INTEGER NOT NULL DEFAULT 0,
                $COL_ATUALIZADO_EM INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY ($COL_SALA_ID, $COL_TRIMESTRE, $COL_DISCIPLINA)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_mapa_disciplina_escola ON $TABELA_DISCIPLINA ($COL_ESCOLA_ID, $COL_TRIMESTRE)")

        db.execSQL(
            """
            CREATE TABLE $TABELA_NIVEL (
                $COL_SALA_ID TEXT NOT NULL,
                $COL_ESCOLA_ID TEXT NOT NULL,
                $COL_TRIMESTRE INTEGER NOT NULL,
                $COL_NOME TEXT NOT NULL,
                $COL_DISCIPLINA TEXT NOT NULL,
                $COL_CLASSE_INDEX INTEGER NOT NULL,
                $COL_AP INTEGER NOT NULL DEFAULT 0,
                $COL_AD INTEGER NOT NULL DEFAULT 0,
                $COL_ATUALIZADO_EM INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY ($COL_SALA_ID, $COL_TRIMESTRE, $COL_DISCIPLINA, $COL_CLASSE_INDEX)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_mapa_nivel_escola ON $TABELA_NIVEL ($COL_ESCOLA_ID, $COL_TRIMESTRE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABELA_TURMA")
        db.execSQL("DROP TABLE IF EXISTS $TABELA_DISCIPLINA")
        db.execSQL("DROP TABLE IF EXISTS $TABELA_NIVEL")
        onCreate(db)
    }

    /**
     * Grava (ou substitui) os 3 blocos do mapa calculado para (salaId, trimestre).
     * Chamada automática, sempre que MapasOnlineScreen recalcula o mapa da turma.
     */
    fun salvar(
        salaId: String,
        escolaId: String,
        trimestre: Int,
        turmaNome: String,
        classe: ClasseData,
        disciplinas: List<DisciplinaResultado>,
        nivelCumprimento: NivelCumprimento
    ) {
        val agora = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            // 1. Aproveitamento pedagógico
            val valoresTurma = ContentValues().apply {
                put(COL_SALA_ID, salaId)
                put(COL_ESCOLA_ID, escolaId)
                put(COL_TRIMESTRE, trimestre)
                put(COL_NOME, classe.nome)
                put(COL_MAT_M, classe.matM); put(COL_MAT_HM, classe.matHM)
                put(COL_ENT_M, classe.entM); put(COL_ENT_HM, classe.entHM)
                put(COL_TOTAL_M, classe.totalM); put(COL_TOTAL_HM, classe.totalHM)
                put(COL_DES_M, classe.desM); put(COL_DES_HM, classe.desHM)
                put(COL_TRANS_M, classe.transM); put(COL_TRANS_HM, classe.transHM)
                put(COL_FALECIDOS_M, classe.falecidosM); put(COL_FALECIDOS_HM, classe.falecidosHM)
                put(COL_TOTAL_SAIDAS_M, classe.totalSaidasM); put(COL_TOTAL_SAIDAS_HM, classe.totalSaidasHM)
                put(COL_AVAL_M, classe.avalM); put(COL_AVAL_HM, classe.avalHM)
                put(COL_POS_M, classe.posM); put(COL_POS_HM, classe.posHM)
                put(COL_ATUALIZADO_EM, agora)
            }
            db.insertWithOnConflict(TABELA_TURMA, null, valoresTurma, SQLiteDatabase.CONFLICT_REPLACE)

            // 2. Resultado de avaliação — substitui todas as disciplinas desta sala/trimestre
            db.delete(TABELA_DISCIPLINA, "$COL_SALA_ID = ? AND $COL_TRIMESTRE = ?", arrayOf(salaId, trimestre.toString()))
            disciplinas.forEach { disc ->
                val valores = ContentValues().apply {
                    put(COL_SALA_ID, salaId)
                    put(COL_ESCOLA_ID, escolaId)
                    put(COL_TRIMESTRE, trimestre)
                    put(COL_NOME, turmaNome)
                    put(COL_DISCIPLINA, disc.nome)
                    put(COL_D_AVAL_M, disc.avalM); put(COL_D_AVAL_HM, disc.avalHM)
                    put(COL_D_POS_M, disc.posM); put(COL_D_POS_HM, disc.posHM)
                    put(COL_ATUALIZADO_EM, agora)
                }
                db.insertWithOnConflict(TABELA_DISCIPLINA, null, valores, SQLiteDatabase.CONFLICT_REPLACE)
            }

            // 3. Nível de cumprimento — substitui todas as células desta sala/trimestre
            db.delete(TABELA_NIVEL, "$COL_SALA_ID = ? AND $COL_TRIMESTRE = ?", arrayOf(salaId, trimestre.toString()))
            nivelCumprimento.linhas.forEach { linha ->
                linha.porClasse.forEachIndexed { classeIndex, apAd ->
                    val valores = ContentValues().apply {
                        put(COL_SALA_ID, salaId)
                        put(COL_ESCOLA_ID, escolaId)
                        put(COL_TRIMESTRE, trimestre)
                        put(COL_NOME, turmaNome)
                        put(COL_DISCIPLINA, linha.disciplina)
                        put(COL_CLASSE_INDEX, classeIndex)
                        put(COL_AP, apAd.ap); put(COL_AD, apAd.ad)
                        put(COL_ATUALIZADO_EM, agora)
                    }
                    db.insertWithOnConflict(TABELA_NIVEL, null, valores, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Lê o aproveitamento pedagógico de TODAS as salas já sincronizadas desta escola. */
    fun buscarAproveitamentoPorEscola(escolaId: String, trimestre: Int): List<ClasseData> {
        val resultado = mutableListOf<ClasseData>()
        readableDatabase.query(
            TABELA_TURMA, null,
            "$COL_ESCOLA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(escolaId, trimestre.toString()),
            null, null, "$COL_NOME ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) resultado.add(cursor.toClasseData())
        }
        return resultado
    }

    /**
     * Lê o resultado de avaliação de TODAS as salas desta escola, já agrupado por
     * turma: uma [TurmaDisciplinas] por sala, com a lista de [DisciplinaResultado]
     * daquela sala (mesmo nome de disciplina repete entre turmas — a UI decide como
     * juntar em colunas comuns).
     */
    fun buscarDisciplinasPorEscola(escolaId: String, trimestre: Int): List<TurmaDisciplinas> {
        val porSala = LinkedHashMap<String, TurmaDisciplinas>()
        readableDatabase.query(
            TABELA_DISCIPLINA, null,
            "$COL_ESCOLA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(escolaId, trimestre.toString()),
            null, null, "$COL_NOME ASC, $COL_DISCIPLINA ASC"
        ).use { cursor ->
            val idxSala = cursor.getColumnIndexOrThrow(COL_SALA_ID)
            val idxNome = cursor.getColumnIndexOrThrow(COL_NOME)
            while (cursor.moveToNext()) {
                val salaId = cursor.getString(idxSala)
                val turmaNome = cursor.getString(idxNome)
                val disciplina = DisciplinaResultado(
                    nome = cursor.getString(cursor.getColumnIndexOrThrow(COL_DISCIPLINA)),
                    avalM = cursor.getInt(cursor.getColumnIndexOrThrow(COL_D_AVAL_M)),
                    avalHM = cursor.getInt(cursor.getColumnIndexOrThrow(COL_D_AVAL_HM)),
                    posM = cursor.getInt(cursor.getColumnIndexOrThrow(COL_D_POS_M)),
                    posHM = cursor.getInt(cursor.getColumnIndexOrThrow(COL_D_POS_HM))
                )
                val turma = porSala.getOrPut(salaId) { TurmaDisciplinas(salaId, turmaNome, mutableListOf()) }
                turma.disciplinas.add(disciplina)
            }
        }
        return porSala.values.toList()
    }

    /**
     * Lê o nível de cumprimento de TODAS as salas desta escola, já agrupado por
     * turma: uma [TurmaNivelCumprimento] por sala.
     */
    fun buscarNivelCumprimentoPorEscola(escolaId: String, trimestre: Int): List<TurmaNivelCumprimento> {
        // salaId -> disciplina -> porClasse (6 posições)
        val porSala = LinkedHashMap<String, Pair<String, LinkedHashMap<String, MutableList<ApAd>>>>()
        readableDatabase.query(
            TABELA_NIVEL, null,
            "$COL_ESCOLA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(escolaId, trimestre.toString()),
            null, null, "$COL_NOME ASC, $COL_DISCIPLINA ASC, $COL_CLASSE_INDEX ASC"
        ).use { cursor ->
            val idxSala = cursor.getColumnIndexOrThrow(COL_SALA_ID)
            val idxNome = cursor.getColumnIndexOrThrow(COL_NOME)
            val idxDisciplina = cursor.getColumnIndexOrThrow(COL_DISCIPLINA)
            val idxClasse = cursor.getColumnIndexOrThrow(COL_CLASSE_INDEX)
            val idxAp = cursor.getColumnIndexOrThrow(COL_AP)
            val idxAd = cursor.getColumnIndexOrThrow(COL_AD)
            while (cursor.moveToNext()) {
                val salaId = cursor.getString(idxSala)
                val turmaNome = cursor.getString(idxNome)
                val disciplina = cursor.getString(idxDisciplina)
                val classeIndex = cursor.getInt(idxClasse)
                val ap = cursor.getInt(idxAp)
                val ad = cursor.getInt(idxAd)

                val (_, discMap) = porSala.getOrPut(salaId) { turmaNome to LinkedHashMap() }
                val porClasse = discMap.getOrPut(disciplina) { MutableList(12) { ApAd() } }
                if (classeIndex in 0..11) porClasse[classeIndex] = ApAd(ap, ad)
            }
        }
        return porSala.map { (salaId, par) ->
            val (turmaNome, discMap) = par
            val linhas = discMap.map { (disciplina, porClasse) -> LinhaNivelCumprimento(disciplina, porClasse) }
                .toMutableList()
            TurmaNivelCumprimento(salaId, turmaNome, NivelCumprimento(linhas))
        }
    }

    private fun Cursor.toClasseData(): ClasseData = ClasseData(
        nome = getString(getColumnIndexOrThrow(COL_NOME)),
        matM = getInt(getColumnIndexOrThrow(COL_MAT_M)), matHM = getInt(getColumnIndexOrThrow(COL_MAT_HM)),
        entM = getInt(getColumnIndexOrThrow(COL_ENT_M)), entHM = getInt(getColumnIndexOrThrow(COL_ENT_HM)),
        totalM = getInt(getColumnIndexOrThrow(COL_TOTAL_M)), totalHM = getInt(getColumnIndexOrThrow(COL_TOTAL_HM)),
        desM = getInt(getColumnIndexOrThrow(COL_DES_M)), desHM = getInt(getColumnIndexOrThrow(COL_DES_HM)),
        transM = getInt(getColumnIndexOrThrow(COL_TRANS_M)), transHM = getInt(getColumnIndexOrThrow(COL_TRANS_HM)),
        falecidosM = getInt(getColumnIndexOrThrow(COL_FALECIDOS_M)), falecidosHM = getInt(getColumnIndexOrThrow(COL_FALECIDOS_HM)),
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

/** Disciplinas de UMA turma, para agrupamento no mapa da escola. */
data class TurmaDisciplinas(
    val salaId: String,
    val turmaNome: String,
    val disciplinas: MutableList<DisciplinaResultado>
)

/** Nível de cumprimento de UMA turma, para agrupamento no mapa da escola. */
data class TurmaNivelCumprimento(
    val salaId: String,
    val turmaNome: String,
    val nivelCumprimento: NivelCumprimento
)

/**
 * Ponto de acesso usado pela UI — mesmo formato dos outros repositórios locais do app
 * (ex.: NivelCumprimentoRepository), escondendo o SQLiteOpenHelper.
 */
object MapaEscolaRepository {

    /** Chamada automática toda vez que MapasOnlineScreen recalcula o mapa de uma sala. */
    fun salvar(
        context: Context,
        salaId: String,
        escolaId: String,
        trimestre: Int,
        turmaNome: String,
        classe: ClasseData,
        disciplinas: List<DisciplinaResultado>,
        nivelCumprimento: NivelCumprimento
    ) {
        MapaEscolaDbHelper.getInstance(context)
            .salvar(salaId, escolaId, trimestre, turmaNome, classe, disciplinas, nivelCumprimento)
    }

    /** 100% local — nunca toca o Firestore. Uma linha por turma já sincronizada neste aparelho. */
    fun buscarAproveitamentoPorEscola(context: Context, escolaId: String, trimestre: Int): List<ClasseData> =
        MapaEscolaDbHelper.getInstance(context).buscarAproveitamentoPorEscola(escolaId, trimestre)

    fun buscarDisciplinasPorEscola(context: Context, escolaId: String, trimestre: Int): List<TurmaDisciplinas> =
        MapaEscolaDbHelper.getInstance(context).buscarDisciplinasPorEscola(escolaId, trimestre)

    fun buscarNivelCumprimentoPorEscola(context: Context, escolaId: String, trimestre: Int): List<TurmaNivelCumprimento> =
        MapaEscolaDbHelper.getInstance(context).buscarNivelCumprimentoPorEscola(escolaId, trimestre)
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
    val falecidosM = sumOf { it.falecidosM }; val falecidosHM = sumOf { it.falecidosHM }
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
        falecidosM = falecidosM, falecidosHM = falecidosHM,
        totalSaidasM = totalSaidasM, totalSaidasHM = totalSaidasHM,
        avalM = avalM, avalHM = avalHM,
        posM = posM, posHM = posHM,
        percRelM = perc(avalM, matM), percRelHM = perc(avalHM, matHM),
        percFimM = perc(posM, avalM), percFimHM = perc(posHM, avalHM)
    )
}
