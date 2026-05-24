package com.ap.pautaa.offline


import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ReEngagementDb(context: Context) :
    SQLiteOpenHelper(context, "reengagement.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE reengagement (
                uid          TEXT PRIMARY KEY,
                notif_count  INTEGER DEFAULT 0,
                notif_stopped INTEGER DEFAULT 0,
                last_open    INTEGER DEFAULT 0,
                open_log1    TEXT,
                open_log2    TEXT,
                open_log3    TEXT
            )
        """)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS reengagement")
        onCreate(db)
    }

    fun get(uid: String): ReEngagementData? {
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM reengagement WHERE uid = ?", arrayOf(uid)
        )
        return if (cursor.moveToFirst()) {
            ReEngagementData(
                uid          = uid,
                notifCount   = cursor.getInt(cursor.getColumnIndexOrThrow("notif_count")),
                notifStopped = cursor.getInt(cursor.getColumnIndexOrThrow("notif_stopped")) == 1,
                lastOpen     = cursor.getLong(cursor.getColumnIndexOrThrow("last_open")),
                openLog1     = cursor.getString(cursor.getColumnIndexOrThrow("open_log1")),
                openLog2     = cursor.getString(cursor.getColumnIndexOrThrow("open_log2")),
                openLog3     = cursor.getString(cursor.getColumnIndexOrThrow("open_log3"))
            )
        } else null
            .also { cursor.close() }
    }

    fun save(data: ReEngagementData) {
        val cv = ContentValues().apply {
            put("uid",           data.uid)
            put("notif_count",   data.notifCount)
            put("notif_stopped", if (data.notifStopped) 1 else 0)
            put("last_open",     data.lastOpen)
            put("open_log1",     data.openLog1)
            put("open_log2",     data.openLog2)
            put("open_log3",     data.openLog3)
        }
        writableDatabase.insertWithOnConflict(
            "reengagement", null, cv, SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}

data class ReEngagementData(
    val uid: String,
    val notifCount: Int = 0,
    val notifStopped: Boolean = false,
    val lastOpen: Long = 0L,
    val openLog1: String? = null,
    val openLog2: String? = null,
    val openLog3: String? = null
)
