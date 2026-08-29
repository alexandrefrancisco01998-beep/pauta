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
 * bilhetinhos) — não são cores/ícones simbólicos, é o preview verdadeiro.
 *
 * Estratégia (recomendada para este caso, evita I/O repetido e trabalho
 * na UI thread):
 * 1. O PDF de amostra é gerado uma única vez em `context.cacheDir` (não no
 *    Uri escolhido pelo utilizador — é só para preview).
 * 2. A 1ª página desse PDF é rasterizada com `android.graphics.pdf.PdfRenderer`
 *    (API nativa do Android, sem dependências extra) para um Bitmap pequeno
 *    (tamanho de card, não a resolução total da página).
 * 3. O Bitmap resultante é salvo como PNG em `cacheDir/pauta_thumbs/`,
 *    chaveado por turma + tipo + estilo. Chamadas seguintes reaproveitam
 *    esse PNG sem regerar o PDF.
 * 4. Tudo corre em `Dispatchers.IO`; nunca bloqueia a thread de composição.
 * 5. Um semáforo limita a 3 o número de PDFs de amostra gerados ao mesmo
 *    tempo (ver [MAX_GERACOES_SIMULTANEAS]) — evita sobrecarregar a primeira
 *    abertura da tela, quando até 14 cards pedem thumbnail de uma vez.
 *
 * Se a turma não tiver alunos (os geradores de PDF verificam isso e não
 * escrevem nada), devolve `null` — a UI deve mostrar um placeholder.
 *
 * Regra do limiar de 25 alunos:
 * - Antes de a turma atingir 25 alunos, nenhum PDF de amostra é gerado —
 *   devolve `null` (placeholder) sem custo de I/O.
 * - Assim que a turma atinge (ou já tinha, na primeira chamada) 25+ alunos,
 *   o thumbnail é gerado UMA ÚNICA VEZ e "fixado": um arquivo `.lock` marca
 *   isso no cache. Depois de fixado, o thumbnail nunca mais é regenerado
 *   nem reavaliado — mesmo que o número de alunos volte a mudar — e chamadas
 *   seguintes só leem o PNG do cache, sem sequer consultar [contarAlunos].
 */
object PautaThumbnailGenerator {

    private const val LARGURA_THUMB_PX = 220
    private const val ALTURA_THUMB_PX = 300

    /** Turma precisa de pelo menos este número de alunos para gerar (e fixar) o thumbnail. */
    private const val MINIMO_ALUNOS_PARA_THUMBNAIL = 25

    // Limita quantos PDFs de amostra são gerados ao mesmo tempo: a primeira
    // abertura da tela dispara até 14 cards de uma vez (5 pautas + 9
    // bilhetinhos), e cada geração já faz sync + leitura de alunos/notas —
    // gerar tudo em paralelo pesaria bastante numa turma grande. As chamadas
    // extras ficam em fila e entram assim que uma vaga libera; o cache em
    // disco garante que isso só acontece uma vez por turma.
    private const val MAX_GERACOES_SIMULTANEAS = 3
    private val semaforo = Semaphore(MAX_GERACOES_SIMULTANEAS)

    private fun pastaCache(context: Context): File =
        File(context.cacheDir, "pauta_thumbs").apply { mkdirs() }

    /** Marca que o thumbnail de [chave] já foi gerado e fixado definitivamente. */
    private fun arquivoLock(context: Context, chave: String): File =
        File(pastaCache(context), "$chave.lock")

    /**
     * Devolve o Bitmap em cache para [chave], se existir, ainda for válido e
     * já tiver sido fixado (ver regra do limiar de 25 alunos). [chave] deve
     * identificar turma + tipo de pauta/bilhetinho (ex: "12_A4",
     * "12_bilhetinho_E1").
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
     * Gera (se ainda não existir em cache) o thumbnail de uma pauta/bilhetinho,
     * a partir de um PDF de amostra escrito por [escreverPdfDeAmostra].
     *
     * [escreverPdfDeAmostra] deve chamar o `gerarNoUri`/equivalente do gerador
     * correspondente (A4PdfGenerator, BilhetinhoPdfGenerator, etc.) apontando
     * para o Uri de um arquivo temporário — é a mesma lógica de exportação já
     * usada no botão de download, só que o destino é o cache, não o SAF.
     *
     * [contarAlunos] só é chamado enquanto o thumbnail ainda não estiver
     * fixado (ver regra do limiar de 25 alunos na doc da classe) — depois de
     * fixado, nem é invocado.
     *
     * Retorna `null` se: a turma ainda não tem os 25 alunos exigidos, o PDF
     * não foi gerado (turma sem alunos/disciplinas), ou a renderização
     * falhar — em qualquer um desses casos a UI mostra o placeholder.
     */
    suspend fun gerarSeNecessario(
        context: Context,
        chave: String,
        contarAlunos: suspend () -> Int,
        escreverPdfDeAmostra: suspend (destino: Uri) -> Unit
    ): Bitmap? = withContext(Dispatchers.IO) {
        val pngCache = File(pastaCache(context), "$chave.png")
        val lock = arquivoLock(context, chave)

        // Já fixado: só lê o PNG do cache, não reavalia mais nada.
        if (lock.exists() && pngCache.exists() && pngCache.length() > 0L) {
            return@withContext runCatching {
                android.graphics.BitmapFactory.decodeFile(pngCache.absolutePath)
            }.getOrNull()
        }

        // Ainda não fixado: só vale a pena gerar se a turma já tiver o
        // mínimo de alunos exigido — evita trabalho (e fixação prematura)
        // para turmas pequenas.
        val numeroAlunos = contarAlunos()
        if (numeroAlunos < MINIMO_ALUNOS_PARA_THUMBNAIL) {
            return@withContext null
        }

        // Só o trabalho pesado (gerar PDF + rasterizar) passa pelo semáforo —
        // leituras já em cache (acima) não esperam fila.
        semaforo.withPermit {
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
        // Outra chamada pode ter fixado o cache enquanto esperávamos na fila.
        if (lock.exists() && pngCache.exists() && pngCache.length() > 0L) {
            return runCatching {
                android.graphics.BitmapFactory.decodeFile(pngCache.absolutePath)
            }.getOrNull()
        }

        val pdfTemp = File(pastaCache(context), "$chave.pdf")
        runCatching {
            // Uri local via FileProvider — o próprio gerador escreve nele
            // como se fosse o destino escolhido pelo utilizador no SAF.
            val authority = "${context.packageName}.fileprovider"
            val uriTemp = FileProvider.getUriForFile(context, authority, pdfTemp)
            escreverPdfDeAmostra(uriTemp)
        }.onFailure {
            pdfTemp.delete()
            return null
        }

        if (!pdfTemp.exists() || pdfTemp.length() == 0L) {
            // Gerador não escreveu nada — normalmente por falta de alunos/disciplinas.
            pdfTemp.delete()
            return null
        }

        val bitmap = runCatching { rasterizarPrimeiraPagina(pdfTemp) }.getOrNull()
        pdfTemp.delete() // já extraímos a imagem; não precisamos guardar o PDF de amostra

        if (bitmap != null) {
            runCatching {
                pngCache.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
            }.onSuccess {
                // Fixa definitivamente: chamadas seguintes não regeram mais,
                // mesmo que o número de alunos volte a mudar depois.
                runCatching { lock.createNewFile() }
            }
        }
        return bitmap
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
                    // Fundo branco — páginas de PDF costumam ter fundo transparente
                    // antes da renderização, o que ficaria preto sem isto.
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
     * Limpa todas as thumbnails em cache de uma turma, incluindo o `.lock`
     * de fixação — ou seja, "desfixa" e permite gerar de novo (sujeito à
     * regra dos 25 alunos) caso alguém precise forçar uma atualização
     * manual. Não é chamada automaticamente pela regra do limiar; hoje não
     * há nenhuma chamada a esta função no projeto.
     */
    suspend fun invalidarTurma(context: Context, turmaId: Long) = withContext(Dispatchers.IO) {
        val prefixo = "${turmaId}_"
        pastaCache(context).listFiles()?.forEach { f ->
            if (f.name.startsWith(prefixo)) f.delete()
        }
    }
}
