package com.ap.pautaa.main.ui.pauta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Gera thumbnails (Bitmap) para os cards do grid de Pauta.
 */
object PautaThumbnailGenerator {

    private const val LARGURA_THUMB_PX = 220
    private const val ALTURA_THUMB_PX = 300

    // Ajustado para 0 para permitir que qualquer turma gere e utilize o cache permanentemente
    private const val MINIMO_ALUNOS_PARA_THUMBNAIL = 0

    private const val MAX_GERACOES_SIMULTANEAS = 3
    private val semaforo = Semaphore(MAX_GERACOES_SIMULTANEAS)

    private fun pastaCache(context: Context): File =
        File(context.cacheDir, "pauta_thumbs").apply { mkdirs() }

    private fun arquivoLock(context: Context, chave: String): File =
        File(pastaCache(context), "$chave.lock")

    suspend fun obterOuNulo(context: Context, chave: String): Bitmap? = withContext(Dispatchers.IO) {
        val arquivo = File(pastaCache(context), "$chave.png")
        if (!arquivoLock(context, chave).exists() || !arquivo.exists() || arquivo.length() == 0L) {
            return@withContext null
        }
        runCatching {
            android.graphics.BitmapFactory.decodeFile(arquivo.absolutePath)
        }.getOrNull()
    }

    suspend fun gerarSeNecessario(
        context: Context,
        chave: String,
        contarAlunos: suspend () -> Int,
        escreverPdfDeAmostra: suspend (destino: Uri) -> Unit
    ): Bitmap? = withContext(Dispatchers.IO) {
        val pngCache = File(pastaCache(context), "$chave.png")
        val lock = arquivoLock(context, chave)

        if (lock.exists() && pngCache.exists() && pngCache.length() > 0L) {
            return@withContext runCatching {
                android.graphics.BitmapFactory.decodeFile(pngCache.absolutePath)
            }.getOrNull()
        }

        semaforo.withPermit {
            if (lock.exists() && pngCache.exists() && pngCache.length() > 0L) {
                return@withPermit runCatching {
                    android.graphics.BitmapFactory.decodeFile(pngCache.absolutePath)
                }.getOrNull()
            }

            val numeroAlunos = contarAlunos()
            if (numeroAlunos < MINIMO_ALUNOS_PARA_THUMBNAIL) {
                return@withPermit null
            }

            gerarEEscreverCache(context, chave, pngCache, lock, escreverPdfDeAmostra)
        }
    }

    private suspend fun gerarEEscreverCache(
        context: Context,
        chave: String,
        pngCache: File,
        lock: File,
        escreverPdfDeAmostra: suspend (destino: Uri) -> Unit
    ): Bitmap? {
        val pdfTemp = File(pastaCache(context), "$chave.pdf")

        try {
            val authority = "${context.packageName}.fileprovider"
            val uriTemp = FileProvider.getUriForFile(context, authority, pdfTemp)
            escreverPdfDeAmostra(uriTemp)

            if (!pdfTemp.exists() || pdfTemp.length() == 0L) {
                pdfTemp.delete()
                return null
            }

            val bitmap = rasterizarPrimeiraPagina(pdfTemp)
            pdfTemp.delete()

            if (bitmap != null) {
                pngCache.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
                lock.createNewFile()
            }
            return bitmap
        } catch (e: Exception) {
            pdfTemp.delete()
            pngCache.delete()
            return null
        }
    }

    private fun rasterizarPrimeiraPagina(pdfFile: File): Bitmap? {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) return null
                renderer.openPage(0).use { page ->
                    val bitmap = Bitmap.createBitmap(
                        LARGURA_THUMB_PX,
                        ALTURA_THUMB_PX,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(Color.WHITE)
                    page.render(
                        bitmap,
                        null,
                        null,
                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                    )
                    return bitmap
                }
            }
        }
    }

    suspend fun invalidarTurma(context: Context, turmaId: Long) = withContext(Dispatchers.IO) {
        val prefixo = "${turmaId}_"
        pastaCache(context).listFiles()?.forEach { f ->
            if (f.name.startsWith(prefixo)) f.delete()
        }
    }
}