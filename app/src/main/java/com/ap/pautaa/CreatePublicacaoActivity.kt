package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class CreatePublicacaoActivity : BaseActivity() {

    private lateinit var imagePreview: ImageView
    private lateinit var placeholderPreview: LinearLayout
    private lateinit var btnAddDocument: TextView
    private lateinit var documentContainer: LinearLayout
    private lateinit var etTitulo: EditText
    private lateinit var etDescricao: EditText
    private lateinit var spinnerMateria: Spinner
    private lateinit var spinnerTipo: Spinner
    private lateinit var btnPublicar: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvUserName: TextView
    private lateinit var tvImageStatus: TextView

    private var generatedImageFile: File? = null
    private var selectedDocumentUri: Uri? = null
    private var selectedDocumentName: String? = null
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    // Firebase Auth
    private lateinit var auth: FirebaseAuth
    private var currentUserId: String? = null

    // Firestore (APENAS para buscar o nome do usuário)
    private val firestore = FirebaseFirestore.getInstance()

    // Configurações Supabase
    private val SUPABASE_URL = "https://yvvoipsiadraymcwbslo.supabase.co"
    private val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Inl2dm9pcHNpYWRyYXltY3dic2xvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Mzk4NzEwMzQsImV4cCI6MjA1NTQ0NzAzNH0.n4O6YslgsnjcQDC6YQkU_rz-7Ndt9DdgqzsB_Me0r4c"
    private val SUPABASE_BUCKET = "avatares"

    private val database = FirebaseDatabase.getInstance()
    private val publicacoesRef = database.getReference("publicacoes")
    private val userPublicacoesRef = database.getReference("userPublicacoes")

    // Launcher para selecionar documento
    private val documentPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedDocumentUri = it
            selectedDocumentName = getFileName(it)
            displaySelectedDocument()

            // Gera imagem da primeira página do PDF automaticamente
            if (isPdfFile(selectedDocumentName)) {
                generatePdfPreview(it)
            } else {
                Toast.makeText(this, getString(R.string.apenas_arquivos_pdf_sao_suportados_para_gerar_prev), Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        // Inicializa Firebase Auth
        auth = FirebaseAuth.getInstance()

        // Verifica se o usuário está logado
        if (!checkUserAuthentication()) {
            return
        }

        setContentView(R.layout.activity_create_publicacao)

        initializeViews()
        setupSpinners()
        setupClickListeners()

        // Carrega o nome de forma assíncrona APENAS para exibir no XML
        loadUserNameAsync()
    }

    private fun checkUserAuthentication(): Boolean {
        val currentUser = auth.currentUser

        if (currentUser == null) {
            val intent = Intent(this, Pergunta::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return false
        }

        currentUserId = currentUser.uid
        return true
    }

    private fun initializeViews() {
        imagePreview = findViewById(R.id.imagePreview)
        placeholderPreview = findViewById(R.id.placeholderPreview)
        btnAddDocument = findViewById(R.id.btnAddDocument)
        documentContainer = findViewById(R.id.documentContainer)
        etTitulo = findViewById(R.id.etTitulo)
        etDescricao = findViewById(R.id.etDescricao)
        spinnerMateria = findViewById(R.id.spinnerMateria)
        spinnerTipo = findViewById(R.id.spinnerTipo)
        btnPublicar = findViewById(R.id.btnPublicar)
        progressBar = findViewById(R.id.progressBar)
        tvUserName = findViewById(R.id.tvUserName)
        tvImageStatus = findViewById(R.id.tvImageStatus)

        // Esconde os botões de editar/remover imagem (não são mais necessários)
        findViewById<ImageView>(R.id.btnEditImage)?.visibility = View.GONE
        findViewById<ImageView>(R.id.btnRemoveImage)?.visibility = View.GONE
    }

    private fun loadUserNameAsync() {
        scope.launch {
            try {
                currentUserId?.let { userId ->
                    val userName = withContext(Dispatchers.IO) {
                        val document = firestore.collection("users")
                            .document(userId)
                            .get()
                            .await()

                        document.getString("name") ?: "Usuário"
                    }

                    tvUserName.text = userName
                }
            } catch (e: Exception) {
                tvUserName.text = "Usuário"
            }
        }
    }

    private fun setupSpinners() {
        val materias = arrayOf(
            "Selecione a matéria",
            "Ciência",
            "Letra",
            "Documento",
        )
        val materiaAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, materias)
        materiaAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerMateria.adapter = materiaAdapter

        val tipos = arrayOf(
            "Selecione o tipo",
            "Documentos",
            "Dosificacao",
            "Livro"
        )
        val tipoAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, tipos)
        tipoAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerTipo.adapter = tipoAdapter
    }

    private fun setupClickListeners() {
        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        btnAddDocument.setOnClickListener {
            documentPickerLauncher.launch("application/pdf")
        }

        btnPublicar.setOnClickListener {
            validateAndPublish()
        }
    }

    private fun isPdfFile(fileName: String?): Boolean {
        return fileName?.lowercase()?.endsWith(".pdf") == true
    }

    /**
     * Gera uma imagem da primeira página do PDF
     */
    private fun generatePdfPreview(uri: Uri) {
        scope.launch {
            try {
                tvImageStatus.text = "Gerando preview do PDF..."
                tvImageStatus.visibility = View.VISIBLE

                val bitmap = withContext(Dispatchers.IO) {
                    extractFirstPageFromPdf(uri)
                }

                if (bitmap != null) {
                    // Salva o bitmap em um arquivo temporário
                    generatedImageFile = saveBitmapToFile(bitmap)

                    // Exibe a imagem e esconde o placeholder
                    imagePreview.setImageBitmap(bitmap)
                    imagePreview.visibility = View.VISIBLE
                    placeholderPreview.visibility = View.GONE

                    tvImageStatus.text = " Preview gerado com sucesso!"
                    tvImageStatus.visibility = View.VISIBLE

                    // Esconde a mensagem após 2 segundos
                    scope.launch {
                        delay(2000)
                        tvImageStatus.visibility = View.GONE
                    }
                } else {
                    tvImageStatus.text = "Não foi possível gerar preview"
                    tvImageStatus.visibility = View.VISIBLE
                    imagePreview.visibility = View.GONE
                    placeholderPreview.visibility = View.VISIBLE
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvImageStatus.text = "Erro ao gerar preview: ${e.message}"
                    tvImageStatus.visibility = View.VISIBLE
                    imagePreview.visibility = View.GONE
                    placeholderPreview.visibility = View.VISIBLE
                    Toast.makeText(
                        this@CreatePublicacaoActivity,
                        "Erro ao gerar preview: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    /**
     * Extrai a primeira página do PDF como Bitmap
     */
    private fun extractFirstPageFromPdf(uri: Uri): Bitmap? {
        var parcelFileDescriptor: ParcelFileDescriptor? = null
        var pdfRenderer: PdfRenderer? = null

        try {
            parcelFileDescriptor = contentResolver.openFileDescriptor(uri, "r")

            if (parcelFileDescriptor == null) {
                return null
            }

            pdfRenderer = PdfRenderer(parcelFileDescriptor)

            if (pdfRenderer.pageCount <= 0) {
                return null
            }

            // Abre a primeira página
            val page = pdfRenderer.openPage(0)

            // Cria um bitmap com as dimensões da página
            val bitmap = Bitmap.createBitmap(
                page.width * 2, // Multiplica por 2 para melhor qualidade
                page.height * 2,
                Bitmap.Config.ARGB_8888
            )

            // Renderiza a página no bitmap
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            // Fecha a página
            page.close()

            return bitmap

        } catch (e: Exception) {
            e.printStackTrace()
            return null
        } finally {
            pdfRenderer?.close()
            parcelFileDescriptor?.close()
        }
    }

    /**
     * Salva o bitmap em um arquivo temporário
     */
    private fun saveBitmapToFile(bitmap: Bitmap): File {
        val file = File(cacheDir, "pdf_preview_${System.currentTimeMillis()}.jpg")
        val outputStream = FileOutputStream(file)
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        outputStream.flush()
        outputStream.close()
        return file
    }

    private fun displaySelectedDocument() {
        documentContainer.visibility = View.VISIBLE
        documentContainer.removeAllViews()

        val documentView = layoutInflater.inflate(R.layout.item_document_preview, documentContainer, false)

        val tvDocName = documentView.findViewById<TextView>(R.id.tvDocumentName)
        val ivDocIcon = documentView.findViewById<ImageView>(R.id.ivDocumentIcon)
        val btnRemoveDoc = documentView.findViewById<ImageView>(R.id.btnRemoveDocument)

        tvDocName.text = selectedDocumentName ?: "Documento"

        val extension = selectedDocumentName?.substringAfterLast(".", "")?.lowercase()
        when (extension) {
            "pdf" -> ivDocIcon.setImageResource(android.R.drawable.ic_menu_gallery)
            "doc", "docx" -> ivDocIcon.setImageResource(android.R.drawable.ic_menu_edit)
            "xls", "xlsx" -> ivDocIcon.setImageResource(android.R.drawable.ic_menu_report_image)
            else -> ivDocIcon.setImageResource(android.R.drawable.ic_menu_save)
        }

        btnRemoveDoc.setOnClickListener {
            selectedDocumentUri = null
            selectedDocumentName = null
            generatedImageFile?.delete()
            generatedImageFile = null
            documentContainer.visibility = View.GONE
            imagePreview.visibility = View.GONE
            placeholderPreview.visibility = View.VISIBLE
            tvImageStatus.visibility = View.GONE
            Toast.makeText(this, getString(R.string.documento_removido), Toast.LENGTH_SHORT).show()
        }

        documentContainer.addView(documentView)
    }

    private fun getFileName(uri: Uri): String {
        var fileName = "documento"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            cursor.moveToFirst()
            fileName = cursor.getString(nameIndex)
        }
        return fileName
    }

    private fun validateAndPublish() {
        val titulo = etTitulo.text.toString().trim()
        val descricao = etDescricao.text.toString().trim()
        val materiaPosition = spinnerMateria.selectedItemPosition
        val tipoPosition = spinnerTipo.selectedItemPosition

        if (titulo.isEmpty()) {
            Toast.makeText(this, getString(R.string.digite_um_titulo), Toast.LENGTH_SHORT).show()
            etTitulo.requestFocus()
            return
        }

        if (descricao.isEmpty()) {
            Toast.makeText(this, getString(R.string.digite_uma_descricao), Toast.LENGTH_SHORT).show()
            etDescricao.requestFocus()
            return
        }

        if (materiaPosition == 0) {
            Toast.makeText(this, getString(R.string.selecione_uma_materia), Toast.LENGTH_SHORT).show()
            return
        }

        if (tipoPosition == 0) {
            Toast.makeText(this, getString(R.string.selecione_um_tipo), Toast.LENGTH_SHORT).show()
            return
        }

        if (selectedDocumentUri == null) {
            Toast.makeText(this, getString(R.string.adicione_um_documento_pdf), Toast.LENGTH_SHORT).show()
            return
        }

        if (generatedImageFile == null) {
            Toast.makeText(this, getString(R.string.aguarde_a_geracao_do_preview_da_imagem), Toast.LENGTH_SHORT).show()
            return
        }

        val materia = spinnerMateria.selectedItem.toString()
        val tipo = spinnerTipo.selectedItem.toString()

        publishContent(titulo, descricao, materia, tipo)
    }

    private fun publishContent(titulo: String, descricao: String, materia: String, tipo: String) {
        if (currentUserId == null) {
            Toast.makeText(this, getString(R.string.erro_usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            checkUserAuthentication()
            return
        }

        setLoadingState(true)

        scope.launch {
            try {
                var imageUrl: String? = null
                var documentUrl: String? = null

                // Upload da imagem gerada
                if (generatedImageFile != null) {
                    imageUrl = uploadGeneratedImageToSupabase(generatedImageFile!!)
                }

                // Upload do documento
                if (selectedDocumentUri != null) {
                    documentUrl = uploadDocumentToSupabase(selectedDocumentUri!!, selectedDocumentName ?: "documento")
                }

                saveToFirebase(titulo, descricao, materia, tipo, imageUrl, documentUrl, selectedDocumentName)

                withContext(Dispatchers.Main) {
                    setLoadingState(false)
                    Toast.makeText(
                        this@CreatePublicacaoActivity,
                        "Publicação criada com sucesso!",
                        Toast.LENGTH_LONG
                    ).show()

                    // Limpa o arquivo temporário
                    generatedImageFile?.delete()

                    finish()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    setLoadingState(false)
                    Toast.makeText(
                        this@CreatePublicacaoActivity,
                        "Erro: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private suspend fun uploadGeneratedImageToSupabase(file: File): String = withContext(Dispatchers.IO) {
        try {
            val fileName = "${UUID.randomUUID()}.jpg"
            val filePath = "publicacoes/$fileName"

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    fileName,
                    file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                )
                .build()

            val request = Request.Builder()
                .url("$SUPABASE_URL/storage/v1/object/$SUPABASE_BUCKET/$filePath")
                .post(requestBody)
                .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                .addHeader("apikey", SUPABASE_KEY)
                .build()

            val client = OkHttpClient()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                throw Exception("Falha no upload da imagem: ${response.code}")
            }

            "$SUPABASE_URL/storage/v1/object/public/$SUPABASE_BUCKET/$filePath"

        } catch (e: Exception) {
            throw Exception("Erro ao enviar imagem: ${e.message}")
        }
    }

    private suspend fun uploadDocumentToSupabase(uri: Uri, originalName: String): String = withContext(Dispatchers.IO) {
        try {
            val inputStream = contentResolver.openInputStream(uri)
                ?: throw Exception("Não foi possível abrir o documento")

            val extension = originalName.substringAfterLast(".", "pdf")
            val file = File(cacheDir, "doc_${System.currentTimeMillis()}.$extension")
            val outputStream = FileOutputStream(file)
            inputStream.copyTo(outputStream)
            inputStream.close()
            outputStream.close()

            val fileName = "${UUID.randomUUID()}.$extension"
            val filePath = "documentos/$fileName"

            val mimeType = when (extension.lowercase()) {
                "pdf" -> "application/pdf"
                "doc" -> "application/msword"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                else -> "application/octet-stream"
            }

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    fileName,
                    file.asRequestBody(mimeType.toMediaTypeOrNull())
                )
                .build()

            val request = Request.Builder()
                .url("$SUPABASE_URL/storage/v1/object/$SUPABASE_BUCKET/$filePath")
                .post(requestBody)
                .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                .addHeader("apikey", SUPABASE_KEY)
                .build()

            val client = OkHttpClient()
            val response = client.newCall(request).execute()

            file.delete()

            if (!response.isSuccessful) {
                throw Exception("Falha no upload do documento: ${response.code}")
            }

            "$SUPABASE_URL/storage/v1/object/public/$SUPABASE_BUCKET/$filePath"

        } catch (e: Exception) {
            throw Exception("Erro ao enviar documento: ${e.message}")
        }
    }

    private suspend fun saveToFirebase(
        titulo: String,
        descricao: String,
        materia: String,
        tipo: String,
        imageUrl: String?,
        documentUrl: String?,
        documentName: String?
    ) = withContext(Dispatchers.IO) {
        try {
            val publicacaoId = publicacoesRef.push().key
                ?: throw Exception("Erro ao gerar ID")

            val currentUser = auth.currentUser
            val autorNome = currentUser?.displayName ?: "Usuário"
            val autorEmail = currentUser?.email ?: ""
            val autorFotoUrl = currentUser?.photoUrl?.toString() ?: ""

            val publicacao = hashMapOf(
                "id" to publicacaoId,
                "titulo" to titulo,
                "descricao" to descricao,
                "materia" to materia,
                "tipo" to tipo,
                "imageUrl" to (imageUrl ?: ""),
                "documentUrl" to (documentUrl ?: ""),
                "documentName" to (documentName ?: ""),
                "timestamp" to ServerValue.TIMESTAMP,
                "autorId" to currentUserId!!,
                "autorNome" to autorNome,
                "autorEmail" to autorEmail,
                "autorFotoUrl" to autorFotoUrl,
                "likes" to 0,
                "visualizacoes" to 0
            )

            publicacoesRef.child(publicacaoId).setValue(publicacao).await()

            userPublicacoesRef
                .child(currentUserId!!)
                .child(publicacaoId)
                .setValue(publicacao)
                .await()

        } catch (e: Exception) {
            throw Exception("Erro ao salvar: ${e.message}")
        }
    }

    private fun setLoadingState(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnPublicar.isEnabled = !isLoading
        btnPublicar.alpha = if (isLoading) 0.5f else 1.0f
        etTitulo.isEnabled = !isLoading
        etDescricao.isEnabled = !isLoading
        spinnerMateria.isEnabled = !isLoading
        spinnerTipo.isEnabled = !isLoading
        btnAddDocument.isEnabled = !isLoading
    }

    override fun onDestroy() {
        super.onDestroy()
        generatedImageFile?.delete()
        scope.cancel()
    }
}

suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T {
    return kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            continuation.resume(result)
        }
        addOnFailureListener { exception ->
            continuation.resumeWithException(exception)
        }
    }
}