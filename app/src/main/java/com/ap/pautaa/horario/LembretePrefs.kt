package com.ap.pautaa.horario

import android.content.Context

object LembretePrefs {

    private const val PREFS_NAME = "pautaa_lembretes"

    fun isActivo(context: Context, turmaId: Long): Boolean {
        return context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("lembrete_activo_$turmaId", false)
    }

    fun setActivo(context: Context, turmaId: Long, activo: Boolean) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("lembrete_activo_$turmaId", activo)
            .apply()
    }

    fun turmasActivas(context: Context): List<Long> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.all
            .filter { (key, value) -> key.startsWith("lembrete_activo_") && value == true }
            .mapNotNull { (key, _) ->
                key.removePrefix("lembrete_activo_").toLongOrNull()
            }
    }
}
