package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.picasso.Picasso
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID

class EditTeacherProfileActivity : BaseActivity() {

    private lateinit var imgProfile: ShapeableImageView
    private lateinit var edtName: TextInputEditText
    private lateinit var edtSpecialty: TextInputEditText
    private lateinit var edtAbout: TextInputEditText
    private lateinit var edtSchoolName: TextInputEditText
    private lateinit var btnSave: MaterialButton
    private lateinit var btnCancel: MaterialButton

    // Botões individuais dos cards
    private lateinit var btnSaveName: MaterialButton
    private lateinit var btnSaveSpecialty: MaterialButton
    private lateinit var btnSaveSchool: MaterialButton
    private lateinit var btnSaveAbout: MaterialButton
    private lateinit var btnModifyAvatar: MaterialButton

    private var selectedImageUri: Uri? = null
    private var currentPhotoUrl: String? = null
    private var userId: String? = null

    private val firestore = FirebaseFirestore.getInstance()
    private val httpClient = OkHttpClient()
    private lateinit var escolaHelper: EscolaHelper

    private val SUPABASE_URL = "https://yvvoipsiadraymcwbslo.supabase.co"
    private val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Inl2dm9pcHNpYWRyYXltY3dic2xvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Mzk4NzEwMzQsImV4cCI6MjA1NTQ0NzAzNH0.n4O6YslgsnjcQDC6YQkU_rz-7Ndt9DdgqzsB_Me0r4c"
    private val SUPABASE_BUCKET = "avatares"

    private val MAX_IMAGE_DIMENSION = 1024
    private val COMPRESSION_QUALITY = 85

    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                selectedImageUri = uri
                loadImageIntoView(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_teacher_profile)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        escolaHelper = EscolaHelper(this)
        initViews()
        loadCurrentData()
        setupClickListeners()
    }

    private fun initViews() {
        imgProfile       = findViewById(R.id.img_profile)
        edtName          = findViewById(R.id.edt_name)
        edtSpecialty     = findViewById(R.id.edt_specialty)
        edtAbout         = findViewById(R.id.edt_about)
        edtSchoolName    = findViewById(R.id.edt_school_name)
        btnSave          = findViewById(R.id.btn_save)
        btnCancel        = findViewById(R.id.btn_cancel)
        btnSaveName      = findViewById(R.id.btn_save_name)
        btnSaveSpecialty = findViewById(R.id.btn_save_specialty)
        btnSaveSchool    = findViewById(R.id.btn_save_school)
        btnSaveAbout     = findViewById(R.id.btn_save_about)
        btnModifyAvatar  = findViewById(R.id.img_profil)
    }

    // ================= OFFLINE-FIRST =================
    private fun loadCurrentData() {
        userId = intent.getStringExtra("user_id")

        if (userId.isNullOrEmpty()) {
            Toast.makeText(this, getString(R.string.erro_id_do_usuario_nao_encontrado), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // 1. Carrega do cache local imediatamente
        val nomeEscolaLocal = escolaHelper.getNomeEscola() ?: ""
        edtSchoolName.setText(nomeEscolaLocal)

        val prefs = getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        edtName.setText(prefs.getString("name", ""))
        edtSpecialty.setText(prefs.getString("specialty", ""))
        edtAbout.setText(prefs.getString("about", ""))
        currentPhotoUrl = prefs.getString("photoUrl", "")

        if (!currentPhotoUrl.isNullOrEmpty()) {
            Picasso.get()
                .load(currentPhotoUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .into(imgProfile)
        } else {
            imgProfile.setImageResource(R.drawable.ic_person)
        }

        // 2. Atualiza do Firestore em segundo plano
        firestore.collection("users").document(userId!!)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val name       = document.getString("name")       ?: ""
                    val specialty  = document.getString("specialty")  ?: ""
                    val about      = document.getString("about")      ?: ""
                    val nomeEscola = document.getString("nomeEscola") ?: ""
                    currentPhotoUrl = document.getString("photoUrl") ?: ""

                    edtName.setText(name)
                    edtSpecialty.setText(specialty)
                    edtAbout.setText(about)
                    edtSchoolName.setText(nomeEscola)

                    escolaHelper.salvarNomeEscola(nomeEscola)
                    prefs.edit()
                        .putString("name",      name)
                        .putString("specialty", specialty)
                        .putString("about",     about)
                        .putString("photoUrl",  currentPhotoUrl)
                        .apply()

                    if (!currentPhotoUrl.isNullOrEmpty()) {
                        Picasso.get()
                            .load(currentPhotoUrl)
                            .placeholder(R.drawable.ic_person)
                            .error(R.drawable.ic_person)
                            .into(imgProfile)
                    }
                }
            }
            .addOnFailureListener {
                // Sem internet — dados do cache já estão na UI
            }
    }

    private fun setupClickListeners() {
        // Abrir galeria ao tocar na foto ou no botão Modificar
        imgProfile.setOnClickListener { openGallery() }
        btnModifyAvatar.setOnClickListener { openGallery() }

        // Botões individuais de cada card
        btnSaveName.setOnClickListener {
            saveField(
                field = "name",
                value = edtName.text.toString().trim(),
                emptyMsg = "O nome não pode estar vazio",
                button = btnSaveName
            )
        }

        btnSaveSpecialty.setOnClickListener {
            saveField(
                field = "specialty",
                value = edtSpecialty.text.toString().trim(),
                emptyMsg = "A especialidade não pode estar vazia",
                button = btnSaveSpecialty
            )
        }

        btnSaveSchool.setOnClickListener {
            val schoolName = edtSchoolName.text.toString().trim()
            saveField(
                field = "nomeEscola",
                value = schoolName,
                emptyMsg = "O nome da escola não pode estar vazio",
                button = btnSaveSchool,
                onSuccess = { escolaHelper.salvarNomeEscola(schoolName) }
            )
        }

        btnSaveAbout.setOnClickListener {
            saveField(
                field = "about",
                value = edtAbout.text.toString().trim(),
                emptyMsg = "O campo sobre você não pode estar vazio",
                button = btnSaveAbout
            )
        }

        // Botão principal — salva tudo de uma vez
        btnSave.setOnClickListener { saveProfile() }

        btnCancel.setOnClickListener { finish() }

        findViewById<ImageView>(R.id.btn_back)?.setOnClickListener { finish() }
    }

    // ================= Salva um campo individual =================
    private fun saveField(
        field: String,
        value: String,
        emptyMsg: String,
        button: MaterialButton,
        onSuccess: (() -> Unit)? = null
    ) {
        if (value.isEmpty()) {
            Toast.makeText(this, emptyMsg, Toast.LENGTH_SHORT).show()
            return
        }

        if (userId.isNullOrEmpty()) return

        button.isEnabled = false
        button.text = "Salvando..."

        // Atualiza cache local imediatamente
        val prefs = getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        prefs.edit().putString(field, value).apply()
        onSuccess?.invoke()

        firestore.collection("users").document(userId!!)
            .update(field, value)
            .addOnSuccessListener {
                button.isEnabled = true
                button.text = "Salvar →"
                Toast.makeText(this, getString(R.string.salvo), Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                button.isEnabled = true
                button.text = "Salvar →"
                Toast.makeText(this, "Salvo localmente. Erro ao sincronizar: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // ================= Salva tudo (botão principal) =================
    private fun saveProfile() {
        val name       = edtName.text.toString().trim()
        val specialty  = edtSpecialty.text.toString().trim()
        val about      = edtAbout.text.toString().trim()
        val schoolName = edtSchoolName.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, getString(R.string.o_nome_nao_pode_estar_vazio), Toast.LENGTH_SHORT).show()
            return
        }

        btnSave.isEnabled = false
        btnSave.text = "Salvando..."

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val photoUrl = if (selectedImageUri != null) {
                    uploadImageToSupabase(selectedImageUri!!)
                } else {
                    currentPhotoUrl
                }

                // Salva cache local antes de sincronizar
                val prefs = getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                prefs.edit()
                    .putString("name",      name)
                    .putString("specialty", specialty)
                    .putString("about",     about)
                    .putString("photoUrl",  photoUrl ?: "")
                    .apply()
                escolaHelper.salvarNomeEscola(schoolName)

                updateUserInFirestore(name, specialty, about, schoolName, photoUrl)

            } catch (e: Exception) {
                Toast.makeText(
                    this@EditTeacherProfileActivity,
                    "Erro ao processar: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                btnSave.isEnabled = true
                btnSave.text = "Salvar"
            }
        }
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        imagePickerLauncher.launch(intent)
    }

    private fun loadImageIntoView(uri: Uri) {
        Picasso.get()
            .load(uri)
            .placeholder(R.drawable.ic_person)
            .error(R.drawable.ic_person_add)
            .resize(500, 500)
            .centerCrop()
            .into(imgProfile)
    }

    private suspend fun compressImage(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        try {
            val inputStream: InputStream = contentResolver.openInputStream(uri)
                ?: throw Exception("Não foi possível abrir a imagem")

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(inputStream, null, options)
            inputStream.close()

            val scaleFactor = calculateInSampleSize(options, MAX_IMAGE_DIMENSION, MAX_IMAGE_DIMENSION)

            val inputStream2: InputStream = contentResolver.openInputStream(uri)
                ?: throw Exception("Não foi possível abrir a imagem")

            val decodedOptions = BitmapFactory.Options().apply {
                inSampleSize = scaleFactor
                inPreferredConfig = Bitmap.Config.RGB_565
            }

            var bitmap = BitmapFactory.decodeStream(inputStream2, null, decodedOptions)
                ?: throw Exception("Falha ao decodificar a imagem")
            inputStream2.close()

            bitmap = rotateImageIfRequired(bitmap, uri)
            bitmap = resizeBitmap(bitmap, MAX_IMAGE_DIMENSION)

            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESSION_QUALITY, outputStream)
            bitmap.recycle()

            outputStream.toByteArray()
        } catch (e: Exception) {
            throw Exception("Erro ao processar imagem: ${e.message}")
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val height = options.outHeight
        val width  = options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth  = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun resizeBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        val width  = bitmap.width
        val height = bitmap.height
        if (width <= maxSize && height <= maxSize) return bitmap

        val scaleFactor = if (width > height) maxSize.toFloat() / width else maxSize.toFloat() / height
        val newWidth  = (width  * scaleFactor).toInt()
        val newHeight = (height * scaleFactor).toInt()
        val resized = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        if (resized != bitmap) bitmap.recycle()
        return resized
    }

    private fun rotateImageIfRequired(bitmap: Bitmap, uri: Uri): Bitmap {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return bitmap
            val exif = ExifInterface(inputStream)
            inputStream.close()

            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90  -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                else -> return bitmap
            }

            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) bitmap.recycle()
            rotated
        } catch (e: Exception) {
            bitmap
        }
    }

    private suspend fun uploadImageToSupabase(uri: Uri): String = withContext(Dispatchers.IO) {
        val compressedBytes = compressImage(uri)
        val fileName = "teachers/${userId}_${UUID.randomUUID()}.jpg"
        val url      = "$SUPABASE_URL/storage/v1/object/$SUPABASE_BUCKET/$fileName"

        val requestBody = compressedBytes.toRequestBody("image/jpeg".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .addHeader("Authorization", "Bearer $SUPABASE_KEY")
            .addHeader("apikey", SUPABASE_KEY)
            .addHeader("Content-Type", "image/jpeg")
            .build()

        val response = httpClient.newCall(request).execute()
        if (!response.isSuccessful) throw IOException("Falha no upload: ${response.code}")

        "$SUPABASE_URL/storage/v1/object/public/$SUPABASE_BUCKET/$fileName"
    }

    private suspend fun updateUserInFirestore(
        name: String,
        specialty: String,
        about: String,
        schoolName: String,
        photoUrl: String?
    ) = withContext(Dispatchers.IO) {
        val updates = hashMapOf<String, Any>(
            "name"       to name,
            "specialty"  to specialty,
            "about"      to about,
            "nomeEscola" to schoolName
        )
        if (!photoUrl.isNullOrEmpty()) updates["photoUrl"] = photoUrl

        firestore.collection("users").document(userId!!)
            .update(updates)
            .addOnSuccessListener {
                runOnUiThread {
                    Toast.makeText(this@EditTeacherProfileActivity, getString(R.string.perfil_atualizado), Toast.LENGTH_SHORT).show()

                    val nomeEscola = escolaHelper.getNomeEscola() ?: ""
                    val resultIntent = Intent().apply {
                        putExtra("updated_name",        name)
                        putExtra("updated_specialty",   specialty)
                        putExtra("updated_about",       about)
                        putExtra("updated_photo",       photoUrl)
                        putExtra("updated_nome_escola", nomeEscola)
                    }
                    setResult(Activity.RESULT_OK, resultIntent)
                    finish()
                }
            }
            .addOnFailureListener { e ->
                runOnUiThread {
                    Toast.makeText(
                        this@EditTeacherProfileActivity,
                        "Dados salvos localmente. Erro ao sincronizar: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    btnSave.isEnabled = true
                    btnSave.text = "Salvar"
                }
            }
    }

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
}