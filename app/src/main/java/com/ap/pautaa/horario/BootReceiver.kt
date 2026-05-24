package com.ap.pautaa.horario

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Disparado pelo sistema após reboot.
 * Reagenda os alarmes para todas as turmas que tinham lembretes activos.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        // Reagenda para todas as turmas activas
        LembretePrefs.turmasActivas(context).forEach { turmaId ->
            LembreteDiarioScheduler.agendar(context, turmaId)
        }
    }
}
