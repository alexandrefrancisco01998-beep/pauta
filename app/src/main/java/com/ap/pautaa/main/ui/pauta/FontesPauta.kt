package com.ap.pautaa.main.ui.pauta

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import com.google.firebase.storage.FirebaseStorage
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Fonte guardada no Firebase Storage (pasta "fontes/").
 * Nao vai dentro do APK: so existe no armazenamento INTERNO da app
 * (context.filesDir/fontes), inacessivel sem root, depois de o utilizador baixar.
 */
data class FonteRemota(val nome: String, val caminhoStorage: String, val ficheiro: String)

object FontesPauta {

    val todas = listOf(
        FonteRemota("Calibri", "fontes/calibri.ttf", "calibri.ttf"),
        FonteRemota("Times New Roman", "fontes/times.ttf", "times.ttf")
    )

    const val PADRAO = "Calibri"

    private const val PREFS = "pautaa_fontes"
    private const val CHAVE = "fonte_selecionada"
    private val cache = mutableMapOf<String, FontFamily>()

    fun porNome(nome: String): FonteRemota = todas.firstOrNull { it.nome == nome } ?: todas.first()

    fun arquivo(context: Context, fonte: FonteRemota): File =
        File(File(context.filesDir, "fontes"), fonte.ficheiro)

    fun baixada(context: Context, fonte: FonteRemota): Boolean =
        arquivo(context, fonte).let { it.exists() && it.length() > 0L }

    fun selecionada(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CHAVE, PADRAO) ?: PADRAO

    fun guardarSelecionada(context: Context, nome: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CHAVE, nome).apply()
    }

    /** Para o Compose. Null se a fonte ainda nao foi baixada (usa a fonte padrao). */
    fun familia(context: Context, fonte: FonteRemota): FontFamily? {
        cache[fonte.nome]?.let { return it }
        val f = arquivo(context, fonte)
        if (!f.exists() || f.length() == 0L) return null
        return try {
            FontFamily(Typeface.createFromFile(f)).also { cache[fonte.nome] = it }
        } catch (e: Exception) {
            f.delete()
            null
        }
    }

    fun familiaPorNome(context: Context, nome: String): FontFamily? = familia(context, porNome(nome))

    /** Para gerar PDF/Word: Typeface da fonte escolhida (null = ainda nao baixada). */
    fun typefaceSelecionado(context: Context): Typeface? {
        val f = arquivo(context, porNome(selecionada(context)))
        return if (f.exists() && f.length() > 0L) {
            try { Typeface.createFromFile(f) } catch (e: Exception) { null }
        } else null
    }

    /** Baixa para filesDir/fontes. Escreve em .tmp e so depois renomeia (nunca fica ficheiro a meio). */
    suspend fun baixar(context: Context, fonte: FonteRemota): Result<File> {
        val destino = arquivo(context, fonte)
        destino.parentFile?.mkdirs()
        val tmp = File(destino.parentFile, "${destino.name}.tmp")
        return try {
            suspendCancellableCoroutine<Unit> { cont ->
                val task = FirebaseStorage.getInstance().reference.child(fonte.caminhoStorage).getFile(tmp)
                task.addOnSuccessListener { cont.resume(Unit) }
                task.addOnFailureListener { cont.resumeWithException(it) }
                cont.invokeOnCancellation { task.cancel() }
            }
            if (destino.exists()) destino.delete()
            if (!tmp.renameTo(destino)) error("Nao foi possivel guardar a fonte")
            cache.remove(fonte.nome)
            Result.success(destino)
        } catch (e: CancellationException) {
            tmp.delete()
            throw e
        } catch (e: Exception) {
            tmp.delete()
            Result.failure(e)
        }
    }
}
