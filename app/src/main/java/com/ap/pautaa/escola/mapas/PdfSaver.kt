package com.ap.pautaa.escola.mapas

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * O PDF já chega pronto do backend (base64). O app só grava em disco
 * e devolve um Uri partilhável — nenhuma geração de PDF acontece aqui.
 */
object PdfSaver {

    fun salvarESeUri(context: Context, pdfBase64: String, nomeArquivo: String): Uri {
        val bytes = Base64.decode(pdfBase64, Base64.DEFAULT)
        val pastaCache = File(context.cacheDir, "mapas_pdf").apply { mkdirs() }
        val arquivo = File(pastaCache, nomeArquivo)
        FileOutputStream(arquivo).use { it.write(bytes) }

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            arquivo
        )
    }
}
