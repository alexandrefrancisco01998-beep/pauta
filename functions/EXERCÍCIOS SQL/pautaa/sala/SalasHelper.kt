package com.ap.pautaa.sala

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ap.pautaa.main.ui.home.SalasUiState
import com.google.firebase.Timestamp
import java.util.Date

/**
 * Cache local (SQLite puro, sem Room) das salas online do usuário.
 *
 * Estratégia "local-first": o SalasOnlineViewModel lê este cache
 * imediatamente ao abrir a tela (funciona offline) e só depois tenta
 * atualizar em segundo plano com o Firestore, regravando o cache
 * quando a sincronização der certo. Assim a UI nunca fica travada
 * esperando rede e nunca "pisca" para vazio quando a internet cai.
 *
 * Guardamos apenas o resumo (SalaRef), que é tudo que a lista de
 * salas na Home precisa exibir.
 */
class SalasHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SALAS (
                $COL_SALA_ID TEXT PRIMARY KEY NOT NULL,
                $COL_NOME TEXT NOT NULL,
                $COL_CLASSE TEXT NOT NULL,
                $COL_CODIGO TEXT NOT NULL,
                $COL_COR TEXT NOT NULL,
                $COL_TIPO TEXT NOT NULL,
                $COL_ULTIMA_ATIVIDADE INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SALAS")
        onCreate(db)
    }

    /**
     * Substitui todo o cache local pelo resultado mais recente do
     * Firestore. Roda em transação para não deixar a leitura ver um
     * estado parcial (metade apagado, metade ainda não inserido).
     *
     * Chamar sempre em uma thread de I/O (Dispatchers.IO), nunca na
     * main thread.
     */
    fun salvarSalas(criador: List<SalaRef>, membro: List<SalaRef>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_SALAS, null, null)
            (criador + membro).forEach { sala ->
                db.insertWithOnConflict(
                    TABLE_SALAS,
                    null,
                    salaParaContentValues(sala),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Insere ou atualiza uma única sala no cache (ex: após criar/editar). */
    fun salvarSala(sala: SalaRef) {
        writableDatabase.insertWithOnConflict(
            TABLE_SALAS,
            null,
            salaParaContentValues(sala),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    /** Remove uma sala do cache (ex: após deletar ou sair da sala). */
    fun removerSala(salaId: String) {
        writableDatabase.delete(TABLE_SALAS, "$COL_SALA_ID = ?", arrayOf(salaId))
    }

    /** Apaga todo o cache local (ex: no logout). */
    fun limpar() {
        writableDatabase.delete(TABLE_SALAS, null, null)
    }

    /**
     * Lê o cache local e já devolve no formato que a UI usa
     * (SalasUiState.Sucesso), separando por tipo "criador"/"membro".
     */
    fun obterSalas(): SalasUiState.Sucesso {
        val criador = mutableListOf<SalaRef>()
        val membro = mutableListOf<SalaRef>()

        readableDatabase.query(
            TABLE_SALAS,
            null,
            null,
            null,
            null,
            null,
            "$COL_ULTIMA_ATIVIDADE DESC"
        ).use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow(COL_SALA_ID)
            val idxNome = cursor.getColumnIndexOrThrow(COL_NOME)
            val idxClasse = cursor.getColumnIndexOrThrow(COL_CLASSE)
            val idxCodigo = cursor.getColumnIndexOrThrow(COL_CODIGO)
            val idxCor = cursor.getColumnIndexOrThrow(COL_COR)
            val idxTipo = cursor.getColumnIndexOrThrow(COL_TIPO)
            val idxAtividade = cursor.getColumnIndexOrThrow(COL_ULTIMA_ATIVIDADE)

            while (cursor.moveToNext()) {
                val sala = SalaRef(
                    salaId = cursor.getString(idxId),
                    nome = cursor.getString(idxNome),
                    classe = cursor.getString(idxClasse),
                    codigo = cursor.getString(idxCodigo),
                    cor = cursor.getString(idxCor),
                    tipo = cursor.getString(idxTipo),
                    ultimaAtividade = Timestamp(Date(cursor.getLong(idxAtividade)))
                )
                if (sala.tipo == "criador") criador.add(sala) else membro.add(sala)
            }
        }

        return SalasUiState.Sucesso(criador = criador, membro = membro)
    }

    private fun salaParaContentValues(sala: SalaRef): ContentValues = ContentValues().apply {
        put(COL_SALA_ID, sala.salaId)
        put(COL_NOME, sala.nome)
        put(COL_CLASSE, sala.classe)
        put(COL_CODIGO, sala.codigo)
        put(COL_COR, sala.cor)
        put(COL_TIPO, sala.tipo)
        put(COL_ULTIMA_ATIVIDADE, sala.ultimaAtividade.toDate().time)
    }

    companion object {
        private const val DATABASE_NAME = "salas_cache.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_SALAS = "salas_cache"
        private const val COL_SALA_ID = "sala_id"
        private const val COL_NOME = "nome"
        private const val COL_CLASSE = "classe"
        private const val COL_CODIGO = "codigo"
        private const val COL_COR = "cor"
        private const val COL_TIPO = "tipo"
        private const val COL_ULTIMA_ATIVIDADE = "ultima_atividade"

        @Volatile
        private var instancia: SalasHelper? = null

        /** Singleton simples — evita abrir múltiplas conexões com o mesmo banco. */
        fun getInstance(context: Context): SalasHelper =
            instancia ?: synchronized(this) {
                instancia ?: SalasHelper(context.applicationContext).also { instancia = it }
            }
    }
}
