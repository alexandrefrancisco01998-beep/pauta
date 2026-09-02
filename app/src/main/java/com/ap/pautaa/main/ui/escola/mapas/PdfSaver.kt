package com.ap.pautaa.escola.mapas

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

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

    fun abrirPdf(context: Context, pdfBase64: String, nomeArquivo: String) {
        runCatching {
            val uri = salvarESeUri(context, pdfBase64, nomeArquivo)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Erro ao abrir PDF: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }
}