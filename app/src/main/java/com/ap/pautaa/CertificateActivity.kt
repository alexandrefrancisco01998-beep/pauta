package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.widget.ImageView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CertificateActivity : BaseActivity() {

    private lateinit var certificateView: ImageView
    private lateinit var btnDownload: MaterialButton
    private lateinit var btnShare: MaterialButton
    private lateinit var btnBack: ImageView

    private var teacherName: String = ""
    private var schoolName: String = ""
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_certificate)

        initViews()
        setupClickListeners()
        loadTeacherAndGenerateCertificate()
    }

    private fun initViews() {
        certificateView = findViewById(R.id.certificate_view)
        btnDownload = findViewById(R.id.btn_download)
        btnShare = findViewById(R.id.btn_share)
        btnBack = findViewById(R.id.btn_back)
    }

    private fun setupClickListeners() {
        btnDownload.setOnClickListener {
            downloadCertificate()
        }

        btnShare.setOnClickListener {
            shareCertificate()
        }

        btnBack.setOnClickListener {
            finish()
        }
    }

    private fun loadTeacherAndGenerateCertificate() {
        val currentUser = auth.currentUser

        if (currentUser == null) {
            Toast.makeText(this, getString(R.string.usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        firestore.collection("users").document(currentUser.uid)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    teacherName = document.getString("name") ?: "Professor Moderno"
                    schoolName = document.getString("nomeEscola") ?: "Escola Moderna"

                    generateAndDisplayCertificate()
                } else {
                    Toast.makeText(this, getString(R.string.dados_do_usuario_nao_encontrados), Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Erro ao carregar dados: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
    }

    private fun generateAndDisplayCertificate() {
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val bitmap = generateCertificateBitmap()
                withContext(Dispatchers.Main) {
                    certificateView.setImageBitmap(bitmap)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@CertificateActivity,
                        "Erro ao gerar certificado: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun generateCertificateBitmap(): Bitmap {
        val width = 1400
        val height = 900
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint().apply {
            isAntiAlias = true
        }

        // === FUNDO BRANCO ===
        paint.color = Color.WHITE
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        // === BORDA ARREDONDADA ===
        paint.color = Color.parseColor("#E0E0E0")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        val rect = RectF(15f, 15f, width - 15f, height - 15f)
        canvas.drawRoundRect(rect, 40f, 40f, paint)

        // === FAIXA AZUL DIAGONAL (lado direito) ===
        val path = Path()
        path.moveTo(width * 0.65f, 0f)
        path.lineTo(width.toFloat(), 0f)
        path.lineTo(width.toFloat(), height.toFloat())
        path.lineTo(width * 0.55f, height.toFloat())
        path.close()

        val gradient = LinearGradient(
            width * 0.65f, 0f,
            width.toFloat(), height.toFloat(),
            Color.parseColor("#4A6FA5"),
            Color.parseColor("#2C4A7C"),
            Shader.TileMode.CLAMP
        )
        paint.shader = gradient
        paint.style = Paint.Style.FILL
        canvas.drawPath(path, paint)
        paint.shader = null

        // === LINHA DOURADA (lado direito) ===
        paint.color = Color.parseColor("#D4AF37")
        paint.strokeWidth = 8f
        paint.style = Paint.Style.STROKE
        val goldPath = Path()
        goldPath.moveTo(width * 0.64f, 0f)
        goldPath.lineTo(width * 0.54f, height.toFloat())
        canvas.drawPath(goldPath, paint)

        paint.style = Paint.Style.FILL

        // === TÍTULO "CERTIFICADO" ===
        paint.color = Color.parseColor("#1565C0")
        paint.textSize = 90f
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("CERTIFICADO", 80f, 120f, paint)

        // === SUBTÍTULO "DE CONQUISTA" ===
        paint.textSize = 28f
        paint.color = Color.parseColor("#666666")
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("DE CONQUISTA", 80f, 160f, paint)

        // === TEXTO "Caderneta Inteligente Certifica que" ===
        paint.textSize = 24f
        paint.color = Color.parseColor("#333333")
        canvas.drawText("Caderneta Inteligente Certifica que", 80f, 240f, paint)

        // === MARCA D'ÁGUA "AMOSTRA" (mais clara) ===
        paint.color = Color.parseColor("#F5F5F5")
        paint.textSize = 180f
        paint.alpha = 40
        paint.textAlign = Paint.Align.CENTER
        canvas.save()
        canvas.rotate(-35f, width / 2f, height / 2f)
        canvas.drawText("AMOSTRA", width / 2f, height / 2f + 50f, paint)
        canvas.restore()
        paint.alpha = 255
        paint.textAlign = Paint.Align.LEFT

        // === NOME DO PROFESSOR ===
        paint.color = Color.parseColor("#000000")
        paint.textSize = 70f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(teacherName, 80f, 350f, paint)

        // === TEXTO DESCRITIVO ===
        paint.textSize = 22f
        paint.color = Color.parseColor("#333333")
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        val line1 = "é um Professor Moderno na escola $schoolName"
        val line2 = "por utilizar ativamente a Caderneta Inteligente em sua prática educacional"
        val line3 = "e passou nos testes para provar seu conhecimento neste domínio."

        canvas.drawText(line1, 80f, 430f, paint)
        canvas.drawText(line2, 80f, 465f, paint)
        canvas.drawText(line3, 80f, 500f, paint)

        // === CERTIFICADO ID ===
        paint.textSize = 20f
        paint.color = Color.parseColor("#666666")
        val certId = generateCertificateId()
        canvas.drawText("ID do Certificado: $certId", 80f, 600f, paint)

        // === DATA ===
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val currentDate = dateFormat.format(Date())
        canvas.drawText("Concedido em $currentDate", 80f, 635f, paint)

        // === ASSINATURA 1 (Nagel Couto) ===
        drawSignatureWithImage(
            canvas,
            80f,
            720f,
            R.drawable.iv,
            "Alexandre Francisco",
            "Diretor",
            "Caderneta Inteligente"
        )

        // === ASSINATURA 2 (Tito Ukola) ===
        drawSignatureWithImage(
            canvas,
            380f,
            720f,
            R.drawable.iw,
            "Carlota Lassir",
            "Adjunta",
            "Caderneta Inteligente"
        )

        // === MEDALHA COM TROFÉU (Imagem 3) ===
        drawMedalWithImage(canvas, width, height)

        return bitmap
    }

    private fun drawSignatureWithImage(
        canvas: Canvas,
        x: Float,
        y: Float,
        signatureRes: Int,
        name: String,
        role: String,
        company: String
    ) {
        val paint = Paint().apply {
            isAntiAlias = true
        }

        // Tentar carregar a imagem da assinatura
        try {
            val signature = BitmapFactory.decodeResource(resources, signatureRes)
            val sigWidth = 120
            val sigHeight = 40
            val sigRect = Rect(0, 0, signature.width, signature.height)
            val destRect = Rect(
                x.toInt(),
                (y - 50).toInt(),
                (x + sigWidth).toInt(),
                (y - 10).toInt()
            )
            canvas.drawBitmap(signature, sigRect, destRect, paint)
        } catch (e: Exception) {
            // Fallback: linha de assinatura
            paint.color = Color.parseColor("#333333")
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawLine(x, y - 20, x + 120, y - 20, paint)
        }

        // Texto da assinatura
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#333333")
        paint.textAlign = Paint.Align.LEFT

        // Nome
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 16f
        canvas.drawText(name, x, y + 10, paint)

        // Cargo
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 14f
        canvas.drawText(role, x, y + 30, paint)

        // Empresa
        paint.color = Color.parseColor("#666666")
        paint.textSize = 12f
        canvas.drawText(company, x, y + 48, paint)
    }

    private fun drawMedalWithImage(canvas: Canvas, width: Int, height: Int) {
        val paint = Paint().apply {
            isAntiAlias = true
        }

        val medalX = width - 200f
        val medalY = height / 2f
        val medalSize = 220

        try {
            // Carregar a imagem da medalha com troféu
            val medalImage = BitmapFactory.decodeResource(resources, R.drawable.certificadologo)

            val srcRect = Rect(0, 0, medalImage.width, medalImage.height)
            val destRect = Rect(
                (medalX - medalSize / 2).toInt(),
                (medalY - medalSize / 2).toInt(),
                (medalX + medalSize / 2).toInt(),
                (medalY + medalSize / 2).toInt()
            )

            canvas.drawBitmap(medalImage, srcRect, destRect, paint)

        } catch (e: Exception) {
            // Fallback: desenhar medalha dourada simples com ícone do app
            drawFallbackMedal(canvas, medalX, medalY, paint)
        }
    }

    private fun drawFallbackMedal(canvas: Canvas, x: Float, y: Float, paint: Paint) {
        val radius = 110f

        // Círculo externo dourado
        paint.color = Color.parseColor("#FFD700")
        paint.style = Paint.Style.FILL
        canvas.drawCircle(x, y, radius, paint)

        // Borda mais escura
        paint.color = Color.parseColor("#DAA520")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 8f
        canvas.drawCircle(x, y, radius, paint)

        // Círculo interno branco
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(x, y, radius * 0.7f, paint)

        // Tentar colocar ícone do app
        try {
            val appIcon = BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
            val iconSize = (radius * 1.2f).toInt()
            val iconX = x - iconSize / 2
            val iconY = y - iconSize / 2

            val srcRect = Rect(0, 0, appIcon.width, appIcon.height)
            val dstRect = Rect(
                iconX.toInt(),
                iconY.toInt(),
                (iconX + iconSize).toInt(),
                (iconY + iconSize).toInt()
            )

            canvas.drawBitmap(appIcon, srcRect, dstRect, paint)
        } catch (e: Exception) {
            // Emoji troféu como último recurso
            paint.color = Color.parseColor("#FFD700")
            paint.textSize = 60f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("", x, y + 20, paint)
        }
    }

    private fun generateCertificateId(): String {
        val timestamp = System.currentTimeMillis().toString().takeLast(8)
        val random = (1000..9999).random()
        return "f3648746caad5c6$timestamp"
    }

    private fun downloadCertificate() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val bitmap = generateCertificateBitmap()
                val pdfFile = createPdfInAppDirectory(bitmap)

                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@CertificateActivity,
                        "Certificado salvo com sucesso",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@CertificateActivity,
                        "Erro ao baixar: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun createPdfInAppDirectory(bitmap: Bitmap): File {
        val fileName = "Certificado_${teacherName.replace(" ", "")}${System.currentTimeMillis()}.pdf"
        val file = File(getExternalFilesDir(null), fileName)

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
        val page = pdfDocument.startPage(pageInfo)

        val canvas = page.canvas
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        pdfDocument.finishPage(page)

        FileOutputStream(file).use { output ->
            pdfDocument.writeTo(output)
        }

        pdfDocument.close()
        return file
    }

    private fun shareCertificate() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val bitmap = generateCertificateBitmap()
                val pdfFile = createPdfInAppDirectory(bitmap)

                withContext(Dispatchers.Main) {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        this@CertificateActivity,
                        "${packageName}.fileprovider",
                        pdfFile
                    )

                    val shareIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_STREAM, uri)
                        type = "application/pdf"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    startActivity(Intent.createChooser(shareIntent, "Compartilhar Certificado"))
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@CertificateActivity,
                        "Erro ao compartilhar: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}