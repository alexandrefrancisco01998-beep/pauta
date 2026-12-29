package com.ap.pautaa.mapas.mapas

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Um par Aulas Planificadas / Aulas Dadas para uma disciplina, numa das 12 classes
 * (índice 0 = 1ª Classe ... índice 11 = 12ª Classe). Digitado manualmente pelo professor —
 * não é calculado a partir de nenhum outro dado do app.
 */
data class ApAd(
    var ap: Int = 0,
    var ad: Int = 0
) {
    /** "% - Percentagem Positiva" (legenda do mapa oficial) = Aulas Dadas / Aulas Planificadas. */
    fun percentual(): String {
        if (ap <= 0) return "0.0"
        val valor = ad * 100.0 / ap
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
    }
}

/**
 * Uma linha da tabela "Nível de Cumprimento de programas de Ensino": uma disciplina,
 * com um ApAd para cada uma das 12 classes.
 */
data class LinhaNivelCumprimento(
    val disciplina: String,
    val porClasse: MutableList<ApAd> = MutableList(12) { ApAd() }
) {
    fun totalAp(): Int = porClasse.sumOf { it.ap }
    fun totalAd(): Int = porClasse.sumOf { it.ad }
    fun totalPercentual(): String {
        val ap = totalAp()
        if (ap <= 0) return "0.0"
        val valor = totalAd() * 100.0 / ap
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
    }
}

/**
 * Estado completo da tabela "Nível de Cumprimento de programas de Ensino" para
 * uma turma + trimestre: uma linha por disciplina cadastrada na turma.
 */
data class NivelCumprimento(
    val linhas: MutableList<LinhaNivelCumprimento> = mutableListOf()
) {
    fun totalColunaAp(classeIndex: Int): Int = linhas.sumOf { it.porClasse[classeIndex].ap }
    fun totalColunaAd(classeIndex: Int): Int = linhas.sumOf { it.porClasse[classeIndex].ad }
    fun totalColunaPercentual(classeIndex: Int): String {
        val ap = totalColunaAp(classeIndex)
        if (ap <= 0) return "0.0"
        val valor = totalColunaAd(classeIndex) * 100.0 / ap
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
    }
    fun totalGeralAp(): Int = linhas.sumOf { it.totalAp() }
    fun totalGeralAd(): Int = linhas.sumOf { it.totalAd() }
    fun totalGeralPercentual(): String {
        val ap = totalGeralAp()
        if (ap <= 0) return "0.0"
        val valor = totalGeralAd() * 100.0 / ap
        return if (valor >= 99.95) "100" else String.format("%.1f", valor)
    }
}

/**
 * Persistência do Nível de Cumprimento em SQLite puro (SQLiteOpenHelper), local ao
 * dispositivo — sem Firebase, sem sincronização entre aparelhos.
 *
 * Uma linha na tabela por (turma, trimestre, disciplina, classe): guarda AP e AD dessa
 * célula. Cada edição do professor grava só a célula alterada (INSERT OR REPLACE),
 * sem reescrever o resto da tabela.
 */
class NivelCumprimentoDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "nivel_cumprimento.db"
        private const val DB_VERSION = 1
        private const val TABELA = "nivel_cumprimento"

        private const val COL_TURMA_ID = "turma_id"
        private const val COL_TRIMESTRE = "trimestre"
        private const val COL_DISCIPLINA = "disciplina"
        private const val COL_CLASSE_INDEX = "classe_index"
        private const val COL_AP = "ap"
        private const val COL_AD = "ad"

        @Volatile
        private var instancia: NivelCumprimentoDbHelper? = null

        fun getInstance(context: Context): NivelCumprimentoDbHelper =
            instancia ?: synchronized(this) {
                instancia ?: NivelCumprimentoDbHelper(context).also { instancia = it }
            }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABELA (
                $COL_TURMA_ID INTEGER NOT NULL,
                $COL_TRIMESTRE INTEGER NOT NULL,
                $COL_DISCIPLINA TEXT NOT NULL,
                $COL_CLASSE_INDEX INTEGER NOT NULL,
                $COL_AP INTEGER NOT NULL DEFAULT 0,
                $COL_AD INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY ($COL_TURMA_ID, $COL_TRIMESTRE, $COL_DISCIPLINA, $COL_CLASSE_INDEX)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABELA")
        onCreate(db)
    }

    /**
     * Lê os dados guardados para (turmaId, trimestre), usando `nomesDisciplinas` como base
     * das linhas — assim, se uma disciplina for adicionada/removida na turma, a tabela
     * acompanha, preservando os valores já digitados para as que continuam.
     */
    fun buscar(
        turmaId: Long,
        trimestre: Int,
        nomesDisciplinas: List<String>,
        classeIndex: Int? = null
    ): NivelCumprimento {
        val salvos = mutableMapOf<Pair<String, Int>, ApAd>()

        readableDatabase.query(
            TABELA,
            arrayOf(COL_DISCIPLINA, COL_CLASSE_INDEX, COL_AP, COL_AD),
            "$COL_TURMA_ID = ? AND $COL_TRIMESTRE = ?",
            arrayOf(turmaId.toString(), trimestre.toString()),
            null, null, null
        ).use { cursor ->
            val idxDisciplina = cursor.getColumnIndexOrThrow(COL_DISCIPLINA)
            val idxClasse = cursor.getColumnIndexOrThrow(COL_CLASSE_INDEX)
            val idxAp = cursor.getColumnIndexOrThrow(COL_AP)
            val idxAd = cursor.getColumnIndexOrThrow(COL_AD)
            while (cursor.moveToNext()) {
                val nome = cursor.getString(idxDisciplina)
                val classeIndex = cursor.getInt(idxClasse)
                salvos[nome to classeIndex] = ApAd(cursor.getInt(idxAp), cursor.getInt(idxAd))
            }
        }

        val nomesComEspacos = nomesDisciplinas.toMutableList()
        val quantidadeEsperada = classeIndex
            ?.let { quantidadeDisciplinasPorClasse(it + 1) }
        if (quantidadeEsperada != null) {
            while (nomesComEspacos.size < quantidadeEsperada) {
                nomesComEspacos += "Disciplina ${nomesComEspacos.size + 1}"
            }
        }

        val linhas = nomesComEspacos.map { nome ->
            val porClasse = MutableList(12) { classeIndex ->
                salvos[nome to classeIndex] ?: ApAd()
            }
            LinhaNivelCumprimento(nome, porClasse)
        }.toMutableList()

        return NivelCumprimento(linhas)
    }

    /** Grava (ou substitui) uma única célula — chamada a cada edição do professor. */
    fun salvarCelula(turmaId: Long, trimestre: Int, disciplina: String, classeIndex: Int, ap: Int, ad: Int) {
        val valores = ContentValues().apply {
            put(COL_TURMA_ID, turmaId)
            put(COL_TRIMESTRE, trimestre)
            put(COL_DISCIPLINA, disciplina)
            put(COL_CLASSE_INDEX, classeIndex)
            put(COL_AP, ap)
            put(COL_AD, ad)
        }
        writableDatabase.insertWithOnConflict(
            TABELA, null, valores, SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}

/**
 * Ponto de acesso usado pela UI — esconde o SQLiteOpenHelper por trás de funções simples,
 * seguindo o mesmo formato de chamada dos outros repositórios do app.
 */
object NivelCumprimentoRepository {

    fun buscar(
        context: Context,
        turmaId: Long,
        trimestre: Int,
        nomesDisciplinas: List<String>,
        classeIndex: Int? = null
    ): NivelCumprimento = NivelCumprimentoDbHelper.getInstance(context)
        .buscar(turmaId, trimestre, nomesDisciplinas, classeIndex)

    /** Salva apenas a célula (disciplina, classe) que mudou — chamada a cada edição de AP/AD. */
    fun salvarCelula(
        context: Context,
        turmaId: Long,
        trimestre: Int,
        disciplina: String,
        classeIndex: Int,
        ap: Int,
        ad: Int
    ) {
        NivelCumprimentoDbHelper.getInstance(context)
            .salvarCelula(turmaId, trimestre, disciplina, classeIndex, ap, ad)
    }
}

/**
 * Extrai o índice da classe (0 = 1ª Classe ... 11 = 12ª Classe) a partir do nome da turma,
 * já que a entidade Turma não guarda esse campo separadamente.
 *
 * Procura o número de 1 a 12 seguido (com ou sem espaço) de "ª", "a" ou da palavra
 * "classe" — cobre nomes como "Turma A - 3ª Classe", "3a Classe", "Classe 3", "3ª".
 * Devolve null se não conseguir detectar, caso em que a UI deixa todas as colunas editáveis
 * em vez de travar a coluna errada.
 */
fun extrairClasseDoNomeDaTurma(nomeTurma: String): Int? {
    val numeroClasse = "(1[0-2]|[1-9])"
    val regexClasseDepoisDoNumero = Regex("$numeroClasse\\s*[ªa°]?\\s*[Cc]lasse")
    val regexClasseAntesDoNumero = Regex("[Cc]lasse\\s*$numeroClasse\\b")
    val regexNumeroOrdinalSolto = Regex("\\b$numeroClasse\\s*[ª°]")

    val match = regexClasseDepoisDoNumero.find(nomeTurma)
        ?: regexClasseAntesDoNumero.find(nomeTurma)
        ?: regexNumeroOrdinalSolto.find(nomeTurma)

    val numero = match?.groupValues?.get(1)?.toIntOrNull() ?: return null
    if (numero !in 1..12) return null
    return numero - 1
}

fun quantidadeDisciplinasPorClasse(classe: Int): Int? = mapOf(
    1 to 3,
    2 to 3,
    3 to 3,
    4 to 6,
    5 to 7,
    6 to 7,
    7 to 10,
    8 to 13,
    9 to 12,
    10 to 10,
    11 to 9,
    12 to 9
)[classe]
