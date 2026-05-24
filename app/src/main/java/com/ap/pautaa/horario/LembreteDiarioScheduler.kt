package com.ap.pautaa.horario

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.ap.pautaa.HorarioHelper
import java.util.Calendar

object LembreteDiarioScheduler {

    private const val TAG = "LembreteScheduler"

    private fun slotCode(turmaId: Long): Int = (turmaId and 0xFFFF_FFFFL).toInt()

    data class PontoAlarme(
        val timeMillis: Long,
        val mensagem:   String,
        val linha:      Int,
        val tipo:       Int
    )

    fun agendar(context: Context, turmaId: Long) {
        if (!LembretePrefs.isActivo(context, turmaId)) {
            Log.d(TAG, "turma $turmaId não está activa")
            return
        }
        val proximo = proximoAlarme(context, turmaId)
        if (proximo == null) {
            Log.d(TAG, "turma $turmaId — sem mais alarmes hoje")
            return
        }
        Log.d(TAG, "turma $turmaId — próximo: ${proximo.mensagem} às ${msParaHora(proximo.timeMillis)}")
        agendarPendingIntent(context, turmaId, proximo)
    }

    fun cancelar(context: Context, turmaId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent       = Intent(context, AulaReceiver::class.java)
        val pending      = PendingIntent.getBroadcast(
            context, slotCode(turmaId), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
        Log.d(TAG, "turma $turmaId — alarme cancelado")
    }

    fun proximoAlarme(context: Context, turmaId: Long): PontoAlarme? {
        val diaInterno = diaInternoHoje()
        if (diaInterno == -1) {
            Log.d(TAG, "Domingo — sem aulas")
            return null
        }

        val db    = HorarioHelper(context)
        val todos = db.getHorario(turmaId)

        Log.d(TAG, "BD devolveu ${todos.size} registos para turma $turmaId, diaInterno=$diaInterno")

        // agora real — sem margem artificial
        // A margem é aplicada apenas no AlarmManager (o sistema pode atrasar até ~1min)
        // Aqui usamos agora - 90s para absorver atrasos sem ambiguidade entre alarmes
        val agora      = System.currentTimeMillis()
        val agoraComMargem = agora - 90_000L

        val candidatos = mutableListOf<PontoAlarme>()

        val linhasComHora = todos.filter {
            it.dia == 0 && horaValida(it.horaEntrada)
        }

        Log.d(TAG, "Linhas com hora válida: ${linhasComHora.size}")

        for (h in linhasComHora) {
            val disciplina = todos
                .find { it.linha == h.linha && it.dia == diaInterno }
                ?.disciplina?.trim()?.takeIf { it.isNotBlank() }

            if (disciplina == null) {
                Log.d(TAG, "linha ${h.linha} — sem disciplina hoje, salta")
                continue
            }

            //  Entrada 
            val tsEntrada = horaParaMillis(h.horaEntrada)
            Log.d(TAG, "linha ${h.linha} [$disciplina] entrada=${h.horaEntrada} ($tsEntrada > $agoraComMargem = ${tsEntrada > agoraComMargem})")
            if (tsEntrada > agoraComMargem) {
                candidatos += PontoAlarme(
                    timeMillis = tsEntrada,
                    mensagem   = " $disciplina — hora de entrada",
                    linha      = h.linha,
                    tipo       = TIPO_ENTRADA
                )
            }

            //  Saída 
            val horaSaida = listOf(
                h.horaSaida,
                todos.find { it.linha == h.linha && it.dia == diaInterno }?.horaSaida
            ).firstOrNull { horaValida(it) }

            Log.d(TAG, "linha ${h.linha} [$disciplina] saída=$horaSaida")

            if (horaSaida != null) {
                val tsSaida = horaParaMillis(horaSaida)
                Log.d(TAG, "linha ${h.linha} [$disciplina] tsSaida=$tsSaida > $agoraComMargem = ${tsSaida > agoraComMargem}")
                if (tsSaida > agoraComMargem) {
                    candidatos += PontoAlarme(
                        timeMillis = tsSaida,
                        mensagem   = " $disciplina — hora de saída",
                        linha      = h.linha,
                        tipo       = TIPO_SAIDA
                    )
                }
            }
        }

        // Remove candidatos que já passaram no tempo real (sem margem)
        // Mantém só os que ainda não passaram OU passaram há menos de 90s
        // O minByOrNull dá sempre o mais próximo — se já passou mas está dentro da margem
        // significa que foi este alarme que acabou de disparar → escolhe o próximo a ele
        val escolhido = candidatos
            .sortedBy { it.timeMillis }
            .firstOrNull { it.timeMillis > agora } // próximo que ainda não passou
            ?: candidatos.minByOrNull { it.timeMillis } // fallback: o mais recente dentro da margem

        Log.d(TAG, "Candidatos: ${candidatos.size} — escolhido: ${escolhido?.mensagem}")
        return escolhido
    }

    private fun agendarPendingIntent(context: Context, turmaId: Long, ponto: PontoAlarme) {
        // Se o alarme já passou (dentro da margem), agenda para agora + 1s
        val ts = if (ponto.timeMillis < System.currentTimeMillis())
            System.currentTimeMillis() + 1_000L
        else
            ponto.timeMillis

        val intent = Intent(context, AulaReceiver::class.java).apply {
            putExtra("TURMA_ID",     turmaId)
            putExtra("MENSAGEM",     ponto.mensagem)
            putExtra("REQUEST_CODE", slotCode(turmaId))
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, slotCode(turmaId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()
        ) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ts, pendingIntent)
            return
        }
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ts, pendingIntent)
    }

    private fun horaValida(hora: String?): Boolean =
        !hora.isNullOrBlank() && hora.trim() != "00:00"

    private fun horaParaMillis(hora: String?): Long {
        if (hora == null) return 0L
        val partes = hora.trim().split(":").map { it.trim().toIntOrNull() ?: 0 }
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, partes.getOrElse(0) { 0 })
            set(Calendar.MINUTE,      partes.getOrElse(1) { 0 })
            set(Calendar.SECOND,      0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun msParaHora(ms: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    fun diaInternoHoje(): Int = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY    -> 1
        Calendar.TUESDAY   -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY  -> 4
        Calendar.FRIDAY    -> 5
        Calendar.SATURDAY  -> 6
        else               -> -1
    }

    const val TIPO_ENTRADA = 1
    const val TIPO_SAIDA   = 2
}
