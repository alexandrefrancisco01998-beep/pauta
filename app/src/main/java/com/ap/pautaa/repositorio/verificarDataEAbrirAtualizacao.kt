package com.ap.pautaa

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

fun verificarDataEAbrirAtualizacao(activity: AppCompatActivity) {
    val hoje = Calendar.getInstance()

    val dataLimite = Calendar.getInstance().apply {
        set(Calendar.YEAR, 2026) // ← ano fixo do bloqueio
        set(Calendar.MONTH, Calendar.DECEMBER)
        set(Calendar.DAY_OF_MONTH, 20)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    if (hoje.timeInMillis >= dataLimite.timeInMillis) {
        val intent = Intent(activity, UpdateActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.startActivity(intent)
        activity.finish()
    }
}

