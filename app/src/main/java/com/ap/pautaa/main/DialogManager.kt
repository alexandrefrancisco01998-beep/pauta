package com.ap.pautaa.main

import android.app.Dialog
import android.app.ProgressDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import com.ap.pautaa.Main
import com.ap.pautaa.R
import com.ap.pautaa.databinding.DialogAddTurmaBinding
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.TurmaRepository
import java.util.*

class DialogManager(
    private val context: AppCompatActivity,
    private val turmaRepository: TurmaRepository?
) {

    companion object {
        private const val TAG = "DialogManager"
    }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private lateinit var progressDialog: ProgressDialog

    init {
        progressDialog = ProgressDialog(context)
    }

    class AddTurmaDialog(
        private val onTurmaAdded: (String, String, String, String) -> Unit
    ) : DialogFragment() {

        private var _binding: DialogAddTurmaBinding? = null
        private val binding get() = _binding!!

        override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
            _binding = DialogAddTurmaBinding.inflate(layoutInflater)

            val dialog = AlertDialog.Builder(requireContext())
                .setView(binding.root)
                .setCancelable(false)
                .create()

            setupUI(dialog)

            return dialog
        }

        private fun setupUI(dialog: AlertDialog) {
            binding.btnCancelar.setOnClickListener {
                dismiss()
            }

            binding.btnAdicionar.setOnClickListener {
                val nome = binding.etDialogNome.text.toString().trim()
                val descricao = binding.etDialogDescricao.text.toString().trim()
                val classe = binding.etDialogClasse.text.toString().trim()
                val diretor = binding.etDialogDiretor.text.toString().trim()

                if (nome.isEmpty()) {
                    binding.etDialogNome.error = requireContext().getString(R.string.informe_o_nome)
                    return@setOnClickListener
                }
                if (classe.isEmpty()) {
                    binding.etDialogClasse.error = requireContext().getString(R.string.informe_a_classe)
                    return@setOnClickListener
                }

                disableAddButton()
                onTurmaAdded(nome, descricao, classe, diretor)
            }
        }

        private fun disableAddButton() {
            binding.btnAdicionar.isEnabled = false
            binding.btnAdicionar.backgroundTintList =
                ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_text_secondary)
                )
            binding.btnAdicionar.text = "Adicionando..."
        }

        private fun enableAddButton() {
            binding.btnAdicionar.isEnabled = true
            binding.btnAdicionar.backgroundTintList =
                ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_primary)
                )
            binding.btnAdicionar.text = "w"
        }

        override fun onDestroyView() {
            super.onDestroyView()
            _binding = null
        }
    }

    fun showDeleteTurmaDialog(turma: Turma, onDeleteConfirmed: () -> Unit) {
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.excluir_turma))
            .setMessage("Deseja realmente excluir a turma '${turma.nome}'?\n\nEsta ação não pode ser desfeita.")
            .setPositiveButton("Excluir") { _, _ ->
                onDeleteConfirmed()
            }
            .setNegativeButton("Cancelar", null)
            .setIcon(android.R.drawable.ic_dialog_alert)
            .show()
    }

    fun handleInitializationError(exception: Exception) {
        Log.e(TAG, "Erro crítico na inicialização", exception)

        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.erro_de_inicializacao))
            .setMessage(context.getString(R.string.ocorreu_um_erro_ao_inicializar_o_aplicativo_deseja))
            .setPositiveButton(context.getString(R.string.tentar_novamente)) { _, _ ->
                context.recreate()
            }
            .setNegativeButton("Sair") { _, _ ->
                context.finish()
            }
            .setCancelable(false)
            .show()
    }

    fun deletarTodosOsDadosEDeslogar(auth: FirebaseAuth) {
        AlertDialog.Builder(context)
            .setTitle("Apagar")
            .setMessage(context.getString(R.string.deseja_realmente_apagar_a_sua_conta_essa_acao_nao))
            .setPositiveButton("Apagar") { _, _ ->
                try {
                    agoraApagar(auth)
                } catch (e: Exception) {
                    Log.e(TAG, "Erro durante exclusão", e)
                    Toast.makeText(context, context.getString(R.string.erro_ao_apagar_conta), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    fun mostrarModalNome() {
        mostrarPreVisualizacao()
    }

    private fun mostrarDialogoEditarNome() {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_nome_professor, null)
        val editTextNome = dialogView.findViewById<EditText>(R.id.editTextNome)
        val btnContinuar = dialogView.findViewById<Button>(R.id.btnContinuar)
        val btnPular = dialogView.findViewById<Button>(R.id.btnPular)

        val nomeAtual = obterNomeProfessor()
        editTextNome.setText(nomeAtual ?: "")

        val dialog = AlertDialog.Builder(context)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnContinuar.setOnClickListener {
            val nome = editTextNome.text.toString().trim()
            if (nome.isNotEmpty()) {
                salvarNomeProfessor(nome)
            }
            dialog.dismiss()
            mostrarPreVisualizacao()
        }

        btnPular.setOnClickListener {
            dialog.dismiss()
            mostrarPreVisualizacao()
        }

        dialog.show()
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun customizeInputFields(vararg editTexts: TextInputEditText) {
        editTexts.forEach { editText ->
            editText.setTextColor(ContextCompat.getColor(context, R.color.color_text))
            editText.setHintTextColor(ContextCompat.getColor(context, R.color.color_text_secondary))

            val parent = editText.parent.parent
            if (parent is TextInputLayout) {
                parent.setBoxStrokeColorStateList(ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.color_accent)
                ))
                parent.setHintTextColor(ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.color_accent)
                ))
            }
        }
    }

    private fun customizeButtons(btnCancelar: Button, btnAdicionar: Button) {
        btnCancelar.apply {
            setTextColor(ContextCompat.getColor(context, R.color.color_surface))
            setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.color_error)
            ))
            foreground = ContextCompat.getDrawable(context, R.drawable.ripple_effect_cancel)
        }

        btnAdicionar.apply {
            setTextColor(ContextCompat.getColor(context, R.color.color_surface))
            setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.color_primary)
            ))
            foreground = ContextCompat.getDrawable(context, R.drawable.ripple_effect_add)
        }
    }

    private fun validateTurmaInput(nome: String, classe: String): Boolean {
        return when {
            nome.isEmpty() -> {
                Toast.makeText(context, context.getString(R.string.nome_da_turma_e_obrigatorio), Toast.LENGTH_SHORT).show()
                false
            }
            nome.length < 2 -> {
                Toast.makeText(context, context.getString(R.string.nome_da_turma_deve_ter_pelo_menos_2_caracteres), Toast.LENGTH_SHORT).show()
                false
            }
            classe.isEmpty() -> {
                Toast.makeText(context, context.getString(R.string.classe_e_obrigatoria), Toast.LENGTH_SHORT).show()
                false
            }
            else -> true
        }
    }

    private fun agoraApagar(auth: FirebaseAuth) {
        val userId = auth.currentUser?.uid
        val user = auth.currentUser

        if (userId == null || user == null) {
            Toast.makeText(context, context.getString(R.string.usuario_nao_esta_logado), Toast.LENGTH_SHORT).show()
            return
        }

        progressDialog.setMessage(context.getString(R.string.apagando_dados_e_conta))
        progressDialog.show()

        val colecoesRelacionadas = listOf("users", "permuta_requests", "notificacoes", "disciplinas", "permutas")
        val tarefas = mutableListOf<com.google.android.gms.tasks.Task<Void>>()

        for (colecao in colecoesRelacionadas) {
            val docRef = db.collection(colecao).document(userId)
            val tarefa = docRef.delete()
            tarefas.add(tarefa)
        }

        com.google.android.gms.tasks.Tasks.whenAllComplete(tarefas)
            .addOnSuccessListener {
                user.delete()
                    .addOnCompleteListener { deleteTask ->
                        progressDialog.dismiss()
                        if (deleteTask.isSuccessful) {
                            Toast.makeText(context, context.getString(R.string.conta_e_dados_apagados_com_sucesso), Toast.LENGTH_LONG).show()
                            auth.signOut()
                            context.startActivity(Intent(context, Main::class.java))
                            context.finishAffinity()
                        } else {
                            Toast.makeText(context, "Erro ao deletar conta: ${deleteTask.exception?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
            }
            .addOnFailureListener { e ->
                progressDialog.dismiss()
                Toast.makeText(context, "Erro ao apagar dados: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun mostrarPreVisualizacao() {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_preview_share, null)
        val imageView = dialogView.findViewById<ImageView>(R.id.imagePreview)
        val btnCompartilhar = dialogView.findViewById<AppCompatButton>(R.id.btnCompartilhar)
        val btnCancelar = dialogView.findViewById<AppCompatButton>(R.id.btnCancelar)

        val bitmap = gerarImagemProfissional()
        imageView.setImageBitmap(bitmap)

        val dialog = AlertDialog.Builder(context)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnCompartilhar.setOnClickListener {
            dialog.dismiss()
            compartilharImagem(bitmap)
        }

        btnCancelar.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun gerarImagemProfissional(): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val gradientPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#667eea"),
                    Color.parseColor("#764ba2"),
                    Color.parseColor("#f093fb")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), gradientPaint)

        val decorPaint = Paint().apply { isAntiAlias = true }

        decorPaint.color = Color.parseColor("#20FFFFFF")
        canvas.drawCircle(100f, 100f, 150f, decorPaint)
        canvas.drawCircle(width - 100f, height - 100f, 200f, decorPaint)

        decorPaint.color = Color.parseColor("#15FFFFFF")
        canvas.drawCircle(width - 150f, 200f, 120f, decorPaint)
        canvas.drawCircle(150f, height - 150f, 180f, decorPaint)

        val centerX = width / 2f
        var currentY = 200f

        val circleRadius = 160f
        val spacing = 40f

        val leftCircleX = centerX - spacing
        val rightCircleX = centerX + spacing
        val circlesY = currentY + circleRadius

        val shadowPaint = Paint().apply {
            color = Color.parseColor("#50000000")
            maskFilter = BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL)
            isAntiAlias = true
        }

        canvas.drawCircle(leftCircleX + 5, circlesY + 5, circleRadius + 5, shadowPaint)
        canvas.drawCircle(rightCircleX + 5, circlesY + 5, circleRadius + 5, shadowPaint)

        val borderPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawCircle(leftCircleX, circlesY, circleRadius + 8, borderPaint)

        val photoUrl = obterFotoPerfil()
        if (!photoUrl.isNullOrEmpty()) {
            try {
                val profileBitmap = carregarFotoPerfilSync(photoUrl)
                if (profileBitmap != null) {
                    val scaledProfile = Bitmap.createScaledBitmap(
                        profileBitmap,
                        (circleRadius * 2).toInt(),
                        (circleRadius * 2).toInt(),
                        true
                    )
                    val circularProfile = getCircularBitmap(scaledProfile)
                    canvas.drawBitmap(
                        circularProfile,
                        leftCircleX - circleRadius,
                        circlesY - circleRadius,
                        null
                    )
                } else {
                    val fallbackPaint = Paint().apply {
                        shader = RadialGradient(
                            leftCircleX, circlesY, circleRadius,
                            intArrayOf(Color.parseColor("#64B5F6"), Color.parseColor("#1976D2")),
                            null,
                            Shader.TileMode.CLAMP
                        )
                        isAntiAlias = true
                    }
                    canvas.drawCircle(leftCircleX, circlesY, circleRadius, fallbackPaint)

                    val iconPaint = Paint().apply {
                        color = Color.WHITE
                        textSize = 100f
                        textAlign = Paint.Align.CENTER
                        isAntiAlias = true
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    canvas.drawText("", leftCircleX, circlesY + 35f, iconPaint)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar foto: ${e.message}")
            }
        }

        canvas.drawCircle(rightCircleX, circlesY, circleRadius + 8, borderPaint)

        try {
            val appIcon = context.packageManager.getApplicationIcon(context.packageName)
            val iconBitmap = drawableToBitmap(appIcon)
            val scaledIcon = Bitmap.createScaledBitmap(
                iconBitmap,
                (circleRadius * 2).toInt(),
                (circleRadius * 2).toInt(),
                true
            )
            val circularIcon = getCircularBitmap(scaledIcon)
            canvas.drawBitmap(
                circularIcon,
                rightCircleX - circleRadius,
                circlesY - circleRadius,
                null
            )
        } catch (e: Exception) {
            val fallbackIconPaint = Paint().apply {
                shader = RadialGradient(
                    rightCircleX, circlesY, circleRadius,
                    intArrayOf(Color.parseColor("#FF6B6B"), Color.parseColor("#C92A2A")),
                    null,
                    Shader.TileMode.CLAMP
                )
                isAntiAlias = true
            }
            canvas.drawCircle(rightCircleX, circlesY, circleRadius, fallbackIconPaint)

            val iconTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 100f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
                typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText("", rightCircleX, circlesY + 35f, iconTextPaint)
        }

        currentY += circleRadius * 2 + 100f

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(6f, 2f, 2f, Color.parseColor("#80000000"))
        }

        val subtitlePaint = Paint().apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            typeface = Typeface.DEFAULT
        }

        val nomeProfessor = obterNomeProfessor()
        if (!nomeProfessor.isNullOrEmpty()) {
            titlePaint.textSize = 52f
            canvas.drawText("Prof. $nomeProfessor", centerX, currentY, titlePaint)
            currentY += 60f

            subtitlePaint.textSize = 28f
            subtitlePaint.alpha = 230
            canvas.drawText("recomenda", centerX, currentY, subtitlePaint)
            currentY += 80f
        }

        titlePaint.textSize = 56f
        val nomeApp = context.getString(R.string.app_name)
        canvas.drawText(nomeApp, centerX, currentY, titlePaint)
        currentY += 70f

        val taglinePaint = Paint().apply {
            color = Color.parseColor("#FFD54F")
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            textSize = 32f
            setShadowLayer(4f, 2f, 2f, Color.parseColor("#80000000"))
        }
        canvas.drawText("A Revolução na Gestão Escolar", centerX, currentY, taglinePaint)
        currentY += 80f

        val cardPaint = Paint().apply {
            color = Color.parseColor("#30FFFFFF")
            isAntiAlias = true
        }
        val cardRect = RectF(80f, currentY - 20f, width - 80f, currentY + 200f)
        canvas.drawRoundRect(cardRect, 30f, 30f, cardPaint)

        val borderCardPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
            isAntiAlias = true
        }
        canvas.drawRoundRect(cardRect, 30f, 30f, borderCardPaint)

        currentY += 30f

        val benefitPaint = Paint().apply {
            color = Color.WHITE
            textAlign = Paint.Align.LEFT
            isAntiAlias = true
            typeface = Typeface.DEFAULT
            textSize = 24f
        }

        val beneficios = listOf(
            " Controle de Frequência Inteligente",
            " Organização Completa de Pautas",
            " Relatórios Automáticos",
            " Interface Moderna e Intuitiva"
        )

        val startX = 120f
        beneficios.forEach { beneficio ->
            canvas.drawText(beneficio, startX, currentY, benefitPaint)
            currentY += 40f
        }

        currentY += 60f

        val ctaPaint = Paint().apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 36f
            setShadowLayer(4f, 2f, 2f, Color.parseColor("#80000000"))
        }

        val ctaBackPaint = Paint().apply {
            shader = LinearGradient(
                centerX - 200f, currentY - 30f,
                centerX + 200f, currentY + 30f,
                intArrayOf(Color.parseColor("#FF6B6B"), Color.parseColor("#FF8E53")),
                null,
                Shader.TileMode.CLAMP
            )
            isAntiAlias = true
        }

        val ctaRect = RectF(centerX - 220f, currentY - 40f, centerX + 220f, currentY + 20f)
        canvas.drawRoundRect(ctaRect, 40f, 40f, ctaBackPaint)
        canvas.drawText("BAIXE AGORA!", centerX, currentY, ctaPaint)
        currentY += 60f

        subtitlePaint.textSize = 20f
        subtitlePaint.alpha = 200
        canvas.drawText("Disponível na Play Store", centerX, currentY, subtitlePaint)

        currentY = height - 80f
        subtitlePaint.textSize = 18f
        subtitlePaint.alpha = 180
        canvas.drawText("#Educação #Tecnologia #ProfessoresConectados", centerX, currentY, subtitlePaint)

        return bitmap
    }

    private fun compartilharImagem(bitmap: Bitmap) {
        try {
            val imageUri = salvarImagemTemporaria(bitmap)

            if (imageUri != null) {
                val nomeApp = context.getString(R.string.app_name)
                val nomeProfessor = obterNomeProfessor()

                val textoCompartilhamento = if (!nomeProfessor.isNullOrEmpty()) {
                    """
                    Prof. $nomeProfessor recomenda o $nomeApp!
                    
                    A ferramenta perfeita para professores organizados
                    
                     Controle de frequência inteligente
                     Pautas organizadas
                     Interface moderna
                     Relatórios automáticos
                    
                    Baixe agora: https://play.google.com/store/apps/details?id=${context.packageName}
                    
                    #Educação #Professor #Tecnologia #Organização
                    """.trimIndent()
                } else {
                    """
                    Conheça o $nomeApp!
                    
                    A ferramenta perfeita para professores organizados
                    
                     Controle de frequência inteligente
                     Pautas organizadas
                     Interface moderna
                     Relatórios automáticos
                    
                    Baixe agora: https://play.google.com/store/apps/details?id=${context.packageName}
                    
                    #Educação #Professor #Tecnologia #Organização
                    """.trimIndent()
                }

                val shareIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, imageUri)
                    putExtra(Intent.EXTRA_TEXT, textoCompartilhamento)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                context.startActivity(Intent.createChooser(shareIntent, "Compartilhar Recomendação"))
            }
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.erro_ao_compartilhar_tente_novamente), Toast.LENGTH_SHORT).show()
        }
    }

    private fun salvarImagemTemporaria(bitmap: Bitmap): Uri? {
        return try {
            val fileName = "recomendacao_${System.currentTimeMillis()}.png"
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
            }

            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, outputStream)
                }
            }
            uri
        } catch (e: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable) {
            return drawable.bitmap
        }

        val bitmap = Bitmap.createBitmap(
            drawable.intrinsicWidth,
            drawable.intrinsicHeight,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun obterNomeProfessor(): String? {
        val sharedPref = context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        val nomeCached = sharedPref.getString("teacher_name", null)

        if (!nomeCached.isNullOrEmpty()) {
            return nomeCached
        }

        val userPrefs = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        return userPrefs.getString("nome_professor", null)
    }

    private fun salvarNomeProfessor(nome: String) {
        val sharedPref = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putString("nome_professor", nome)
            apply()
        }
    }

    private fun obterFotoPerfil(): String? {
        val sharedPref = context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        return sharedPref.getString("teacher_photo", null)
    }

    private fun carregarFotoPerfilSync(url: String): Bitmap? {
        return try {
            val connection = java.net.URL(url).openConnection()
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.connect()
            val input = connection.getInputStream()
            BitmapFactory.decodeStream(input)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao carregar foto: ${e.message}")
            null
        }
    }

    private fun getCircularBitmap(bitmap: Bitmap): Bitmap {
        val size = Math.min(bitmap.width, bitmap.height)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
        }

        val rect = Rect(0, 0, size, size)
        val rectF = RectF(rect)

        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)

        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bitmap, rect, rect, paint)

        return output
    }
}