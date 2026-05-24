package com.ap.pautaa.configuracoes

import com.ap.pautaa.configuracoes.BaseFragment
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.picasso.Picasso
import kotlinx.coroutines.CoroutineScope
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

/**
 * Sub-fragment: Perfil Público
 * Ordem: avatar → nome completo → nome de utilizador
 * Foto: galeria → compressão → upload Supabase → Firestore
 */
class PerfilPublicoFragment : BaseFragment() {

    companion object {
        fun newInstance() = PerfilPublicoFragment()

        private const val SUPABASE_URL    = "https://yvvoipsiadraymcwbslo.supabase.co"
        private const val SUPABASE_KEY    = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Inl2dm9pcHNpYWRyYXltY3dic2xvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Mzk4NzEwMzQsImV4cCI6MjA1NTQ0NzAzNH0.n4O6YslgsnjcQDC6YQkU_rz-7Ndt9DdgqzsB_Me0r4c"
        private const val SUPABASE_BUCKET = "avatares"
        private const val MAX_DIM         = 1024
        private const val QUALITY         = 85
    }

    private val firestore  = FirebaseFirestore.getInstance()
    private val userId     get() = FirebaseAuth.getInstance().currentUser?.uid
    private val httpClient = OkHttpClient()

    private lateinit var imgAvatar:           ShapeableImageView
    private lateinit var btnModificar:        TextView
    private lateinit var edtNomeCompleto:     TextInputEditText
    private lateinit var edtNomeUtilizador:   TextInputEditText
    private lateinit var btnGuardarNome:      TextView
    private lateinit var btnGuardarUsername:  TextView

    private var currentPhotoUrl: String? = null

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                // Pré-visualização imediata
                Picasso.get().load(uri).placeholder(R.drawable.ic_person)
                    .resize(500, 500).centerCrop().into(imgAvatar)
                uploadFoto(uri)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_perfil_publico, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<ImageButton>(R.id.btn_sub_back).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        imgAvatar          = view.findViewById(R.id.img_avatar)
        btnModificar       = view.findViewById(R.id.btn_modificar)
        edtNomeCompleto    = view.findViewById(R.id.edt_nome_completo)
        edtNomeUtilizador  = view.findViewById(R.id.edt_nome_utilizador)
        btnGuardarNome     = view.findViewById(R.id.btn_guardar_nome)
        btnGuardarUsername = view.findViewById(R.id.btn_guardar_username)

        carregarDados()

        imgAvatar.setOnClickListener    { abrirGaleria() }
        btnModificar.setOnClickListener { abrirGaleria() }

        btnGuardarNome.setOnClickListener {
            val v = edtNomeCompleto.text.toString().trim()
            if (v.isEmpty()) { edtNomeCompleto.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("name", v, btnGuardarNome)
        }

        btnGuardarUsername.setOnClickListener {
            val v = edtNomeUtilizador.text.toString().trim()
            if (v.isEmpty()) { edtNomeUtilizador.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("username", v, btnGuardarUsername)
        }
    }

    // ── Dados ─────────────────────────────────────────────────────────────────

    private fun carregarDados() {
        val prefs = requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        edtNomeCompleto.setText(prefs.getString("name", ""))
        edtNomeUtilizador.setText(prefs.getString("username", ""))
        currentPhotoUrl = prefs.getString("photoUrl", "")
        mostrarFoto(currentPhotoUrl)

        userId?.let { uid ->
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    if (!isAdded || !doc.exists()) return@addOnSuccessListener
                    val nome     = doc.getString("name")     ?: ""
                    val username = doc.getString("username") ?: ""
                    val photo    = doc.getString("photoUrl") ?: ""
                    edtNomeCompleto.setText(nome)
                    edtNomeUtilizador.setText(username)
                    currentPhotoUrl = photo
                    mostrarFoto(photo)
                    prefs.edit()
                        .putString("name",     nome)
                        .putString("username", username)
                        .putString("photoUrl", photo)
                        .apply()
                }
        }
    }

    private fun mostrarFoto(url: String?) {
        if (!url.isNullOrEmpty()) {
            Picasso.get().load(url)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .into(imgAvatar)
        } else {
            imgAvatar.setImageResource(R.drawable.ic_person)
        }
    }

    // ── Galeria + Upload ──────────────────────────────────────────────────────

    private fun abrirGaleria() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        galleryLauncher.launch(intent)
    }

    private fun uploadFoto(uri: Uri) {
        val uid = userId ?: return
        btnModificar.isEnabled = false
        btnModificar.text = "A enviar…"

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val photoUrl = supabaseUpload(uri, uid)
                firestore.collection("users").document(uid)
                    .update("photoUrl", photoUrl)
                    .addOnSuccessListener {
                        if (!isAdded) return@addOnSuccessListener
                        requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                            .edit().putString("photoUrl", photoUrl).apply()
                        currentPhotoUrl = photoUrl
                        btnModificar.isEnabled = true
                        btnModificar.text = getString(R.string.modificar_arrow)
                        Toast.makeText(requireContext(), getString(R.string.foto_atualizada), Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        if (!isAdded) return@addOnFailureListener
                        btnModificar.isEnabled = true
                        btnModificar.text = getString(R.string.modificar_arrow)
                        Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                    }
            } catch (e: Exception) {
                if (!isAdded) return@launch
                btnModificar.isEnabled = true
                btnModificar.text = getString(R.string.modificar_arrow)
                Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ── Guardar campo ─────────────────────────────────────────────────────────

    private fun guardarCampo(campo: String, valor: String, btn: TextView) {
        val uid = userId ?: return
        btn.isEnabled = false
        firestore.collection("users").document(uid)
            .update(campo, valor)
            .addOnSuccessListener {
                if (!isAdded) return@addOnSuccessListener
                requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                    .edit().putString(campo, valor).apply()
                Toast.makeText(requireContext(), getString(R.string.guardado_com_sucesso), Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
            }
            .addOnFailureListener { e ->
                if (!isAdded) return@addOnFailureListener
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
            }
    }

    // ── Supabase ──────────────────────────────────────────────────────────────

    private suspend fun supabaseUpload(uri: Uri, uid: String): String = withContext(Dispatchers.IO) {
        val bytes    = compressImage(uri)
        val fileName = "teachers/${uid}_${UUID.randomUUID()}.jpg"
        val request  = Request.Builder()
            .url("$SUPABASE_URL/storage/v1/object/$SUPABASE_BUCKET/$fileName")
            .post(bytes.toRequestBody("image/jpeg".toMediaType()))
            .addHeader("Authorization", "Bearer $SUPABASE_KEY")
            .addHeader("apikey",        SUPABASE_KEY)
            .addHeader("Content-Type",  "image/jpeg")
            .build()
        val response = httpClient.newCall(request).execute()
        if (!response.isSuccessful) throw IOException("Upload falhou: ${response.code}")
        "$SUPABASE_URL/storage/v1/object/public/$SUPABASE_BUCKET/$fileName"
    }

    private suspend fun compressImage(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val cr = requireContext().contentResolver

        val opts1 = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts1) }

        val opts2 = BitmapFactory.Options().apply {
            inSampleSize      = sampleSize(opts1)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts2) }
            ?: throw Exception("Falha ao decodificar imagem")

        bmp = rotateIfNeeded(bmp, uri)
        bmp = resize(bmp)

        ByteArrayOutputStream().also {
            bmp.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)
            bmp.recycle()
        }.toByteArray()
    }

    private fun sampleSize(opts: BitmapFactory.Options): Int {
        var n = 1
        val h = opts.outHeight; val w = opts.outWidth
        if (h > MAX_DIM || w > MAX_DIM) {
            while ((h / 2 / n) >= MAX_DIM && (w / 2 / n) >= MAX_DIM) n *= 2
        }
        return n
    }

    private fun resize(bmp: Bitmap): Bitmap {
        val w = bmp.width; val h = bmp.height
        if (w <= MAX_DIM && h <= MAX_DIM) return bmp
        val s = if (w > h) MAX_DIM.toFloat() / w else MAX_DIM.toFloat() / h
        val r = Bitmap.createScaledBitmap(bmp, (w * s).toInt(), (h * s).toInt(), true)
        if (r != bmp) bmp.recycle()
        return r
    }

    private fun rotateIfNeeded(bmp: Bitmap, uri: Uri): Bitmap {
        return try {
            val exif = requireContext().contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                ?: return bmp
            val m = Matrix()
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90  -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                else -> return bmp
            }
            val r = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (r != bmp) bmp.recycle(); r
        } catch (e: Exception) { bmp }
    }
}
