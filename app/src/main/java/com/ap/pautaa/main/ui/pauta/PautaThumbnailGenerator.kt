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
 * Gera thumbnails (Bitmap) para os cards do grid de Pauta, renderizando a
 * 1ª página do PDF real de cada opção (A4, frequência, exames, boletim,
 * bilhetinhos) — preview verdadeiro.
 *
 * Estratégia de Cache "Generate Once, Read Forever":
 * 1. O PDF de amostra é gerado uma única vez em `context.cacheDir`.
 * 2. A 1ª página é rasterizada com `android.graphics.pdf.PdfRenderer` para um Bitmap.
 * 3. O Bitmap é guardado como PNG em `cacheDir/pauta_thumbs/` junto com um `.lock` de fixação.
 * 4. Utiliza Double-Checking com Semaphore para impedir que chamadas concorrentes
 *    regerem a mesma miniatura ao mesmo tempo.
 */
object PautaThumbnailGenerator {

    private const val LARGURA_THUMB_PX = 220
    private const val ALTURA_THUMB_PX = 300

    /** Turma precisa de pelo menos este número de alunos para gerar e fixar o thumbnail. */
    private const val MINIMO_ALUNOS_PARA_THUMBNAIL = 25

    /** Limita quantas amostras pesadas de PDF podem ser geradas simultaneamente. */
    private const val MAX_GERACOES_SIMULTANEAS = 3
    private val semaforo = Semaphore(MAX_GERACOES_SIMULTANEAS)

    private fun pastaCache(context: Context): File =
        File(context.cacheDir, "pauta_thumbs").apply { mkdirs() }

    /** Marca que o thumbnail de [chave] já foi gerado e fixado definitivamente no disco. */
    private fun arquivoLock(context: Context, chave: String): File =
        File(pastaCache(context), "$chave.lock")

    /**
     * Tenta obter o Bitmap em cache para a [chave] imediatamente, se já estiver fixado.
     */
    suspend fun obterOuNulo(context: Context, chave: String): Bitmap? = withContext(Dispatchers.IO) {
        val arquivo = File(pastaCache(context), "$chave.png")
        if (!arquivoLock(context, chave).exists() || !arquivo.exists() || arquivo.length() == 0L) {
            return@withContext null
        }
        runCatching {
            android.graphics.BitmapFactory.decodeFile(arquivo.absolutePath)
        }.getOrNull()
    }

    /**
     * Obtém o thumbnail do cache ou gera-o uma única vez caso ainda não exista.
     */
    suspend fun gerarSeNecessario(
        context: Context,
        chave: String,
        contarAlunos: suspend () -> Int,
        escreverPdfDeAmostra: suspend (destino: Uri) -> Unit
    ): Bitmap? = withContext(Dispatchers.IO) {
        val pngCache = File(pastaCache(context), "$chave.png")
        val lock = arquivoLock(context, chave)

        // 1. Verificação ultra-rápida fora do semáforo: se já está gerado e fixado, retorna imediatamente
        if (lock.exists() && pngCache.exists() && pngCache.length() > 0L) {
            return@withContext runCatching {
                android.graphics.BitmapFactory.decodeFile(pngCache.absolutePath)
            }.getOrNull()
        }

        // 2. Entra no semáforo para sincronizar threads que tentem processar a mesma chave ao mesmo tempo
        semaforo.withPermit {
            // Double-check dentro do semáforo: se outra corrotina acabou de gerar enquanto aguardávamos na fila
            if (lock.exists() && pngCache.exists() && pngCache.length() > 0L) {
                return@withPermit runCatching {
                    android.graphics.BitmapFactory.decodeFile(pngCache.absolutePath)
                }.getOrNull()
            }

            // 3. Verifica se a turma atinge o mínimo de alunos para compensar gerar o preview
            val numeroAlunos = contarAlunos()
            if (numeroAlunos < MINIMO_ALUNOS_PARA_THUMBNAIL) {
                return@withPermit null
            }

            // 4. Executa a geração do PDF e escrita no cache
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
            // Cria URI temporário local via FileProvider para o gerador escrever a amostra
            val authority = "${context.packageName}.fileprovider"
            val uriTemp = FileProvider.getUriForFile(context, authority, pdfTemp)
            escreverPdfDeAmostra(uriTemp)

            if (!pdfTemp.exists() || pdfTemp.length() == 0L) {
                pdfTemp.delete()
                return null
            }

            // Rasteriza a primeira página do PDF para Bitmap
            val bitmap = rasterizarPrimeiraPagina(pdfTemp)
            pdfTemp.delete() // Apaga o PDF temporário pois só precisamos do PNG

            if (bitmap != null) {
                // Guarda a imagem PNG no cache
                pngCache.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
                // Cria o ficheiro .lock garantindo que não será regerado futuramente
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
                    // Fundo branco obrigatório (PDFs costumam ter fundo transparente)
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

    /**
     * Limpa do disco as miniaturas em cache e os ficheiros `.lock` associados a uma turma.
     */
    suspend fun invalidarTurma(context: Context, turmaId: Long) = withContext(Dispatchers.IO) {
        val prefixo = "${turmaId}_"
        pastaCache(context).listFiles()?.forEach { f ->
            if (f.name.startsWith(prefixo)) f.delete()
        }
    }
}