package com.ap.pautaa

import android.app.Dialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment

import com.itextpdf.text.factories.GreekAlphabetFactory.getString
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.squareup.picasso.Picasso
import java.io.IOException
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.*

class MainActivityHelper(private val context: AppCompatActivity) {

    private val realtimeDatabase = FirebaseDatabase.getInstance()
    private val surveyRef = realtimeDatabase.getReference("survey_responses")
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    fun onDestroy() {
        scope.cancel()
    }

    // 
    // SURVEY
    // 

    fun checkAndShowSurveyIfNeeded() {
        if (shouldShowSurvey()) {
            showSurveyThankYouDialog()
        }
    }

    private fun shouldShowSurvey(): Boolean {
        val calendar = Calendar.getInstance()
        val today = calendar.get(Calendar.DAY_OF_MONTH)
        if (today == 27) {
            val sharedPref = context.getSharedPreferences("survey_prefs", Context.MODE_PRIVATE)
            val todayString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val lastSurveyDate = sharedPref.getString("last_survey_date", "")
            return lastSurveyDate != todayString
        }
        return false
    }

    private fun markSurveyAsShownToday() {
        val sharedPref = context.getSharedPreferences("survey_prefs", Context.MODE_PRIVATE)
        val todayString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        with(sharedPref.edit()) {
            putString("last_survey_date", todayString)
            apply()
        }
    }

    fun showSurveyThankYouDialog() {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.queresavaliar)
            setCancelable(false)
            window?.setBackgroundDrawableResource(R.color.color_transparent)
        }

        val btnCancel = dialog.findViewById<Button>(R.id.btn_cancel)
        val btnNow = dialog.findViewById<Button>(R.id.btn_now)

        btnCancel.setOnClickListener {
            dialog.dismiss()
            markSurveyAsShownToday()
            sendSurveyResponse("cancelled")
        }

        btnNow.setOnClickListener {
            dialog.dismiss()
            markSurveyAsShownToday()
            sendSurveyResponse("accepted")
            proceedWithSurveyAction()
        }

        dialog.show()
    }

    private fun sendSurveyResponse(action: String) {
        try {
            if (hasRealInternetConnection()) {
                sendSurveyDataDirectly(action)
            } else {
                savePendingSurveyResponse(action)
                scheduleDataSending(action)
            }
        } catch (e: Exception) {
            savePendingSurveyResponse(action)
            scheduleDataSending(action)
        }
    }

    private fun sendSurveyDataDirectly(action: String) {
        val deviceId = getDeviceId(context)
        val userId = auth.currentUser?.uid
        val timestamp = System.currentTimeMillis()
        val dateString = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        val surveyData = hashMapOf(
            "deviceId" to deviceId,
            "userId" to (userId ?: "anonymous"),
            "action" to action,
            "timestamp" to timestamp,
            "date" to dateString,
            "surveyDate" to "2026-08-30",
            "appVersion" to getAppVersion(),
            "userType" to getUserType(),
            "connectionType" to getConnectionType(),
            "sentDirectly" to true
        )

        val responseKey = surveyRef.push().key ?: UUID.randomUUID().toString()
        surveyRef.child(responseKey).setValue(surveyData)
    }

    private fun savePendingSurveyResponse(action: String) {
        val pendingPref = context.getSharedPreferences("survey_pending", Context.MODE_PRIVATE)
        val pendingResponses = pendingPref.getStringSet("pending_responses", mutableSetOf()) ?: mutableSetOf()
        val responseData = "$action|${System.currentTimeMillis()}"
        pendingResponses.add(responseData)
        pendingPref.edit().putStringSet("pending_responses", pendingResponses).apply()
    }

    private fun scheduleDataSending(action: String) {
        val inputData = Data.Builder().putString("action", action).build()
        val workRequest = OneTimeWorkRequestBuilder<ConnectivityCheckWorker>()
            .setInputData(inputData)
            .build()
        WorkManager.getInstance(context).enqueue(workRequest)
    }

    private fun hasRealInternetConnection(): Boolean {
        return try {
            val connection = URL("https://www.google.com").openConnection() as java.net.HttpURLConnection
            connection.setRequestProperty("User-Agent", "Test")
            connection.setRequestProperty("Connection", "close")
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            connection.connect()
            connection.responseCode == 200
        } catch (e: IOException) {
            false
        }
    }

    private fun getConnectionType(): String {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = connectivityManager.activeNetwork
            val capabilities = connectivityManager.getNetworkCapabilities(network)
            when {
                capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "wifi"
                capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "mobile"
                capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ethernet"
                else -> "unknown"
            }
        } else {
            "unknown"
        }
    }

    private fun getAppVersion(): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }

    private fun getUserType(): String {
        return if (auth.currentUser != null) "logged_user" else "visitor"
    }

    private fun proceedWithSurveyAction() {
        val intent = Intent(context, SurveyActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        var deviceId = prefs.getString("deviceId", null)
        if (deviceId.isNullOrEmpty()) {
            deviceId = UUID.randomUUID().toString()
            prefs.edit().putString("deviceId", deviceId).apply()
        }
        return deviceId
    }

    // 
    // COMPARTILHAMENTO - MODAL DE NOME
    // 

    fun mostrarModalNome(friendId: String? = null) {
        val userId = auth.currentUser?.uid

        if (userId == null) {
            Toast.makeText(context, getString(R.string.faca_login_para_compartilhar), Toast.LENGTH_SHORT).show()
            return
        }

        if (friendId != null) {
            carregarDadosDuplos(userId, friendId)
        } else {
            firestore.collection("users").document(userId)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val userName = document.getString("name") ?: "Professor"
                        val userPhotoUrl = document.getString("photoUrl") ?: ""
                        val userSpecialty = document.getString("specialty") ?: ""
                        mostrarPreVisualizacao(userName, userPhotoUrl, userSpecialty, null, null, null)
                    } else {
                        Toast.makeText(context, getString(R.string.perfil_nao_encontrado), Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener {
                    Toast.makeText(context, getString(R.string.erro_ao_carregar_perfil), Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun carregarDadosDuplos(userId: String, friendId: String) {
        var userData: Map<String, String?>? = null

        firestore.collection("users").document(userId)
            .get()
            .addOnSuccessListener { userDoc ->
                if (userDoc.exists()) {
                    userData = mapOf(
                        "name" to (userDoc.getString("name") ?: "Professor"),
                        "photoUrl" to (userDoc.getString("photoUrl") ?: ""),
                        "specialty" to (userDoc.getString("specialty") ?: "")
                    )

                    firestore.collection("users").document(friendId)
                        .get()
                        .addOnSuccessListener { friendDoc ->
                            if (friendDoc.exists()) {
                                val friendData = mapOf(
                                    "name" to (friendDoc.getString("name") ?: "Professor"),
                                    "photoUrl" to (friendDoc.getString("photoUrl") ?: ""),
                                    "specialty" to (friendDoc.getString("specialty") ?: "")
                                )
                                mostrarPreVisualizacao(
                                    userData!!["name"]!!,
                                    userData!!["photoUrl"]!!,
                                    userData!!["specialty"]!!,
                                    friendData["name"],
                                    friendData["photoUrl"],
                                    friendData["specialty"]
                                )
                            } else {
                                Toast.makeText(context, getString(R.string.perfil_do_amigo_nao_encontrado), Toast.LENGTH_SHORT).show()
                            }
                        }
                        .addOnFailureListener {
                            Toast.makeText(context, getString(R.string.erro_ao_carregar_perfil_do_amigo), Toast.LENGTH_SHORT).show()
                        }
                } else {
                    Toast.makeText(context, getString(R.string.seu_perfil_nao_encontrado), Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(context, getString(R.string.erro_ao_carregar_seu_perfil), Toast.LENGTH_SHORT).show()
            }
    }

    // 
    // PRÉ-VISUALIZAÇÃO — BOTTOM SHEET FULLSCREEN
    // 

    private fun mostrarPreVisualizacao(
        userName: String,
        userPhotoUrl: String,
        userSpecialty: String,
        friendName: String?,
        friendPhotoUrl: String?,
        friendSpecialty: String?
    ) {
        if (context.isFinishing || context.isDestroyed) {
            Log.w("MainActivityHelper", "Activity inválida, não pode mostrar diálogo")
            return
        }

        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_preview_share, null)
        val imageView = dialogView.findViewById<ImageView>(R.id.imagePreview)
        val btnCompartilhar = dialogView.findViewById<AppCompatButton>(R.id.btnCompartilhar)
        val btnCancelar = dialogView.findViewById<AppCompatButton>(R.id.btnCancelar)

        if (imageView == null || btnCompartilhar == null || btnCancelar == null) {
            Log.e("MainActivityHelper", "Views não encontradas no layout dialog_preview_share")
            Toast.makeText(context, getString(R.string.erro_ao_carregar_visualizacao), Toast.LENGTH_SHORT).show()
            return
        }

        //  BottomSheetDialog fullscreen — sem estilo customizado para evitar conflito com AppCompat
        val bottomSheet = BottomSheetDialog(context)
        bottomSheet.setContentView(dialogView)
        bottomSheet.setCancelable(true)

        //  Expande para tela cheia assim que o diálogo aparece
        bottomSheet.setOnShowListener {
            val sheetView = bottomSheet.findViewById<View>(
                com.google.android.material.R.id.design_bottom_sheet
            )
            sheetView?.let {
                it.layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
                it.requestLayout()
                val behavior = BottomSheetBehavior.from(it)
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
                behavior.peekHeight = 0
                behavior.isDraggable = false   // remove a alça de arrasto para fechar
            }
        }

        val job = CoroutineScope(Dispatchers.Main + SupervisorJob()).launch {
            try {
                // Placeholder enquanto carrega
                imageView.setImageResource(android.R.drawable.ic_menu_gallery)

                val bitmap = withContext(Dispatchers.IO) {
                    if (friendName != null) {
                        gerarImagemDupla(
                            userName, userPhotoUrl, userSpecialty,
                            friendName, friendPhotoUrl ?: "", friendSpecialty ?: ""
                        )
                    } else {
                        gerarImagemProfissional(userName, userPhotoUrl, userSpecialty)
                    }
                }

                if (!context.isFinishing && !context.isDestroyed && bottomSheet.isShowing) {
                    imageView.setImageBitmap(bitmap)

                    btnCompartilhar.setOnClickListener {
                        bottomSheet.dismiss()
                        compartilharImagem(bitmap, userName, friendName)
                    }

                    btnCancelar.setOnClickListener {
                        bottomSheet.dismiss()
                    }
                } else {
                    Log.w("MainActivityHelper", "Activity destruída durante carregamento")
                    bottomSheet.dismiss()
                }

            } catch (e: Exception) {
                Log.e("MainActivityHelper", "Erro ao gerar imagem: ${e.message}", e)
                if (!context.isFinishing && !context.isDestroyed) {
                    Toast.makeText(context, "Erro ao gerar imagem: ${e.message}", Toast.LENGTH_SHORT).show()
                    bottomSheet.dismiss()
                }
            }
        }

        bottomSheet.setOnDismissListener {
            if (job.isActive) job.cancel()
        }

        try {
            if (!context.isFinishing && !context.isDestroyed) {
                bottomSheet.show()
            }
        } catch (e: WindowManager.BadTokenException) {
            Log.e("MainActivityHelper", "BadTokenException ao mostrar BottomSheet", e)
            Toast.makeText(context, getString(R.string.erro_ao_exibir_visualizacao), Toast.LENGTH_SHORT).show()
            job.cancel()
        } catch (e: Exception) {
            Log.e("MainActivityHelper", "Erro inesperado ao mostrar BottomSheet: ${e.message}", e)
            Toast.makeText(context, getString(R.string.erro_ao_exibir_visualizacao), Toast.LENGTH_SHORT).show()
            job.cancel()
        }
    }

    // 
    // GERAÇÃO DE IMAGEM DUPLA
    // 

    private fun gerarImagemDupla(
        userName: String,
        userPhotoUrl: String,
        userSpecialty: String,
        friendName: String,
        friendPhotoUrl: String,
        friendSpecialty: String
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background gradiente
        val gradientPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(
                    Color.parseColor("#0F2027"),
                    Color.parseColor("#203A43"),
                    Color.parseColor("#2C5364")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), gradientPaint)

        // Elementos decorativos
        val decorPaint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        decorPaint.color = Color.parseColor("#10FFFFFF")
        canvas.drawCircle(width * 0.15f, height * 0.12f, 300f, decorPaint)
        canvas.drawCircle(width * 0.85f, height * 0.88f, 350f, decorPaint)

        val linePaint = Paint().apply {
            color = Color.parseColor("#20FFFFFF")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }
        val path = Path().apply {
            moveTo(0f, height * 0.3f)
            quadTo(width * 0.5f, height * 0.25f, width.toFloat(), height * 0.3f)
        }
        canvas.drawPath(path, linePaint)

        // Três círculos interconectados
        val centerX = width / 2f
        var currentY = 200f
        val circleRadius = 150f
        val spacing = 50f

        val leftCircleX = centerX - circleRadius - spacing
        val centerCircleX = centerX
        val rightCircleX = centerX + circleRadius + spacing
        val circleY = currentY + circleRadius

        // Sombras
        val shadowPaint = Paint().apply {
            color = Color.parseColor("#40000000")
            maskFilter = BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL)
            isAntiAlias = true
        }
        canvas.drawCircle(leftCircleX, circleY + 10, circleRadius, shadowPaint)
        canvas.drawCircle(centerCircleX, circleY + 10, circleRadius, shadowPaint)
        canvas.drawCircle(rightCircleX, circleY + 10, circleRadius, shadowPaint)

        val circlePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }

        // Círculo esquerdo — foto do usuário
        circlePaint.color = Color.WHITE
        canvas.drawCircle(leftCircleX, circleY, circleRadius, circlePaint)
        desenharFotoCircular(canvas, userPhotoUrl, leftCircleX, circleY, circleRadius, userName)

        val borderPaint = Paint().apply {
            color = Color.parseColor("#4CAF50")
            style = Paint.Style.STROKE
            strokeWidth = 8f
            isAntiAlias = true
        }
        canvas.drawCircle(leftCircleX, circleY, circleRadius, borderPaint)

        // Círculo centro — ícone do app
        circlePaint.color = Color.parseColor("#1E88E5")
        canvas.drawCircle(centerCircleX, circleY, circleRadius, circlePaint)
        desenharIconeApp(canvas, centerCircleX, circleY, circleRadius)
        // Borda centro — mesma cor que as outras (verde)
        borderPaint.color = Color.parseColor("#4CAF50")
        canvas.drawCircle(centerCircleX, circleY, circleRadius, borderPaint)

        // Círculo direito — foto do amigo
        circlePaint.color = Color.WHITE
        canvas.drawCircle(rightCircleX, circleY, circleRadius, circlePaint)
        desenharFotoCircular(canvas, friendPhotoUrl, rightCircleX, circleY, circleRadius, friendName)
        borderPaint.color = Color.parseColor("#4CAF50")
        canvas.drawCircle(rightCircleX, circleY, circleRadius, borderPaint)

        currentY += circleRadius * 2 + 100

        // Nomes
        val namePaint = Paint().apply {
            color = Color.WHITE
            textSize = 48f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val primeiroNomeUser = userName.trim().split(" ").firstOrNull() ?: userName
        val primeiroNomeFriend = friendName.trim().split(" ").firstOrNull() ?: friendName
        canvas.drawText("$primeiroNomeUser e $primeiroNomeFriend", centerX, currentY, namePaint)
        currentY += 80f

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Recomendam", centerX, currentY, titlePaint)
        currentY += 80f

        val appNamePaint = Paint().apply {
            color = Color.parseColor("#4CAF50")
            textSize = 52f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val appName = context.getString(R.string.app_name)
        canvas.drawText(appName, centerX, currentY, appNamePaint)
        currentY += 120f

        val dividerPaint = Paint().apply {
            color = Color.parseColor("#40FFFFFF")
            strokeWidth = 3f
        }
        canvas.drawLine(centerX - 300f, currentY, centerX + 300f, currentY, dividerPaint)
        currentY += 80f

        // Apenas 2 frases de neuro-comportamento
        val benefitPaint = Paint().apply {
            color = Color.parseColor("#CFD8DC")
            textSize = 32f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Mais de 600 professores já poupam horas por semana.", centerX, currentY, benefitPaint)
        currentY += 60f
        canvas.drawText("Quem experimenta, não volta ao papel.", centerX, currentY, benefitPaint)
        currentY += 140f

        // QR Code — sem botão verde por cima
        val qrPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val qrSize = 220f
        canvas.drawRoundRect(
            centerX - qrSize / 2, currentY,
            centerX + qrSize / 2, currentY + qrSize,
            20f, 20f, qrPaint
        )
        val qrTextPaint = Paint().apply {
            color = Color.parseColor("#B0BEC5")
            textSize = 26f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Escaneie para baixar", centerX, currentY + qrSize + 50f, qrTextPaint)

        return bitmap
    }

    // 
    // GERAÇÃO DE IMAGEM INDIVIDUAL
    // 

    private fun gerarImagemProfissional(
        userName: String,
        userPhotoUrl: String,
        userSpecialty: String
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background
        val gradientPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(
                    Color.parseColor("#0F2027"),
                    Color.parseColor("#203A43"),
                    Color.parseColor("#2C5364")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), gradientPaint)

        val decorPaint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        decorPaint.color = Color.parseColor("#10FFFFFF")
        canvas.drawCircle(width * 0.15f, height * 0.12f, 300f, decorPaint)
        canvas.drawCircle(width * 0.85f, height * 0.88f, 350f, decorPaint)

        val linePaint = Paint().apply {
            color = Color.parseColor("#20FFFFFF")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }
        val path = Path().apply {
            moveTo(0f, height * 0.3f)
            quadTo(width * 0.5f, height * 0.25f, width.toFloat(), height * 0.3f)
        }
        canvas.drawPath(path, linePaint)

        val centerX = width / 2f
        var currentY = 200f
        val circleRadius = 180f
        val overlapDistance = 60f

        val leftCircleX = centerX - circleRadius + overlapDistance
        val leftCircleY = currentY + circleRadius
        val rightCircleX = centerX + circleRadius - overlapDistance
        val rightCircleY = currentY + circleRadius

        val shadowPaint = Paint().apply {
            color = Color.parseColor("#40000000")
            maskFilter = BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL)
            isAntiAlias = true
        }
        canvas.drawCircle(leftCircleX, leftCircleY + 10, circleRadius, shadowPaint)
        canvas.drawCircle(rightCircleX, rightCircleY + 10, circleRadius, shadowPaint)

        val circlePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }

        // Círculo esquerdo — foto do usuário
        circlePaint.color = Color.WHITE
        canvas.drawCircle(leftCircleX, leftCircleY, circleRadius, circlePaint)

        val userPhotoBitmap = if (userPhotoUrl.isNotEmpty()) {
            try { Picasso.get().load(userPhotoUrl).get() } catch (e: Exception) { null }
        } else null

        if (userPhotoBitmap != null) {
            val photoCircle = Bitmap.createBitmap(
                (circleRadius * 2 - 20).toInt(),
                (circleRadius * 2 - 20).toInt(),
                Bitmap.Config.ARGB_8888
            )
            val photoCanvas = Canvas(photoCircle)
            val photoPath = Path().apply {
                addCircle(circleRadius - 10, circleRadius - 10, circleRadius - 10, Path.Direction.CW)
            }
            photoCanvas.clipPath(photoPath)
            val scaledPhoto = Bitmap.createScaledBitmap(
                userPhotoBitmap,
                (circleRadius * 2 - 20).toInt(),
                (circleRadius * 2 - 20).toInt(),
                true
            )
            photoCanvas.drawBitmap(scaledPhoto, 0f, 0f, null)
            canvas.drawBitmap(photoCircle, leftCircleX - circleRadius + 10, leftCircleY - circleRadius + 10, null)
        } else {
            val placeholderPaint = Paint().apply {
                color = Color.parseColor("#E0E0E0")
                textSize = 80f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val initial = userName.firstOrNull()?.toString() ?: "P"
            canvas.drawText(initial.uppercase(), leftCircleX, leftCircleY + 30, placeholderPaint)
        }

        val borderPaint = Paint().apply {
            color = Color.parseColor("#4CAF50")
            style = Paint.Style.STROKE
            strokeWidth = 8f
            isAntiAlias = true
        }
        canvas.drawCircle(leftCircleX, leftCircleY, circleRadius, borderPaint)

        // Círculo direito — ícone do app
        circlePaint.color = Color.parseColor("#1E88E5")
        canvas.drawCircle(rightCircleX, rightCircleY, circleRadius, circlePaint)

        try {
            val appIcon = context.packageManager.getApplicationIcon(context.packageName)
            val iconBitmap = drawableToBitmap(appIcon)
            val iconSize = (circleRadius * 1.3f).toInt()
            val scaledIcon = Bitmap.createScaledBitmap(iconBitmap, iconSize, iconSize, true)
            canvas.drawBitmap(scaledIcon, rightCircleX - iconSize / 2, rightCircleY - iconSize / 2, null)
        } catch (e: Exception) {
            val iconPaint = Paint().apply {
                color = Color.WHITE
                textSize = 120f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("P", rightCircleX, rightCircleY + 40, iconPaint)
        }

        // Borda direita — mesma cor que a esquerda (verde)
        borderPaint.color = Color.parseColor("#4CAF50")
        canvas.drawCircle(rightCircleX, rightCircleY, circleRadius, borderPaint)

        currentY += circleRadius * 2 + 100

        // Nome
        val namePaint = Paint().apply {
            color = Color.WHITE
            textSize = 56f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Prof. $userName", centerX, currentY, namePaint)
        currentY += 80f

        // Especialidade
        if (userSpecialty.isNotEmpty()) {
            val specialtyPaint = Paint().apply {
                color = Color.parseColor("#B0BEC5")
                textSize = 32f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText(userSpecialty, centerX, currentY, specialtyPaint)
            currentY += 100f
        } else {
            currentY += 60f
        }

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 48f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Recomenda", centerX, currentY, titlePaint)
        currentY += 80f

        val appNamePaint = Paint().apply {
            color = Color.parseColor("#4CAF50")
            textSize = 52f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val appName = context.getString(R.string.app_name)
        canvas.drawText(appName, centerX, currentY, appNamePaint)
        currentY += 120f

        val dividerPaint = Paint().apply {
            color = Color.parseColor("#40FFFFFF")
            strokeWidth = 3f
        }
        canvas.drawLine(centerX - 300f, currentY, centerX + 300f, currentY, dividerPaint)
        currentY += 80f

        // Apenas 2 frases de neuro-comportamento — sem listas nem bullets
        val benefitPaint = Paint().apply {
            color = Color.parseColor("#CFD8DC")
            textSize = 32f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Mais de 600 professores já poupam horas por semana.", centerX, currentY, benefitPaint)
        currentY += 60f
        canvas.drawText("Quem experimenta, não volta ao papel.", centerX, currentY, benefitPaint)
        currentY += 140f

        // QR Code — sem botão verde por cima
        val qrPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val qrSize = 220f
        canvas.drawRoundRect(
            centerX - qrSize / 2, currentY,
            centerX + qrSize / 2, currentY + qrSize,
            20f, 20f, qrPaint
        )
        val qrTextPaint = Paint().apply {
            color = Color.parseColor("#B0BEC5")
            textSize = 26f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Escaneie para baixar", centerX, currentY + qrSize + 50f, qrTextPaint)

        return bitmap
    }

    // 
    // UTILITÁRIOS DE IMAGEM
    // 

    private fun desenharFotoCircular(
        canvas: Canvas,
        photoUrl: String,
        centerX: Float,
        centerY: Float,
        radius: Float,
        fallbackName: String
    ) {
        val photoBitmap = if (photoUrl.isNotEmpty()) {
            try { Picasso.get().load(photoUrl).get() } catch (e: Exception) { null }
        } else null

        if (photoBitmap != null) {
            val photoCircle = Bitmap.createBitmap(
                (radius * 2 - 20).toInt(),
                (radius * 2 - 20).toInt(),
                Bitmap.Config.ARGB_8888
            )
            val photoCanvas = Canvas(photoCircle)
            val photoPath = Path().apply {
                addCircle(radius - 10, radius - 10, radius - 10, Path.Direction.CW)
            }
            photoCanvas.clipPath(photoPath)
            val scaledPhoto = Bitmap.createScaledBitmap(
                photoBitmap,
                (radius * 2 - 20).toInt(),
                (radius * 2 - 20).toInt(),
                true
            )
            photoCanvas.drawBitmap(scaledPhoto, 0f, 0f, null)
            canvas.drawBitmap(photoCircle, centerX - radius + 10, centerY - radius + 10, null)
        } else {
            val placeholderPaint = Paint().apply {
                color = Color.parseColor("#E0E0E0")
                textSize = 70f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val initial = fallbackName.firstOrNull()?.toString() ?: "P"
            canvas.drawText(initial.uppercase(), centerX, centerY + 25, placeholderPaint)
        }
    }

    private fun desenharIconeApp(canvas: Canvas, centerX: Float, centerY: Float, radius: Float) {
        try {
            val appIcon = context.packageManager.getApplicationIcon(context.packageName)
            val iconBitmap = drawableToBitmap(appIcon)
            val iconSize = (radius * 1.3f).toInt()
            val scaledIcon = Bitmap.createScaledBitmap(iconBitmap, iconSize, iconSize, true)
            canvas.drawBitmap(scaledIcon, centerX - iconSize / 2, centerY - iconSize / 2, null)
        } catch (e: Exception) {
            val iconPaint = Paint().apply {
                color = Color.WHITE
                textSize = 100f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("P", centerX, centerY + 35, iconPaint)
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable) return drawable.bitmap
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

    // 
    // COMPARTILHAR IMAGEM
    // 

    private fun compartilharImagem(bitmap: Bitmap, userName: String, friendName: String? = null) {
        try {
            val imageUri = salvarImagemTemporaria(bitmap)
            if (imageUri != null) {
                val shareIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, imageUri)

                    val appName = context.getString(R.string.app_name)
                    val primeiroNomeUser = userName.trim().split(" ").firstOrNull() ?: userName

                    val textoCompartilhamento = if (friendName != null) {
                        val primeiroNomeFriend = friendName.trim().split(" ").firstOrNull() ?: friendName
                        """
$primeiroNomeUser e $primeiroNomeFriend usam o $appName — e os resultados falam por si.

Mais de 600 professores já organizam as suas turmas em menos de 2 minutos por dia.

Baixe agora: https://play.google.com/store/apps/details?id=${context.packageName}
                        """.trimIndent()
                    } else {
                        """
Prof. $primeiroNomeUser usa o $appName — e os resultados falam por si.

Mais de 600 professores já organizam as suas turmas em menos de 2 minutos por dia.

Baixe agora: https://play.google.com/store/apps/details?id=${context.packageName}
                        """.trimIndent()
                    }

                    putExtra(Intent.EXTRA_TEXT, textoCompartilhamento)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartilhar Recomendação"))
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Erro ao compartilhar: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun registrarPartilhaFirebase() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val userId = user.uid
        val shareRef = FirebaseDatabase.getInstance().getReference("partilhas").child(userId)

        shareRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val atual = currentData.getValue(Long::class.java) ?: 0L
                currentData.value = atual + 1
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (error != null) {
                    Log.e("Firebase", "Erro na transação RealtimeDB", error.toException())
                } else if (committed) {
                    Log.d("Firebase", "Partilha incrementada com sucesso no RealtimeDB")
                }
            }
        })
    }

    private fun salvarImagemTemporaria(bitmap: Bitmap): Uri? {
        return try {
            val fileName = "recomendacao_${System.currentTimeMillis()}.png"
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
            }
            val uri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues
            )
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                }
            }
            uri
        } catch (e: Exception) {
            null
        }
    }
}

// 
// WORKER — ENVIO DE DADOS PENDENTES
// 

class ConnectivityCheckWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val action = inputData.getString("action") ?: return Result.failure()
        return try {
            if (hasRealInternetConnection()) {
                sendSurveyDataToFirebase(action)
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun hasRealInternetConnection(): Boolean {
        return try {
            val connection = URL("https://www.google.com").openConnection() as java.net.HttpURLConnection
            connection.setRequestProperty("User-Agent", "Test")
            connection.setRequestProperty("Connection", "close")
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.connect()
            connection.responseCode == 200
        } catch (e: IOException) {
            false
        }
    }

    private fun sendSurveyDataToFirebase(action: String) {
        val realtimeDatabase = FirebaseDatabase.getInstance()
        val surveyRef = realtimeDatabase.getReference("survey_responses")
        val deviceId = getDeviceId()
        val userId = FirebaseAuth.getInstance().currentUser?.uid
        val timestamp = System.currentTimeMillis()
        val dateString = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        val surveyData = hashMapOf(
            "deviceId" to deviceId,
            "userId" to (userId ?: "anonymous"),
            "action" to action,
            "timestamp" to timestamp,
            "date" to dateString,
            "surveyDate" to "2026-08-30",
            "sentViaWorker" to true
        )

        val responseKey = surveyRef.push().key ?: UUID.randomUUID().toString()
        surveyRef.child(responseKey).setValue(surveyData)
    }

    private fun getDeviceId(): String {
        val prefs = applicationContext.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        var deviceId = prefs.getString("deviceId", null)
        if (deviceId.isNullOrEmpty()) {
            deviceId = UUID.randomUUID().toString()
            prefs.edit().putString("deviceId", deviceId).apply()
        }
        return deviceId
    }
}