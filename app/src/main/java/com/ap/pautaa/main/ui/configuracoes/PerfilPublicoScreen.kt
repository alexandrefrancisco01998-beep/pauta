package com.ap.pautaa.main.ui.configuracoes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID

private const val SUPABASE_URL = "https://yvvoipsiadraymcwbslo.supabase.co"
private const val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Inl2dm9pcHNpYWRyYXltY3dic2xvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Mzk4NzEwMzQsImV4cCI6MjA1NTQ0NzAzNH0.n4O6YslgsnjcQDC6YQkU_rz-7Ndt9DdgqzsB_Me0r4c"
private const val SUPABASE_BUCKET = "avatares"
private const val MAX_DIM = 1024
private const val QUALITY = 85

private val httpClient = OkHttpClient()

/**
 * Ecrã: Perfil Público — substitui PerfilPublicoFragment.kt.
 * Ordem: avatar → nome completo → nome de utilizador.
 * Foto: seletor de imagens do sistema (Photo Picker) → compressão →
 * upload Supabase → Firestore. Mesma lógica de compressão/upload do
 * fragment original, sem depender de Fragment.
 *
 * Usa Coil (AsyncImage) para mostrar o avatar — o Picasso do fragment
 * original não tem integração oficial com Compose. Precisa da
 * dependência "io.coil-kt:coil-compose" no módulo, ex.:
 *   implementation("io.coil-kt:coil-compose:2.6.0")
 */
@Composable
fun PerfilPublicoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nomeCompleto by remember { mutableStateOf(carregarCampoDoCache(context, "name")) }
    var nomeUtilizador by remember { mutableStateOf(carregarCampoDoCache(context, "username")) }
    var photoUrl by remember { mutableStateOf(carregarCampoDoCache(context, "photoUrl")) }
    var erroNome by remember { mutableStateOf<String?>(null) }
    var erroUsername by remember { mutableStateOf<String?>(null) }
    var salvandoNome by remember { mutableStateOf(false) }
    var salvandoUsername by remember { mutableStateOf(false) }
    var enviandoFoto by remember { mutableStateOf(false) }

    val obrigatorio = stringResource(R.string.campo_obrigatorio)
    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)
    val fotoAtualizada = stringResource(R.string.foto_atualizada)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroPrefixoFmt = stringResource(R.string.erro_prefixo)

    LaunchedEffect(Unit) {
        carregarPerfilDoFirestore { doc ->
            nomeCompleto = doc.getString("name") ?: nomeCompleto
            nomeUtilizador = doc.getString("username") ?: nomeUtilizador
            photoUrl = doc.getString("photoUrl") ?: photoUrl
        }
    }

    val galeriaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            enviandoFoto = true
            scope.launch {
                try {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid
                        ?: throw IllegalStateException(usuarioNaoAutenticado)
                    val novaUrl = withContext(Dispatchers.IO) { supabaseUpload(context, uri, uid) }
                    FirebaseFirestore.getInstance().collection("users").document(uid)
                        .update("photoUrl", novaUrl)
                        .addOnSuccessListener {
                            context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                                .edit().putString("photoUrl", novaUrl).apply()
                            photoUrl = novaUrl
                            enviandoFoto = false
                            Toast.makeText(context, fotoAtualizada, Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener { e ->
                            enviandoFoto = false
                            Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show()
                        }
                } catch (e: Exception) {
                    enviandoFoto = false
                    Toast.makeText(context, erroPrefixoFmt.format(e.message), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable(enabled = !enviandoFoto) {
                        galeriaLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (photoUrl.isNotEmpty()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                }
                if (enviandoFoto) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
        }

        EditableFieldCard(
            label = stringResource(R.string.nome_completo),
            value = nomeCompleto,
            onValueChange = { nomeCompleto = it; erroNome = null },
            isSaving = salvandoNome,
            errorText = erroNome,
            onSave = {
                val v = nomeCompleto.trim()
                if (v.isEmpty()) {
                    erroNome = obrigatorio
                } else {
                    salvandoNome = true
                    guardarCampoPerfil(context, "name", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoNome = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )

        EditableFieldCard(
            label = stringResource(R.string.nome_utilizador),
            value = nomeUtilizador,
            onValueChange = { nomeUtilizador = it; erroUsername = null },
            isSaving = salvandoUsername,
            errorText = erroUsername,
            onSave = {
                val v = nomeUtilizador.trim()
                if (v.isEmpty()) {
                    erroUsername = obrigatorio
                } else {
                    salvandoUsername = true
                    guardarCampoPerfil(context, "username", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoUsername = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

// ── Compressão + upload (mesma lógica do fragment original, sem requireContext()) ──

private suspend fun supabaseUpload(context: Context, uri: Uri, uid: String): String = withContext(Dispatchers.IO) {
    val bytes = compressImage(context, uri)
    val fileName = "teachers/${uid}_${UUID.randomUUID()}.jpg"
    val request = Request.Builder()
        .url("$SUPABASE_URL/storage/v1/object/$SUPABASE_BUCKET/$fileName")
        .post(bytes.toRequestBody("image/jpeg".toMediaType()))
        .addHeader("Authorization", "Bearer $SUPABASE_KEY")
        .addHeader("apikey", SUPABASE_KEY)
        .addHeader("Content-Type", "image/jpeg")
        .build()
    val response = httpClient.newCall(request).execute()
    if (!response.isSuccessful) throw IOException("Upload falhou: ${response.code}")
    "$SUPABASE_URL/storage/v1/object/public/$SUPABASE_BUCKET/$fileName"
}

private fun compressImage(context: Context, uri: Uri): ByteArray {
    val cr = context.contentResolver
    val opts1 = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts1) }

    val opts2 = BitmapFactory.Options().apply {
        inSampleSize = sampleSize(opts1)
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts2) }
        ?: throw Exception("Falha ao decodificar imagem")

    bmp = rotateIfNeeded(context, bmp, uri)
    bmp = resize(bmp)

    return ByteArrayOutputStream().also {
        bmp.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)
        bmp.recycle()
    }.toByteArray()
}

private fun sampleSize(opts: BitmapFactory.Options): Int {
    var n = 1
    val h = opts.outHeight
    val w = opts.outWidth
    if (h > MAX_DIM || w > MAX_DIM) {
        while ((h / 2 / n) >= MAX_DIM && (w / 2 / n) >= MAX_DIM) n *= 2
    }
    return n
}

private fun resize(bmp: Bitmap): Bitmap {
    val w = bmp.width
    val h = bmp.height
    if (w <= MAX_DIM && h <= MAX_DIM) return bmp
    val s = if (w > h) MAX_DIM.toFloat() / w else MAX_DIM.toFloat() / h
    val r = Bitmap.createScaledBitmap(bmp, (w * s).toInt(), (h * s).toInt(), true)
    if (r != bmp) bmp.recycle()
    return r
}

private fun rotateIfNeeded(context: Context, bmp: Bitmap, uri: Uri): Bitmap {
    return try {
        val exif = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) } ?: return bmp
        val m = Matrix()
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            else -> return bmp
        }
        val r = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (r != bmp) bmp.recycle()
        r
    } catch (e: Exception) {
        bmp
    }
}
