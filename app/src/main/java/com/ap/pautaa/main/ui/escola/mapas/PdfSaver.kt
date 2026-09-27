package com.ap.pautaa.escola.mapas

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.core.content.FileProvider
import com.ap.pautaa.R
import java.io.File
import java.io.FileOutputStream

object PdfSaver {

    private const val MIME_XLSX =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun salvarESeUri(context: Context, base64: String, nomeArquivo: String): Uri {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val pastaCache = File(context.cacheDir, "mapas_pdf").apply { mkdirs() }
        val arquivo = File(pastaCache, nomeArquivo)
        FileOutputStream(arquivo).use { it.write(bytes) }

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            arquivo
        )
    }

    /** Mantido por compatibilidade com quem já chamava abrirPdf() diretamente. */
    fun abrirPdf(context: Context, pdfBase64: String, nomeArquivo: String) {
        abrirArquivo(context, pdfBase64, nomeArquivo, "application/pdf")
    }

    fun abrirXlsx(context: Context, xlsxBase64: String, nomeArquivo: String) {
        abrirArquivo(context, xlsxBase64, nomeArquivo, MIME_XLSX)
    }

    private fun abrirArquivo(context: Context, base64: String, nomeArquivo: String, mimeType: String) {
        runCatching {
            val uri = salvarESeUri(context, base64, nomeArquivo)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            val msgErro = context.getString(R.string.erro_abrir_arquivo, it.message ?: "")
            Toast.makeText(context, msgErro, Toast.LENGTH_LONG).show()
        }
    }
}