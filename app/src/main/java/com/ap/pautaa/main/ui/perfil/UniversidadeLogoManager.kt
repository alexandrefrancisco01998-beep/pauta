package com.ap.pautaa.main.ui.perfil

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class UniversidadeItem(
    val id: String,
    val nome: String,
    val fileName: String? = null
) {
    val temLogo: Boolean get() = !fileName.isNullOrBlank()
    val storageUrl: String?
        get() = fileName?.let { "https://firebasestorage.googleapis.com/v0/b/mapasepauta.firebasestorage.app/o/universidades%2F${URLEncoder.encode(it, "UTF-8")}?alt=media&token=public_token_universidades" }
}

object UniversidadeLogoManager {

    val TODAS_UNIVERSIDADES = listOf(
        // Universidades com Logotipo no Storage
        UniversidadeItem("uem", "UEM - Universidade Eduardo Mondlane", "uem_recriado.webp"),
        UniversidadeItem("up_maputo", "UP - Universidade Pedagógica de Maputo", "up_maputo_sem_fundo.webp"),
        UniversidadeItem("ucm", "UCM - Universidade Católica de Moçambique", "ucm_recriado.webp"),
        UniversidadeItem("unisave", "UniSave - Universidade Save", "unsave_sem_fundo.webp"),
        UniversidadeItem("unilicungo", "UniLicungo - Universidade Licungo", "unilicungo_recriado.webp"),
        UniversidadeItem("unirovuma", "UniRovuma - Universidade Rovuma", "unirovuma_recriado.webp"),
        UniversidadeItem("unipungue", "UniPúnguè - Universidade Púnguè", "unipungue_circular.webp"),
        UniversidadeItem("unisced", "UnISCED - Universidade Aberta ISCED", "unisced_recriado.webp"),
        UniversidadeItem("ujc", "UJC - Universidade Joaquim Chissano", "ujc_recriado.webp"),
        UniversidadeItem("piaget", "UniPiaget - Universidade Piaget de Moçambique", "universidade_piaget.webp"),
        UniversidadeItem("inscig", "INSCIG - Inst. Sup. de Ciências de Gestão", "inscig_sem_fundo.webp"),
        UniversidadeItem("monitor", "ISM - Instituto Superior Monitor", "monitor.webp"),
        UniversidadeItem("umb", "UMB - Universidade Mussi Kalil", "umb_sem_fundo.webp"),

        // Outras Instituições Superiores na Pesquisa (Aguardando futuro logotipo)
        UniversidadeItem("isctem", "ISCTEM - Inst. Sup. de Ciências e Tech. de Moçambique"),
        UniversidadeItem("ustm", "USTM - Universidade São Tomás de Moçambique"),
        UniversidadeItem("isutc", "ISUTC - Inst. Sup. de Transportes e Comunicação"),
        UniversidadeItem("apolitecnica", "A Politécnica - Universidade Politécnica"),
        UniversidadeItem("isri", "ISRI - Inst. Sup. de Relações Internacionais"),
        UniversidadeItem("ismumu", "ISMUMU - Instituto Superior Mutasa"),
        UniversidadeItem("ispt", "ISPT - Instituto Superior Politécnico de Tete"),
        UniversidadeItem("ispg", "ISPG - Instituto Superior Politécnico de Gaza"),
        UniversidadeItem("ispc", "ISPC - Instituto Superior Politécnico de Manica")
    )

    fun encontrarUniversidade(nomeOuQuery: String): UniversidadeItem? {
        if (nomeOuQuery.isBlank()) return null
        val busca = normalizarTexto(nomeOuQuery)
        return TODAS_UNIVERSIDADES.firstOrNull { univ ->
            val nomeNorm = normalizarTexto(univ.nome)
            val idNorm = normalizarTexto(univ.id)
            nomeNorm == busca || nomeNorm.contains(busca) || busca.contains(nomeNorm) || busca.contains(idNorm)
        }
    }

    fun nomeAbreviado(nomeOuQuery: String): String {
        val item = encontrarUniversidade(nomeOuQuery) ?: return nomeOuQuery.trim()
        return item.nome.substringBefore(" - ").trim().ifBlank { item.id.uppercase() }
    }

    private fun normalizarTexto(texto: String): String {
        return texto.lowercase()
            .replace("universidade ", "").replace("instituto ", "").replace("superior ", "")
            .replace("de ", "").replace("da ", "").replace("do ", "")
            .replace("  ", " ").trim()
    }

    /**
     * Tenta carregar do armazenamento local do dispositivo (cacheDir/universidades/).
     * Se não existir localmente, transfere 1 vez do Firebase Storage e guarda no disco.
     * As chamadas seguintes usam SEMPRE o ficheiro local armazenado.
     */
    suspend fun obterOuTransferirLogotipoLocal(context: Context, item: UniversidadeItem): File? = withContext(Dispatchers.IO) {
        val fileName = item.fileName ?: return@withContext null
        val urlStr = item.storageUrl ?: return@withContext null
        try {
            val pastaLogos = File(context.cacheDir, "universidades")
            if (!pastaLogos.exists()) pastaLogos.mkdirs()

            val ficheiroLocal = File(pastaLogos, fileName)
            if (ficheiroLocal.exists() && ficheiroLocal.length() > 0) {
                return@withContext ficheiroLocal
            }

            // Transfere do Firebase Storage 1 vez e guarda no armazenamento local
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.connect()

            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.use { input ->
                    FileOutputStream(ficheiroLocal).use { output ->
                        input.copyTo(output)
                    }
                }
                if (ficheiroLocal.exists() && ficheiroLocal.length() > 0) {
                    return@withContext ficheiroLocal
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * Componente Composable que exibe o Logotipo da Universidade/Certificado.
 * Carrega a imagem do armazenamento local do telemóvel (ou Storage no primeiro uso).
 * Se a universidade não tiver logo cadastrado, exibe o ícone neutro 📜.
 */
@Composable
fun LogoUniversidadeImage(
    nomeOuCurso: String,
    modifier: Modifier = Modifier,
    tamanho: Dp = 44.dp
) {
    val context = LocalContext.current
    val item = remember(nomeOuCurso) { UniversidadeLogoManager.encontrarUniversidade(nomeOuCurso) }
    var localFile by remember(item) { mutableStateOf<File?>(null) }

    LaunchedEffect(item) {
        if (item?.temLogo == true) {
            localFile = UniversidadeLogoManager.obterOuTransferirLogotipoLocal(context, item)
        }
    }

    if (item?.temLogo == true) {
        val model = remember(localFile, item) {
            ImageRequest.Builder(context)
                .data(localFile ?: item.storageUrl)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .crossfade(true)
                .build()
        }

        Surface(
            modifier = modifier.size(tamanho),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = model,
                    contentDescription = item.nome,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(tamanho * 0.85f).clip(CircleShape)
                )
            }
        }
    } else {
        Imagem(emoji = "📜", tamanho = tamanho.value.toInt())
    }
}
