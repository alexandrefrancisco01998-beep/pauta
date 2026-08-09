package com.ap.pautaa.perfil.utils

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.ap.pautaa.perfil.repositorio.ArquivoAvaliacao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ZipExporter {

    suspend fun exportarArquivosParaZip(
        context: Context,
        arquivos: List<ArquivoAvaliacao>,
        nomeZip: String
    ): Uri? = withContext(Dispatchers.IO) {
        if (arquivos.isEmpty()) return@withContext null

        val zipFile = File(context.cacheDir, "$nomeZip.zip")

        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                arquivos.forEach { arquivo ->
                    if (arquivo.documentUrl.isBlank()) return@forEach
                    try {
                        val bytes = URL(arquivo.documentUrl).readBytes()
                        val nomeArquivo = arquivo.documentName.ifBlank { "${arquivo}.pdf" }
                        zos.putNextEntry(ZipEntry(nomeArquivo))
                        zos.write(bytes)
                        zos.closeEntry()
                    } catch (e: Exception) {
                        // ignora arquivo individual que falhar, continua os restantes
                    }
                }
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                zipFile
            )
        } catch (e: Exception) {
            null
        }
    }
}
