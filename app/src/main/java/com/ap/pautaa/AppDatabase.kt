package com.ap.pautaa

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ap.pautaa.dao.DirecaoDao
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.dao.NivelDao
import com.ap.pautaa.dao.NotaDao
import com.ap.pautaa.dao.NotaPendenteDao
import com.ap.pautaa.dao.ProfessorCaracteristicasDao
import com.ap.pautaa.dao.PublicacaoDao
import com.ap.pautaa.dao.TurmaDao
import com.ap.pautaa.entity.Direcao
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.entity.Nive
import com.ap.pautaa.entity.Nota
import com.ap.pautaa.entity.NotaPendenteEntity
import com.ap.pautaa.entity.ProfessorCaracteristicasEntity
import com.ap.pautaa.entity.PublicacaoEntity
import com.ap.pautaa.entity.Turma

@Database(
    entities = [
        Turma::class,
        Disciplina::class,
        Nota::class,
        Nive::class,
        Direcao::class,
        PublicacaoEntity::class,
        NotaPendenteEntity::class,
        ProfessorCaracteristicasEntity::class
    ],
    version = 14,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun turmaDao(): TurmaDao
    abstract fun disciplinaDao(): DisciplinaDao
    abstract fun notaDao(): NotaDao
    abstract fun notaPendenteDao(): NotaPendenteDao
    abstract fun nivelDao(): NivelDao
    abstract fun publicacaoDao(): PublicacaoDao
    abstract fun direcaoDao(): DirecaoDao
    abstract fun professorCaracteristicasDao(): ProfessorCaracteristicasDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val TAG = "AppDatabase"

        // ============================================
        // FUNÇÕES AUXILIARES PARA VERIFICAÇÃO ROBUSTA
        // ============================================

        private fun columnExists(
            database: SupportSQLiteDatabase,
            tableName: String,
            columnName: String
        ): Boolean {
            val cursor = database.query("PRAGMA table_info($tableName)")
            var exists = false

            try {
                val nameIndex = cursor.getColumnIndex("name")
                if (nameIndex >= 0) {
                    while (cursor.moveToNext()) {
                        if (cursor.getString(nameIndex) == columnName) {
                            exists = true
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao verificar coluna $columnName na tabela $tableName", e)
            } finally {
                cursor.close()
            }

            return exists
        }

        private fun tableExists(database: SupportSQLiteDatabase, tableName: String): Boolean {
            val cursor = database.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='$tableName'"
            )
            val exists = cursor.count > 0
            cursor.close()
            return exists
        }

        private fun addColumnSafely(
            database: SupportSQLiteDatabase,
            tableName: String,
            columnName: String,
            columnDefinition: String
        ) {
            if (!columnExists(database, tableName, columnName)) {
                try {
                    database.execSQL("ALTER TABLE $tableName ADD COLUMN $columnName $columnDefinition")
                    Log.d(TAG, "Coluna $columnName adicionada com sucesso na tabela $tableName")
                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao adicionar coluna $columnName na tabela $tableName", e)
                    throw e
                }
            } else {
                Log.d(TAG, "Coluna $columnName já existe na tabela $tableName")
            }
        }

        private fun createTableSafely(
            database: SupportSQLiteDatabase,
            tableName: String,
            createStatement: String
        ) {
            if (!tableExists(database, tableName)) {
                try {
                    database.execSQL(createStatement)
                    Log.d(TAG, "Tabela $tableName criada com sucesso")
                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao criar tabela $tableName", e)
                    throw e
                }
            } else {
                Log.d(TAG, "Tabela $tableName já existe")
            }
        }

        private fun validateDatabaseIntegrity(database: SupportSQLiteDatabase): Boolean {
            return try {
                val cursor = database.query("PRAGMA integrity_check")
                val result = if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    "unknown"
                }
                cursor.close()

                val isValid = result == "ok"
                Log.d(TAG, "Verificação de integridade: $result")
                isValid
            } catch (e: Exception) {
                Log.e(TAG, "Erro na verificação de integridade", e)
                false
            }
        }

        // ============================================
        // MIGRAÇÕES ATUALIZADAS COM TRANSAÇÕES
        // ============================================

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 1 → 2")
                createTableSafely(
                    database, "classe_table", """
                    CREATE TABLE IF NOT EXISTS classe_table (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        nome TEXT NOT NULL,
                        matM INTEGER,
                        matF INTEGER,
                        entM INTEGER,
                        entF INTEGER,
                        desM INTEGER,
                        desF INTEGER,
                        transM INTEGER,
                        transF INTEGER,
                        outrosM INTEGER,
                        outrosF INTEGER,
                        avalM INTEGER,
                        avalF INTEGER,
                        posM INTEGER,
                        posF INTEGER,
                        percRelM REAL,
                        percRelF REAL,
                        percFimM REAL,
                        percFimF REAL
                    )
                """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 2 → 3")
                database.beginTransaction()
                try {
                    database.execSQL(
                        """
                        CREATE TABLE turmas_new (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            nome TEXT NOT NULL,
                            descricao TEXT NOT NULL,
                            classe TEXT NOT NULL,
                            diretor TEXT NOT NULL
                        )
                    """.trimIndent()
                    )

                    database.execSQL(
                        """
                        INSERT INTO turmas_new (id, nome, descricao, classe, diretor)
                        SELECT id, nome, descricao, classe, diretor 
                        FROM turmas 
                        WHERE (isDeleted = 0 OR isDeleted IS NULL)
                    """.trimIndent()
                    )

                    database.execSQL("DROP TABLE turmas")
                    database.execSQL("ALTER TABLE turmas_new RENAME TO turmas")
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 3 → 4")
                createTableSafely(
                    database, "disciplinas", """
                    CREATE TABLE IF NOT EXISTS disciplinas (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        nome TEXT NOT NULL,
                        prof TEXT NOT NULL,
                        nomecarga TEXT NOT NULL,
                        descricao TEXT NOT NULL,
                        turmaId INTEGER NOT NULL
                    )
                """.trimIndent()
                )

                createTableSafely(
                    database, "notas", """
                    CREATE TABLE IF NOT EXISTS notas (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        alunoId INTEGER NOT NULL,
                        campoIndice INTEGER NOT NULL,
                        valor TEXT NOT NULL
                    )
                """.trimIndent()
                )

                createTableSafely(
                    database, "nives", """
                    CREATE TABLE IF NOT EXISTS nives (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        nome TEXT NOT NULL,
                        matM INTEGER,
                        matF INTEGER,
                        entM INTEGER,
                        entF INTEGER,
                        desM INTEGER,
                        desF INTEGER,
                        transM INTEGER,
                        transF INTEGER,
                        outrosM INTEGER,
                        outrosF INTEGER,
                        avalM INTEGER,
                        avalF INTEGER,
                        posM INTEGER,
                        posF INTEGER,
                        percRelM REAL,
                        percRelF REAL,
                        percFimM REAL,
                        percFimF REAL
                    )
                """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 4 → 5")
                createTableSafely(
                    database, "publicacoes", """
                    CREATE TABLE IF NOT EXISTS publicacoes (
                        id TEXT NOT NULL PRIMARY KEY,
                        titulo TEXT NOT NULL,
                        descricao TEXT NOT NULL,
                        materia TEXT NOT NULL,
                        tipo TEXT NOT NULL,
                        imageUrl TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        likes INTEGER NOT NULL,
                        autorId TEXT NOT NULL,
                        duracao TEXT NOT NULL
                    )
                """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 5 → 6")
                addColumnSafely(database, "turmas", "cor", "TEXT NOT NULL DEFAULT '#2196F3'")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 6 → 7")
                createTableSafely(
                    database, "direcoes", """
                    CREATE TABLE IF NOT EXISTS direcoes (
                        id TEXT PRIMARY KEY NOT NULL,
                        nome TEXT NOT NULL,
                        descricao TEXT NOT NULL,
                        codigo TEXT NOT NULL,
                        diretor TEXT NOT NULL,
                        classe TEXT NOT NULL,
                        professorId TEXT NOT NULL,
                        dataCriacao INTEGER NOT NULL,
                        quantidadeAlunos INTEGER NOT NULL,
                        ativa INTEGER NOT NULL,
                        cor TEXT NOT NULL DEFAULT '#2196F3'
                    )
                """.trimIndent()
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 7 → 8")
                addColumnSafely(database, "direcoes", "codigo_unico", "TEXT DEFAULT NULL")
                addColumnSafely(database, "turmas", "codigo_unico", "TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 8 → 9")
                addColumnSafely(database, "direcoes", "codigo_unico", "TEXT DEFAULT NULL")
                addColumnSafely(database, "turmas", "codigo_unico", "TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 9 → 10 (verificação de integridade e reparo de esquema)")
                database.beginTransaction()
                try {
                    if (tableExists(database, "turmas")) {
                        addColumnSafely(database, "turmas", "cor", "TEXT NOT NULL DEFAULT '#2196F3'")
                        addColumnSafely(database, "turmas", "codigo_unico", "TEXT DEFAULT NULL")
                    } else {
                        database.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS turmas (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                nome TEXT NOT NULL,
                                descricao TEXT NOT NULL,
                                classe TEXT NOT NULL,
                                diretor TEXT NOT NULL,
                                cor TEXT NOT NULL DEFAULT '#2196F3',
                                codigo_unico TEXT DEFAULT NULL
                            )
                        """.trimIndent()
                        )
                    }

                    if (tableExists(database, "direcoes")) {
                        addColumnSafely(database, "direcoes", "codigo_unico", "TEXT DEFAULT NULL")
                    } else {
                        database.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS direcoes (
                                id TEXT PRIMARY KEY NOT NULL,
                                nome TEXT NOT NULL,
                                descricao TEXT NOT NULL,
                                codigo TEXT NOT NULL,
                                diretor TEXT NOT NULL,
                                classe TEXT NOT NULL,
                                professorId TEXT NOT NULL,
                                dataCriacao INTEGER NOT NULL,
                                quantidadeAlunos INTEGER NOT NULL,
                                ativa INTEGER NOT NULL,
                                cor TEXT NOT NULL DEFAULT '#2196F3',
                                codigo_unico TEXT DEFAULT NULL
                            )
                        """.trimIndent()
                        )
                    }

                    createTableSafely(
                        database, "disciplinas", """
                        CREATE TABLE IF NOT EXISTS disciplinas (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            nome TEXT NOT NULL,
                            prof TEXT NOT NULL,
                            nomecarga TEXT NOT NULL,
                            descricao TEXT NOT NULL,
                            turmaId INTEGER NOT NULL
                        )
                    """.trimIndent()
                    )

                    createTableSafely(
                        database, "notas", """
                        CREATE TABLE IF NOT EXISTS notas (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            alunoId INTEGER NOT NULL,
                            campoIndice INTEGER NOT NULL,
                            valor TEXT NOT NULL
                        )
                    """.trimIndent()
                    )

                    createTableSafely(
                        database, "nives", """
                        CREATE TABLE IF NOT EXISTS nives (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            nome TEXT NOT NULL,
                            matM INTEGER,
                            matF INTEGER,
                            entM INTEGER,
                            entF INTEGER,
                            desM INTEGER,
                            desF INTEGER,
                            transM INTEGER,
                            transF INTEGER,
                            outrosM INTEGER,
                            outrosF INTEGER,
                            avalM INTEGER,
                            avalF INTEGER,
                            posM INTEGER,
                            posF INTEGER,
                            percRelM REAL,
                            percRelF REAL,
                            percFimM REAL,
                            percFimF REAL
                        )
                    """.trimIndent()
                    )

                    createTableSafely(
                        database, "publicacoes", """
                        CREATE TABLE IF NOT EXISTS publicacoes (
                            id TEXT NOT NULL PRIMARY KEY,
                            titulo TEXT NOT NULL,
                            descricao TEXT NOT NULL,
                            materia TEXT NOT NULL,
                            tipo TEXT NOT NULL,
                            imageUrl TEXT NOT NULL,
                            timestamp INTEGER NOT NULL,
                            likes INTEGER NOT NULL,
                            autorId TEXT NOT NULL,
                            duracao TEXT NOT NULL
                        )
                    """.trimIndent()
                    )

                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 10 → 11")
                addColumnSafely(database, "disciplinas", "codigo_unico", "TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(database: SupportSQLiteDatabase) {
                Log.d(TAG, "Executando migração 11 → 12")
                createTableSafely(
                    database, "notas_pendentes", """
                    CREATE TABLE IF NOT EXISTS notas_pendentes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        alunoId INTEGER NOT NULL,
                        alunoNome TEXT NOT NULL,
                        codigoUnicoAluno TEXT,
                        disciplinaId INTEGER NOT NULL,
                        disciplinaNome TEXT NOT NULL,
                        codigoUnicoDisciplina TEXT,
                        turmaId INTEGER NOT NULL,
                        turmaNome TEXT NOT NULL,
                        codigoUnicoTurma TEXT,
                        professorNome TEXT NOT NULL,
                        campo INTEGER NOT NULL,
                        valorNovo TEXT NOT NULL,
                        criadoEm INTEGER NOT NULL,
                        tentativas INTEGER NOT NULL
                    )
                """.trimIndent()
                )
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE notas_pendentes ADD COLUMN queueKey TEXT NOT NULL DEFAULT ''"
                )
                database.execSQL(
                    "ALTER TABLE notas_pendentes ADD COLUMN operationId TEXT NOT NULL DEFAULT ''"
                )
                database.execSQL(
                    """
                    UPDATE notas_pendentes
                    SET queueKey = CAST(turmaId AS TEXT) || ':' ||
                        CAST(disciplinaId AS TEXT) || ':' ||
                        CAST(alunoId AS TEXT) || ':' || CAST(campo AS TEXT),
                        operationId = lower(hex(randomblob(16)))
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    DELETE FROM notas_pendentes
                    WHERE id NOT IN (
                        SELECT MAX(id) FROM notas_pendentes GROUP BY queueKey
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX index_notas_pendentes_queueKey ON notas_pendentes(queueKey)"
                )
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(database: SupportSQLiteDatabase) {
                createTableSafely(
                    database, "professor_caracteristicas", """
                    CREATE TABLE IF NOT EXISTS professor_caracteristicas (
                        userId TEXT NOT NULL PRIMARY KEY,
                        gestao REAL NOT NULL,
                        avaliacoes REAL NOT NULL,
                        prazos REAL NOT NULL,
                        acompanhamento REAL NOT NULL,
                        assiduidade REAL NOT NULL,
                        planificacao REAL NOT NULL,
                        documentosGeradosCount INTEGER NOT NULL,
                        pontosGamificacao INTEGER NOT NULL,
                        nivelGamificacao INTEGER NOT NULL,
                        ultimaAtualizacao INTEGER NOT NULL
                    )
                """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pauta_database"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14
                    )
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            Log.d(TAG, "Banco de dados criado pela primeira vez")
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            Log.d(TAG, "Banco de dados aberto com sucesso")
                        }
                    })
                    .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                    .fallbackToDestructiveMigration(false)
                    .build()

                INSTANCE = instance
                instance
            }
        }

        fun clearInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}