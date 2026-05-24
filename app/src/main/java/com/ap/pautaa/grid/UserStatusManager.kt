package com.ap.pautaa.grid

import com.ap.pautaa.R
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

class UserStatusManager(private val context: Context) {

    companion object {
        private const val PREF_NAME = "user_preferences"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_ID = "user_id"
    }

    private val sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()

    /**
     * Verifica se o usuário está logado
     * Prioriza Firebase (se online), senão usa cache do SharedPreferences
     */
    fun isUserLoggedIn(): Boolean {
        val firebaseUser = firebaseAuth.currentUser

        return if (firebaseUser != null) {
            // Usuário logado no Firebase - salva no cache para uso offline
            saveUserDataToCache(
                displayName = firebaseUser.displayName,
                email = firebaseUser.email,
                uid = firebaseUser.uid
            )
            true
        } else {
            // Verifica no cache (útil para modo offline)
            sharedPreferences.getBoolean(KEY_IS_LOGGED_IN, false)
        }
    }

    /**
     * Salva dados do usuário no cache local (SharedPreferences)
     */
    private fun saveUserDataToCache(displayName: String?, email: String?, uid: String) {
        sharedPreferences.edit().apply {
            putBoolean(KEY_IS_LOGGED_IN, true)
            putString(KEY_USER_NAME, displayName ?: email?.split("@")?.get(0) ?: "Usuário")
            putString(KEY_USER_EMAIL, email ?: "")
            putString(KEY_USER_ID, uid)
            apply()
        }
    }

    /**
     * Obtém o nome do usuário logado (MEU nome)
     */
    fun getUserName(): String {
        val firebaseUser = firebaseAuth.currentUser

        return if (firebaseUser != null) {
            firebaseUser.displayName
                ?: firebaseUser.email?.split("@")?.get(0)
                ?: "Usuário"
        } else {
            // Busca do cache (modo offline)
            sharedPreferences.getString(KEY_USER_NAME, "Usuário") ?: "Usuário"
        }
    }

    /**
     * Obtém o email do usuário
     */
    fun getUserEmail(): String {
        val firebaseUser = firebaseAuth.currentUser

        return if (firebaseUser != null) {
            firebaseUser.email ?: ""
        } else {
            sharedPreferences.getString(KEY_USER_EMAIL, "") ?: ""
        }
    }

    /**
     * Obtém o ID do usuário logado (MEU ID)
     */
    fun getUserId(): String {
        val firebaseUser = firebaseAuth.currentUser

        return if (firebaseUser != null) {
            firebaseUser.uid
        } else {
            sharedPreferences.getString(KEY_USER_ID, "") ?: ""
        }
    }

    /**
     * Verifica se está visualizando o próprio perfil ou de um amigo
     */
    fun isViewingOwnProfile(viewingUserId: String?): Boolean {
        if (viewingUserId.isNullOrEmpty()) return true
        return getUserId() == viewingUserId
    }

    /**
     * Verifica se está usando dados em cache (offline)
     */
    fun isUsingOfflineData(): Boolean {
        return firebaseAuth.currentUser == null &&
                sharedPreferences.getBoolean(KEY_IS_LOGGED_IN, false)
    }

    /**
     * Configura a UI do card "Tem conta" baseado no status de login
     *
     * @param friendId ID do amigo sendo visualizado (null = meu perfil)
     * @param friendName Nome do amigo sendo visualizado (null = meu perfil)
     */
    fun setupTemContaCard(
        cardLayout: LinearLayout,
        iconImageView: ImageView,
        valueTextView: TextView,
        labelTextView: TextView,
        friendId: String? = null,
        friendName: String? = null
    ) {
        val isOwnProfile = isViewingOwnProfile(friendId)

        if (isUserLoggedIn()) {
            // Usuário logado (online ou offline) - remove tint e mostra colorido
            iconImageView.imageTintList = null
            cardLayout.alpha = 1f

            // Adiciona animação de entrada suave
            animateCardEntry(cardLayout)

            // Adiciona efeito de clique
            cardLayout.setOnClickListener {
                animateClick(it)
                if (isOwnProfile) {
                    // Mensagem para MEU perfil
                    showCongratulationsMessage(cardLayout, getUserName(), true)
                } else {
                    // Mensagem para perfil do AMIGO
                    showCongratulationsMessage(cardLayout, friendName ?: "Este professor", false)
                }
            }

            // Adiciona efeito visual de hover
            addHoverEffect(cardLayout)

            // Mostra indicador sutil se estiver offline
            if (isUsingOfflineData()) {
                showOfflineIndicator(cardLayout)
            }

        } else {
            // Usuário não logado - mantém cinza e desabilitado
            iconImageView.imageTintList = ContextCompat.getColorStateList(
                context,
                R.color.color_text_secondary
            )

            cardLayout.setOnClickListener(null) // Remove clique

            // Reduz opacidade para indicar desabilitado
            cardLayout.alpha = 0.7f
        }
    }

    /**
     * Animação de entrada suave do card
     */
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

    /**
     * Animação de clique com feedback tátil
     */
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

    /**
     * Adiciona efeito de hover visual
     */
    private fun addHoverEffect(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(0.98f)
                        .scaleY(0.98f)
                        .setDuration(100)
                        .start()
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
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

    /**
     * Mostra mensagem de parabéns engajadora
     * @param isOwnProfile true = meu perfil, false = perfil do amigo
     */
    private fun showCongratulationsMessage(view: View, userName: String, isOwnProfile: Boolean) {
        val messages = if (isOwnProfile) {
            // Mensagens para MEU perfil
            listOf(
                "Parabéns, $userName! Você está ativo!",
                "Incrível, $userName! Continue assim!",
                "Você está arrasando, $userName!",
                "Mandou bem, $userName! Siga em frente!",
                "Excelente, $userName! Você é demais!"
            )
        } else {
            // Mensagens para perfil do AMIGO
            listOf(
                " $userName também se juntou a milhares de professores!",
                " $userName também faz parte da comunidade de professores!",
                " $userName também está conectado com milhares de educadores!",
                " $userName também integra uma rede de milhares de professores!",
                " $userName também é parte de uma grande comunidade educativa!"
            )
        }

        val randomMessage = messages.random()

        val snackbar = Snackbar.make(view, randomMessage, Snackbar.LENGTH_SHORT)

        // Customiza o Snackbar para ficar mais bonito
        val snackbarView = snackbar.view
        val backgroundColor = if (isOwnProfile) "#4CAF50" else "#2196F3"
        snackbarView.setBackgroundColor(Color.parseColor(backgroundColor))

        val textView = snackbarView.findViewById<TextView>(
            com.google.android.material.R.id.snackbar_text
        )
        textView.textSize = 14f
        textView.setTextColor(Color.WHITE)

        snackbar.show()

        // Adiciona animação de celebração
        createCelebrationEffect(view)
    }

    /**
     * Efeito de celebração sutil
     */
    private fun createCelebrationEffect(view: View) {
        // Pulsa levemente o card
        val pulseAnimator = ObjectAnimator.ofFloat(view, "alpha", 1f, 0.85f, 1f)
        pulseAnimator.duration = 300
        pulseAnimator.repeatCount = 2
        pulseAnimator.start()
    }

    /**
     * Mostra indicador discreto de modo offline
     */
    private fun showOfflineIndicator(view: View) {
        val snackbar = Snackbar.make(
            view,
            "Modo offline - usando dados salvos",
            Snackbar.LENGTH_SHORT
        )

        val snackbarView = snackbar.view
        snackbarView.setBackgroundColor(Color.parseColor("#607D8B"))

        val textView = snackbarView.findViewById<TextView>(
            com.google.android.material.R.id.snackbar_text
        )
        textView.textSize = 12f
        textView.setTextColor(Color.WHITE)

        snackbar.show()
    }

    /**
     * Limpa o cache do usuário (logout completo)
     */
    fun clearCache() {
        sharedPreferences.edit().apply {
            putBoolean(KEY_IS_LOGGED_IN, false)
            remove(KEY_USER_NAME)
            remove(KEY_USER_EMAIL)
            remove(KEY_USER_ID)
            apply()
        }
    }
}