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
 * Não vai dentro do APK: só existe no armazenamento INTERNO da app
 * (context.filesDir/fontes), inacessível sem root, depois de o utilizador baixar.
 */
data class FonteRemota(
    val nome: String,
    val caminhoStorage: String,
    val ficheiro: String
)

object FontesPauta {

    val todas = listOf(
        FonteRemota("Calibri", "fontes/calibri.ttf", "calibri.ttf"),
        FonteRemota("Times New Roman", "fontes/times.ttf", "times.ttf"),
        FonteRemota("Arial", "fontes/arial.ttf", "arial.ttf"),
        FonteRemota("Cambria", "fontes/cambria.ttc", "cambria.ttf"),
        FonteRemota("Verdana", "fontes/verdana.ttf", "verdana.ttf"),
        FonteRemota("Courier New", "fontes/cour.ttf", "cour.ttf")
    )

    const val PADRAO = "Times New Roman"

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

    /**
     * Retorna a FontFamily para o Compose.
     * Se o ficheiro TTF já foi baixado, utiliza o ficheiro real.
     * Caso contrário, fornece um fallback do sistema (Serif / SansSerif / Monospace).
     */
    fun familia(context: Context, fonte: FonteRemota): FontFamily {
        cache[fonte.nome]?.let { return it }
        val f = arquivo(context, fonte)
        if (f.exists() && f.length() > 0L) {
            try {
                return FontFamily(Typeface.createFromFile(f)).also { cache[fonte.nome] = it }
            } catch (_: Exception) {
                f.delete()
            }
        }
        // Fallback nativo enquanto o ficheiro não é baixado
        val fallback = when (fonte.nome) {
            "Times New Roman", "Cambria" -> FontFamily.Serif
            "Courier New" -> FontFamily.Monospace
            else -> FontFamily.SansSerif
        }
        cache[fonte.nome] = fallback
        return fallback
    }

    fun familiaPorNome(context: Context, nome: String): FontFamily = familia(context, porNome(nome))

    /** Para gerar PDF/Word: Typeface da fonte escolhida (com fallback nativo). */
    fun typefaceSelecionado(context: Context): Typeface {
        val f = arquivo(context, porNome(selecionada(context)))
        if (f.exists() && f.length() > 0L) {
            try {
                return Typeface.createFromFile(f)
            } catch (_: Exception) {}
        }
        val nome = selecionada(context)
        return when (nome) {
            "Times New Roman", "Cambria" -> Typeface.SERIF
            "Courier New" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
    }

    /** Baixa para filesDir/fontes. Escreve em .tmp e só depois renomeia. */
    suspend fun baixar(context: Context, fonte: FonteRemota): Result<File> {
        val destino = arquivo(context, fonte)
        destino.parentFile?.mkdirs()

        // 1. Tentar primeiro se existir em assets locais
        try {
            val assetPath = "fontes/${fonte.ficheiro}"
            context.assets.open(assetPath).use { input ->
                destino.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destino.exists() && destino.length() > 0L) {
                cache.remove(fonte.nome)
                return Result.success(destino)
            }
        } catch (_: Exception) {
            // Não está nos assets locais, prossegue para o Firebase
        }

        // 2. Baixar via Firebase Storage
        val tmp = File(destino.parentFile, "${destino.name}.tmp")
        return try {
            suspendCancellableCoroutine<Unit> { cont ->
                val task = FirebaseStorage.getInstance().reference.child(fonte.caminhoStorage).getFile(tmp)
                task.addOnSuccessListener { cont.resume(Unit) }
                task.addOnFailureListener { cont.resumeWithException(it) }
                cont.invokeOnCancellation { task.cancel() }
            }
            if (destino.exists()) destino.delete()
            if (!tmp.renameTo(destino)) error("Não foi possível guardar a fonte")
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
