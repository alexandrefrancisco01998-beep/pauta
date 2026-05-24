package com.ap.pautaa.grid

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.ap.pautaa.R
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.*

class DiasConsecutivosManager(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("DIAS_CONSECUTIVOS_PREFS", Context.MODE_PRIVATE)

    private val database: FirebaseDatabase =
        FirebaseDatabase.getInstance("https://mapasepauta-default-rtdb.firebaseio.com")

    private val auth = FirebaseAuth.getInstance()

    companion object {
        private const val KEY_DIAS_CONSECUTIVOS = "dias_consecutivos"
        private const val KEY_ULTIMA_DATA = "ultima_data_acesso"
        private const val KEY_PENDENTE_SYNC = "pendente_sincronizacao"
        private const val KEY_PRIMEIRO_ACESSO = "primeiro_acesso_registrado"
        private const val DATE_FORMAT = "yyyy-MM-dd"
    }

    /**
     * Verifica e atualiza os dias consecutivos do usuário logado
     *  CORRIGIDO: Primeiro acesso não conta como dia 1
     * @return Número atual de dias consecutivos
     */
    fun verificarEAtualizarDias(): Int {
        val dataHoje = obterDataHoje()
        val ultimaData = prefs.getString(KEY_ULTIMA_DATA, null)
        val diasAtuais = prefs.getInt(KEY_DIAS_CONSECUTIVOS, 0)
        val primeiroAcessoRegistrado = prefs.getBoolean(KEY_PRIMEIRO_ACESSO, false)

        when {
            //  PRIMEIRO ACESSO - Apenas registra a data, NÃO conta
            !primeiroAcessoRegistrado -> {
                prefs.edit().apply {
                    putBoolean(KEY_PRIMEIRO_ACESSO, true)
                    putString(KEY_ULTIMA_DATA, dataHoje)
                    putInt(KEY_DIAS_CONSECUTIVOS, 0) // Começa em 0
                    apply()
                }
                android.util.Log.d("DiasConsecutivosManager", "Primeiro acesso registrado em $dataHoje - Sem contagem ainda")
                return 0
            }

            // Mesmo dia - não altera
            ultimaData == dataHoje -> {
                android.util.Log.d("DiasConsecutivosManager", " Mesmo dia - mantém: $diasAtuais dias")
                return diasAtuais
            }

            //  Dia consecutivo (diferença de 1 dia) - AGORA SIM conta
            ehDiaConsecutivo(ultimaData ?: dataHoje, dataHoje) -> {
                val novoTotal = diasAtuais + 1
                salvarDiasConsecutivos(novoTotal, dataHoje)
                android.util.Log.d("DiasConsecutivosManager", " Dia consecutivo! $diasAtuais → $novoTotal")
                return novoTotal
            }

            // Falhou - passou mais de 1 dia (24h) - ZERA
            else -> {
                salvarDiasConsecutivos(0, dataHoje)
                android.util.Log.d("DiasConsecutivosManager", " Sequência quebrada! Passou mais de 1 dia. Resetando para 0")
                return 0
            }
        }
    }

    /**
     * Salva os dias consecutivos localmente e marca para sincronização
     */
    private fun salvarDiasConsecutivos(dias: Int, data: String) {
        prefs.edit().apply {
            putInt(KEY_DIAS_CONSECUTIVOS, dias)
            putString(KEY_ULTIMA_DATA, data)
            putBoolean(KEY_PENDENTE_SYNC, true)
            apply()
        }

        android.util.Log.d("DiasConsecutivosManager", " Salvando localmente: $dias dias na data $data")

        // Tenta sincronizar imediatamente
        sincronizarComFirebase()
    }

    /**
     * Sincroniza os dados locais com o Firebase
     *  Usa caminho específico para cada usuário
     */
    fun sincronizarComFirebase() {
        val userId = auth.currentUser?.uid

        if (userId == null) {
            android.util.Log.w("DiasConsecutivosManager", " Usuário não autenticado")
            return
        }

        val pendente = prefs.getBoolean(KEY_PENDENTE_SYNC, false)
        if (!pendente) {
            android.util.Log.d("DiasConsecutivosManager", " Nada pendente para sincronizar")
            return
        }

        val dias = prefs.getInt(KEY_DIAS_CONSECUTIVOS, 0)
        val ultimaData = prefs.getString(KEY_ULTIMA_DATA, "") ?: ""

        val dadosSync = hashMapOf(
            "diasConsecutivos" to dias,
            "ultimaDataAcesso" to ultimaData,
            "ultimaAtualizacao" to System.currentTimeMillis()
        )

        android.util.Log.d("DiasConsecutivosManager", " Sincronizando para userId: $userId - $dias dias")

        //  Caminho específico para CADA usuário
        database.reference
            .child("users")
            .child(userId)
            .child("sequencia")
            .setValue(dadosSync)
            .addOnSuccessListener {
                prefs.edit().putBoolean(KEY_PENDENTE_SYNC, false).apply()
                android.util.Log.d("DiasConsecutivosManager", " Sincronizado com sucesso: $dias dias para userId: $userId")
            }
            .addOnFailureListener { exception ->
                android.util.Log.e("DiasConsecutivosManager", " Erro ao sincronizar userId $userId: ${exception.message}")
            }
    }

    /**
     *  NOVO: Busca dias consecutivos APENAS do usuário logado
     * Usa dados locais como fallback se Firebase falhar
     */
    fun getMyDiasConsecutivos(callback: (Int, String) -> Unit) {
        val userId = auth.currentUser?.uid

        if (userId == null) {
            android.util.Log.w("DiasConsecutivosManager", " Usuário não autenticado")
            callback(0, "0 dias")
            return
        }

        // Primeiro tenta Firebase
        database.reference
            .child("users")
            .child(userId)
            .child("sequencia")
            .child("diasConsecutivos")
            .get()
            .addOnSuccessListener { snapshot ->
                val diasFirebase = snapshot.getValue(Int::class.java)

                if (diasFirebase != null) {
                    // Tem no Firebase - usa esse valor
                    val textoFormatado = formatDiasConsecutivos(diasFirebase)
                    android.util.Log.d("DiasConsecutivosManager", " Meus dias do Firebase: $diasFirebase")
                    callback(diasFirebase, textoFormatado)
                } else {
                    // Não tem no Firebase - usa local e sincroniza
                    val diasLocal = obterDiasConsecutivos()
                    val textoFormatado = formatDiasConsecutivos(diasLocal)
                    android.util.Log.d("DiasConsecutivosManager", " Meus dias locais: $diasLocal (sincronizando...)")

                    // Sincroniza para o Firebase
                    sincronizarComFirebase()

                    callback(diasLocal, textoFormatado)
                }
            }
            .addOnFailureListener { error ->
                android.util.Log.e("DiasConsecutivosManager", " Erro ao buscar meus dados: ${error.message}")

                // Fallback para dados locais
                val diasLocal = obterDiasConsecutivos()
                val textoFormatado = formatDiasConsecutivos(diasLocal)
                callback(diasLocal, textoFormatado)
            }
    }

    /**
     * Verifica se o usuário tem dias consecutivos
     *  CORRIGIDO: Busca dados específicos de cada usuário SEM fallback local
     * @param userId ID do usuário a ser verificado
     * @param callback Retorna (temSequencia, quantidade, textoFormatado)
     */
    fun checkUserDiasConsecutivos(
        userId: String,
        callback: (Boolean, Int, String) -> Unit
    ) {
        android.util.Log.d("DiasConsecutivosManager", " Buscando dias consecutivos para userId: $userId")

        val diasRef = database.reference
            .child("users")
            .child(userId)
            .child("sequencia")

        diasRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                android.util.Log.d("DiasConsecutivosManager", " Snapshot para $userId: ${snapshot.exists()}")

                val dias = snapshot.child("diasConsecutivos")
                    .getValue(Int::class.java)

                //  REMOVIDO O FALLBACK - Cada usuário deve ter seus próprios dados no Firebase
                // Se não existir no Firebase = não tem sequência (0 dias)

                val quantidade = dias ?: 0
                val temSequencia = quantidade >= 1
                val textoFormatado = formatDiasConsecutivos(quantidade)

                android.util.Log.d("DiasConsecutivosManager", "Resultado para userId $userId: $quantidade dias (Firebase: ${snapshot.exists()})")
                callback(temSequencia, quantidade, textoFormatado)
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("DiasConsecutivosManager", "Erro ao buscar userId $userId: ${error.message}")
                callback(false, 0, "0 dias")
            }
        })
    }

    /**
     * Formata os dias consecutivos de forma amigável
     */
    private fun formatDiasConsecutivos(dias: Int): String {
        return when {
            dias == 0 -> "Começe hoje!"
            dias >= 365 -> {
                val anos = dias / 365
                val meses = (dias % 365) / 30
                if (meses > 0) "$anos anos $meses meses" else "$anos anos"
            }
            dias >= 30 -> {
                val meses = dias / 30
                val diasRestantes = dias % 30
                if (diasRestantes > 0) "$meses meses $diasRestantes dias" else "$meses meses"
            }
            dias >= 7 -> {
                val semanas = dias / 7
                val diasRestantes = dias % 7
                if (diasRestantes > 0) "$semanas semanas $diasRestantes dias" else "$semanas semanas"
            }
            else -> "$dias dias"
        }
    }

    /**
     * Configura o card de "Sequência" baseado nos dias consecutivos
     *  CORRIGIDO: Usa métodos diferentes para próprio perfil vs outros usuários
     */
    fun setupSequenciaCard(
        cardLayout: LinearLayout,
        iconImageView: ImageView,
        valueTextView: TextView,
        labelTextView: TextView,
        userId: String,
        userName: String? = null,
        isOwnProfile: Boolean = true
    ) {
        android.util.Log.d("DiasConsecutivosManager", "Setup card para userId: $userId (próprio perfil: $isOwnProfile)")

        //  CORREÇÃO: Verifica se é realmente SEU perfil
        val currentUserId = auth.currentUser?.uid
        val isReallyMyProfile = (userId == currentUserId)

        if (isReallyMyProfile) {
            // ===== É MEU PERFIL - Usa dados locais com fallback =====
            android.util.Log.d("DiasConsecutivosManager", " Configurando MEU perfil")

            // Atualiza a contagem primeiro
            verificarEAtualizarDias()
            sincronizarComFirebase()

            // Busca meus dados com fallback local
            getMyDiasConsecutivos { quantidade, textoFormatado ->
                if (quantidade >= 1) {
                    // TEM sequência (1+ dias)
                    iconImageView.imageTintList = null
                    cardLayout.alpha = 1f
                    valueTextView.text = textoFormatado
                    labelTextView.text = "Sequência"

                    animateCardEntry(cardLayout)

                    cardLayout.setOnClickListener {
                        animateClick(it)
                        showSequenciaMessage(cardLayout, "Você", quantidade, true)
                    }

                    addHoverEffect(cardLayout)
                    android.util.Log.d("DiasConsecutivosManager", "Meu card configurado: $quantidade dias")
                } else {
                    // SEM sequência ainda (dia 0 - primeiro acesso)
                    iconImageView.imageTintList = ContextCompat.getColorStateList(
                        context,
                        R.color.color_text_secondary
                    )
                    cardLayout.setOnClickListener {
                        animateClick(it)
                        showFirstDayMessage(cardLayout)
                    }
                    cardLayout.alpha = 0.7f
                    valueTextView.text = textoFormatado // "Começe hoje!"
                    labelTextView.text = "Sequência"
                    android.util.Log.d("DiasConsecutivosManager", " Primeiro dia - sequência começará amanhã")
                }
            }

        } else {
            // ===== É PERFIL DE OUTRO USUÁRIO - Só Firebase, sem fallback =====
            android.util.Log.d("DiasConsecutivosManager", "Configurando perfil de outro usuário: $userId")

            checkUserDiasConsecutivos(userId) { temSequencia, quantidade, textoFormatado ->
                if (temSequencia) {
                    // TEM sequência
                    iconImageView.imageTintList = null
                    cardLayout.alpha = 1f
                    valueTextView.text = textoFormatado
                    labelTextView.text = "Sequência"

                    animateCardEntry(cardLayout)

                    cardLayout.setOnClickListener {
                        animateClick(it)
                        showSequenciaMessage(cardLayout, userName ?: "Este usuário", quantidade, false)
                    }

                    addHoverEffect(cardLayout)
                    android.util.Log.d("DiasConsecutivosManager", "Card do outro usuário configurado: $quantidade dias")
                } else {
                    // SEM sequência
                    iconImageView.imageTintList = ContextCompat.getColorStateList(
                        context,
                        R.color.color_text_secondary
                    )
                    cardLayout.setOnClickListener(null)
                    cardLayout.alpha = 0.7f
                    valueTextView.text = "0 dias"
                    labelTextView.text = "Sequência"
                    android.util.Log.d("DiasConsecutivosManager", " Sem sequência para userId $userId")
                }
            }
        }
    }

    /**
     * Mostra mensagem apropriada baseando-se no perfil
     */
    private fun showSequenciaMessage(
        view: View,
        userName: String,
        quantidade: Int,
        isOwnProfile: Boolean
    ) {
        val textoFormatado = formatDiasConsecutivos(quantidade)

        val messages = if (isOwnProfile) {
            // Mensagens para MEU perfil
            listOf(
                " Incrível! Você está há $textoFormatado consecutivos!",
                " Parabéns pela disciplina! $textoFormatado de sequência!",
                " Continue assim! $textoFormatado sem parar!",
                " Foco total! $textoFormatado de dedicação!",
                " Você é imparável! $textoFormatado de sequência!"
            )
        } else {
            // Mensagens para perfil de OUTROS
            listOf(
                "$userName está há $textoFormatado consecutivos!",
                "$userName tem uma sequência de $textoFormatado!",
                "$userName não para! $textoFormatado de sequência!",
                "Dedicação de $userName: $textoFormatado!",
                "$userName é persistente! $textoFormatado!"
            )
        }

        val randomMessage = messages.random()

        val snackbar = Snackbar.make(view, randomMessage, Snackbar.LENGTH_LONG)

        // Customiza o Snackbar
        val snackbarView = snackbar.view
        val backgroundColor = if (isOwnProfile) "#FF6F00" else "#FF9800" // Laranja
        snackbarView.setBackgroundColor(Color.parseColor(backgroundColor))

        val textView = snackbarView.findViewById<TextView>(
            com.google.android.material.R.id.snackbar_text
        )
        textView.textSize = 14f
        textView.setTextColor(Color.WHITE)

        snackbar.show()

        // Animação de celebração
        createCelebrationEffect(view)
    }

    /**
     *  NOVA: Mensagem para primeiro dia (dia 0)
     */
    private fun showFirstDayMessage(view: View) {
        val messages = listOf(
            " Bem-vindo! Sua sequência começará amanhã quando você voltar!",
            " Primeiro passo dado! Volte amanhã para começar sua sequência!",
            " Ótimo começo! Retorne amanhã para iniciar sua contagem!",
            " Jornada iniciada! Sua sequência começa ao voltar amanhã!",
            "Primeiro acesso registrado! Volte amanhã para contar dia 1!"
        )

        val randomMessage = messages.random()

        val snackbar = Snackbar.make(view, randomMessage, Snackbar.LENGTH_LONG)

        val snackbarView = snackbar.view
        snackbarView.setBackgroundColor(Color.parseColor("#2196F3")) // Azul

        val textView = snackbarView.findViewById<TextView>(
            com.google.android.material.R.id.snackbar_text
        )
        textView.textSize = 14f
        textView.setTextColor(Color.WHITE)

        snackbar.show()
    }

    /**
     * Observa mudanças em tempo real nos dias consecutivos
     *  Caminho específico para cada usuário
     */
    fun observeUserDiasConsecutivos(
        userId: String,
        onUpdate: (Int, String) -> Unit
    ): ValueEventListener {
        android.util.Log.d("DiasConsecutivosManager", " Observando userId: $userId")

        val diasRef = database.reference
            .child("users")
            .child(userId)
            .child("sequencia")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val quantidade = snapshot.child("diasConsecutivos").getValue(Int::class.java) ?: 0
                val textoFormatado = formatDiasConsecutivos(quantidade)

                android.util.Log.d("DiasConsecutivosManager", " Update para userId $userId: $quantidade dias")
                onUpdate(quantidade, textoFormatado)
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("DiasConsecutivosManager", " Erro ao observar userId $userId: ${error.message}")
            }
        }

        diasRef.addValueEventListener(listener)
        return listener
    }

    /**
     * Remove o listener de observação
     */
    fun removeObserver(userId: String, listener: ValueEventListener) {
        database.reference
            .child("users")
            .child(userId)
            .child("sequencia")
            .removeEventListener(listener)

        android.util.Log.d("DiasConsecutivosManager", " Listener removido para userId: $userId")
    }

    // ============================================
    // ANIMAÇÕES
    // ============================================

    private fun animateCardEntry(view: View) {
        view.alpha = 0f
        view.scaleX = 0.8f
        view.scaleY = 0.8f

        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(500)
            .setInterpolator(OvershootInterpolator())
            .start()
    }

    private fun animateClick(view: View) {
        val scaleDown = ObjectAnimator.ofFloat(view, "scaleX", 1f, 0.95f)
        val scaleDownY = ObjectAnimator.ofFloat(view, "scaleY", 1f, 0.95f)
        scaleDown.duration = 100
        scaleDownY.duration = 100

        val scaleUp = ObjectAnimator.ofFloat(view, "scaleX", 0.95f, 1f)
        val scaleUpY = ObjectAnimator.ofFloat(view, "scaleY", 0.95f, 1f)
        scaleUp.duration = 100
        scaleUpY.duration = 100

        val animatorSet = AnimatorSet()
        animatorSet.play(scaleDown).with(scaleDownY)
        animatorSet.play(scaleUp).with(scaleUpY).after(scaleDown)
        animatorSet.start()
    }

    private fun addHoverEffect(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(0.98f)
                        .scaleY(0.98f)
                        .setDuration(100)
                        .start()
                }
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(100)
                        .start()
                }
            }
            false
        }
    }

    private fun createCelebrationEffect(view: View) {
        val pulseAnimator = ObjectAnimator.ofFloat(view, "alpha", 1f, 0.85f, 1f)
        pulseAnimator.duration = 300
        pulseAnimator.repeatCount = 2
        pulseAnimator.start()
    }

    // ============================================
    // UTILITÁRIOS
    // ============================================

    private fun obterDataHoje(): String {
        val sdf = SimpleDateFormat(DATE_FORMAT, Locale.getDefault())
        return sdf.format(Date())
    }

    /**
     * Verifica se a data é consecutiva (diferença EXATA de 1 dia)
     * Se passar mais de 24h (1 dia), zera a sequência
     */
    private fun ehDiaConsecutivo(dataAnterior: String, dataAtual: String): Boolean {
        return try {
            val sdf = SimpleDateFormat(DATE_FORMAT, Locale.getDefault())
            val dtAnterior = sdf.parse(dataAnterior) ?: return false
            val dtAtual = sdf.parse(dataAtual) ?: return false

            val diffMs = dtAtual.time - dtAnterior.time
            val diffDias = diffMs / (1000 * 60 * 60 * 24)

            // APENAS 1 dia de diferença é válido
            // Se for 2+ dias = passou 24h+ sem entrar = ZERA
            diffDias == 1L
        } catch (e: Exception) {
            android.util.Log.e("DiasConsecutivosManager", "Erro ao calcular dias consecutivos: ${e.message}")
            false
        }
    }

    fun obterDiasConsecutivos(): Int {
        return prefs.getInt(KEY_DIAS_CONSECUTIVOS, 0)
    }

    fun resetarDias() {
        prefs.edit().apply {
            putInt(KEY_DIAS_CONSECUTIVOS, 0)
            remove(KEY_ULTIMA_DATA)
            remove(KEY_PRIMEIRO_ACESSO) // Remove o registro de primeiro acesso também
            putBoolean(KEY_PENDENTE_SYNC, true)
            apply()
        }
        sincronizarComFirebase()
        android.util.Log.d("DiasConsecutivosManager", " Dias resetados - Próximo acesso será contado como primeiro")
    }
}