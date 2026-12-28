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

data class InstituicaoItem(
    val id: String,
    val nome: String,
    val fileName: String? = null
) {
    val temLogo: Boolean get() = !fileName.isNullOrBlank()
    val storageUrl: String?
        get() = fileName?.let { "https://firebasestorage.googleapis.com/v0/b/mapasepauta.firebasestorage.app/o/ifp_logos%2F${URLEncoder.encode(it, "UTF-8")}?alt=media&token=public_token_ifp_logos" }
}

object InstituicaoLogoManager {

    val TODAS_INSTITUICOES = listOf(
        // IFPs com Logotipo no Storage
        InstituicaoItem("ifp_manga", "IFP de Manga (Beira)", "ifp_manga.webp"),
        InstituicaoItem("ifp_matola", "IFP da Matola", "ifp_matola.webp"),
        InstituicaoItem("ifp_monapo", "IFP de Monapo", "ifp_monapo.webp"),
        InstituicaoItem("ifp_chitima", "IFP de Chitima", "ifp_chitima.webp"),
        InstituicaoItem("ifp_marrere", "IFP de Marrere", "ifp_marrere.webp"),
        InstituicaoItem("ifp_chicuque", "IFP de Chicuque", "ifp_chicuque.webp"),
        InstituicaoItem("ifp_munhuana", "IFP de Munhuana", "ifp_munhuana.webp"),
        InstituicaoItem("ifp_namaacha", "IFP de Namaacha", "ifp_namaacha.webp"),
        InstituicaoItem("ifp_chongoene", "IFP de Chongoene", "ifp_chongoene.webp"),
        InstituicaoItem("ifp_nicoadala", "IFP de Nicoadala", "ifp_nicoadala.webp"),
        InstituicaoItem("ifp_quelimane", "IFP de Quelimane", "ifp_quelimane.webp"),
        InstituicaoItem("ifp_vilankulo", "IFP de Vilankulo", "ifp_vilankulo.webp"),
        InstituicaoItem("ifp_morrumbala", "IFP de Morrumbala", "ifp_morrumbala.webp"),
        InstituicaoItem("ifp_cabo_delgado", "IFP de Cabo Delgado", "ifp_cabo_delgado.webp"),
        InstituicaoItem("ifp_chibututuine", "IFP de Chibututuine", "ifp_chibututuine.webp"),
        InstituicaoItem("ifp_inhaminga", "IFP de Inhaminga", "ifp_inhaminga_v1.webp"),
        InstituicaoItem("ifp_chibata_vanduzi", "IFP Chibata (Vanduzi)", "ifp_chibata_vanduzi.webp"),
        InstituicaoItem("ifp_pemba", "IFP Alberto Joaquim Chipande (Pemba)", "ifp_alberto_joaquim_chipande_pemba.webp"),
        InstituicaoItem("ifp_xai_xai", "IFP Eduardo Chivambo Mondlane (Xai-Xai)", "ifp_eduardo_chivambo_mondlane_xai_xai.webp"),

        // EPFs / ADPP com Logotipo no Storage
        InstituicaoItem("epf_gaza", "EPF ADPP Gaza", "epf_adpp_gaza.webp"),
        InstituicaoItem("epf_tete", "EPF ADPP Tete", "epf_adpp_tete.webp"),
        InstituicaoItem("epf_macuse", "EPF ADPP Macuse", "epf_adpp_macuse.webp"),
        InstituicaoItem("epf_maputo", "EPF ADPP Maputo", "epf_adpp_maputo.webp"),
        InstituicaoItem("epf_nacala", "EPF ADPP Nacala", "epf_adpp_nacala.webp"),
        InstituicaoItem("epf_niassa", "EPF ADPP Niassa", "epf_adpp_niassa.webp"),
        InstituicaoItem("epf_chimoio", "EPF ADPP Chimoio", "epf_adpp_chimoio.webp"),
        InstituicaoItem("epf_nametil", "EPF ADPP Nametil", "epf_adpp_nametil.webp"),
        InstituicaoItem("epf_inhambane", "EPF ADPP Inhambane", "epf_adpp_inhambane.webp"),
        InstituicaoItem("epf_nhamatanda", "EPF ADPP Nhamatanda", "epf_adpp_nhamatanda.webp"),
        InstituicaoItem("epf_cabo_delgado", "EPF ADPP Cabo Delgado", "epf_adpp_cabo_delgado.webp"),

        // IFPs na Lista de Pesquisa (Aguardando futuro logotipo)
        InstituicaoItem("ifp_ribaue", "IFP de Ribaué"),
        InstituicaoItem("ifp_gondola", "IFP de Gondola"),
        InstituicaoItem("ifp_cuamba", "IFP de Cuamba"),
        InstituicaoItem("ifp_lichinga", "IFP de Lichinga"),
        InstituicaoItem("ifp_massinga", "IFP de Massinga"),
        InstituicaoItem("ifp_homoine", "IFP de Homoíne"),
        InstituicaoItem("ifp_chokwe", "IFP de Chókwè"),
        InstituicaoItem("ifp_dondo", "IFP de Dondo"),
        InstituicaoItem("ifp_gurue", "IFP de Gurué"),
        InstituicaoItem("ifp_alto_molocue", "IFP de Alto Molócuè"),
        InstituicaoItem("ifp_angoche", "IFP de Angoche"),
        InstituicaoItem("ifp_montepuez", "IFP de Montepuez"),
        InstituicaoItem("ifp_angonia", "IFP de Angónia")
    )

    fun encontrarInstituicao(nomeOuQuery: String): InstituicaoItem? {
        if (nomeOuQuery.isBlank()) return null
        val busca = normalizarTexto(nomeOuQuery)
        return TODAS_INSTITUICOES.firstOrNull { inst ->
            val nomeNorm = normalizarTexto(inst.nome)
            nomeNorm == busca || nomeNorm.contains(busca) || busca.contains(nomeNorm)
        }
    }

    private fun normalizarTexto(texto: String): String {
        return texto.lowercase()
            .replace("de ", "").replace("da ", "").replace("do ", "")
            .replace("  ", " ").trim()
    }

    /**
     * Tenta carregar do armazenamento local do dispositivo (cacheDir/ifp_logos/).
     * Se não existir localmente, transfere 1 vez do Firebase Storage e guarda no disco.
     * As chamadas seguintes usam SEMPRE o ficheiro local armazenado.
     */
    suspend fun obterOuTransferirLogotipoLocal(context: Context, item: InstituicaoItem): File? = withContext(Dispatchers.IO) {
        val fileName = item.fileName ?: return@withContext null
        val urlStr = item.storageUrl ?: return@withContext null
        try {
            val pastaLogos = File(context.cacheDir, "ifp_logos")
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
 * Componente Composable que exibe o Logotipo do IFP/EPF.
 * Carrega a imagem do armazenamento local do telemóvel (ou Storage no primeiro uso).
 * Se a instituição não tiver logo cadastrado, exibe um ícone neutro.
 */
@Composable
fun LogoInstituicaoImage(
    instituicaoNome: String,
    modifier: Modifier = Modifier,
    tamanho: Dp = 44.dp
) {
    val context = LocalContext.current
    val item = remember(instituicaoNome) { InstituicaoLogoManager.encontrarInstituicao(instituicaoNome) }
    var localFile by remember(item) { mutableStateOf<File?>(null) }

    LaunchedEffect(item) {
        if (item?.temLogo == true) {
            localFile = InstituicaoLogoManager.obterOuTransferirLogotipoLocal(context, item)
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
        Imagem(emoji = "🎓", tamanho = tamanho.value.toInt())
    }
}
