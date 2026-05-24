package com.ap.pautaa.sala.SQL

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "pautaa.db"
        private const val DATABASE_VERSION = 3 // Incrementar versão para migração
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Criar tabela de alunos com suporte a Firestore
        db.execSQL("""
            CREATE TABLE alunos (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nome TEXT NOT NULL,
                idade INTEGER NOT NULL,
                genero TEXT NOT NULL,
                numero INTEGER DEFAULT 0,
                temDeficiencia INTEGER DEFAULT 0,
                tipoDeficiencia TEXT,
                ehOrfao INTEGER DEFAULT 0,
                tipoOrfao TEXT,
                media REAL DEFAULT 0.0,
                notas TEXT,
                codigoUnicoAluno TEXT,
                firestoreId TEXT UNIQUE,
                salaId TEXT NOT NULL,
                disciplinaId INTEGER DEFAULT 0,
                turmaId INTEGER DEFAULT 0,
                FOREIGN KEY (salaId) REFERENCES salas(firestoreId) ON DELETE CASCADE
            )
        """)

        // Criar índices para melhor performance
        db.execSQL("CREATE INDEX idx_alunos_sala ON alunos(salaId)")
        db.execSQL("CREATE INDEX idx_alunos_firestore ON alunos(firestoreId)")
        db.execSQL("CREATE INDEX idx_alunos_nome ON alunos(nome)")

        // Criar outras tabelas necessárias
        createOtherTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        when {
            oldVersion < 2 -> {
                // Adicionar coluna firestoreId se não existir
                try {
                    db.execSQL("ALTER TABLE alunos ADD COLUMN firestoreId TEXT UNIQUE")
                    db.execSQL("CREATE INDEX idx_alunos_firestore ON alunos(firestoreId)")
                } catch (e: Exception) {
                    // Coluna já existe
                }
            }
            oldVersion < 3 -> {
                // Adicionar coluna salaId se não existir
                try {
                    db.execSQL("ALTER TABLE alunos ADD COLUMN salaId TEXT NOT NULL DEFAULT ''")
                    db.execSQL("CREATE INDEX idx_alunos_sala ON alunos(salaId)")
                } catch (e: Exception) {
                    // Coluna já existe
                }
            }
        }
    }

    private fun createOtherTables(db: SQLiteDatabase) {
        // Adicionar criação de outras tabelas necessárias aqui
        // Exemplo:

        // Tabela de salas (se necessário)
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS salas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                firestoreId TEXT UNIQUE NOT NULL,
                nome TEXT NOT NULL,
                professorId TEXT NOT NULL
            )
        """)

        // Tabela de notas detalhadas (opcional)
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS notas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                alunoId INTEGER NOT NULL,
                trimestre INTEGER NOT NULL,
                nota REAL,
                FOREIGN KEY (alunoId) REFERENCES alunos(id) ON DELETE CASCADE
            )
        """)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }
}

