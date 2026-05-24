package com.ap.pautaa.grid


import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.ap.pautaa.R
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class PublicacaoManager(private val context: Context) {

    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()

    /**
     * Verifica se o usuário tem publicações
     * @param userId ID do usuário a ser verificado
     * @param callback Retorna (temPublicacoes, quantidade)
     */
    fun checkUserPublicacoes(userId: String, callback: (Boolean, Int) -> Unit) {
        val userPublicacoesRef = database.getReference("userPublicacoes").child(userId)

        userPublicacoesRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val quantidade = snapshot.childrenCount.toInt()
                val temPublicacoes = quantidade > 0

                android.util.Log.d("PublicacaoManager", "Usuário $userId tem $quantidade publicações")

                callback(temPublicacoes, quantidade)
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("PublicacaoManager", "Erro ao verificar publicações: ${error.message}")
                callback(false, 0)
            }
        })
    }

    /**
     * Configura o card de "Doador" baseado nas publicações do usuário
     * @param userId ID do usuário (null = usuário logado)
     * @param userName Nome do usuário para mensagens personalizadas
     */
    fun setupDoadorCard(
        cardLayout: LinearLayout,
        iconImageView: ImageView,
        valueTextView: TextView,
        labelTextView: TextView,
        userId: String,
        userName: String? = null,
        isOwnProfile: Boolean = true
    ) {
        // Busca dados das publicações
        checkUserPublicacoes(userId) { temPublicacoes, quantidade ->
            if (temPublicacoes) {
                // TEM publicações - remove tint e ativa
                iconImageView.imageTintList = null
                cardLayout.alpha = 1f

                // Atualiza o texto com a quantidade
                valueTextView.text = formatPublicacoesCount(quantidade)

                // Adiciona animação de entrada
                animateCardEntry(cardLayout)

                // Adiciona clique
                cardLayout.setOnClickListener {
                    animateClick(it)
                    showDoadorMessage(cardLayout, userName ?: "Este usuário", quantidade, isOwnProfile)
                }

                // Adiciona efeito hover
                addHoverEffect(cardLayout)

            } else {
                // NÃO TEM publicações - mantém cinza e desabilita
                iconImageView.imageTintList = ContextCompat.getColorStateList(
                    context, R.color.color_text_secondary
                )

                cardLayout.setOnClickListener(null)
                cardLayout.alpha = 0.7f

                // Mantém o texto padrão
                valueTextView.text = "0 Pb"
            }
        }
    }

    /**
     * Formata a contagem de publicações
     */
    private fun formatPublicacoesCount(count: Int): String {
        return when {
            count >= 1000 -> String.format("%.1fK Pb", count / 1000.0)
            else -> "$count Pb"
        }
    }

    /**
     * Mostra mensagem apropriada baseando-se no perfil
     */
    private fun showDoadorMessage(
        view: View,
        userName: String,
        quantidade: Int,
        isOwnProfile: Boolean
    ) {
        val messages = if (isOwnProfile) {
            // Mensagens para MEU perfil
            listOf(
                " Incrível, $userName! Você já compartilhou $quantidade materiais!",
                " Parabéns! Você é um doador com $quantidade publicações!",
                " Você já ajudou muitos colegas com seus $quantidade materiais!",
                " Continue compartilhando! Total de $quantidade publicações!",
                " Você está fazendo a diferença com $quantidade materiais!"
            )
        } else {
            // Mensagens para perfil de OUTROS
            listOf(
                " $userName compartilhou $quantidade materiais com a comunidade!",
                " $userName é um doador com $quantidade publicações!",
                " $userName já ajudou muitos colegas com seus $quantidade materiais!",
                " $userName contribui ativamente com $quantidade publicações!",
                " $userName compartilha conhecimento: $quantidade materiais!"
            )
        }

        val randomMessage = messages.random()

        val snackbar = Snackbar.make(view, randomMessage, Snackbar.LENGTH_SHORT)

        // Customiza o Snackbar
        val snackbarView = snackbar.view
        val backgroundColor = if (isOwnProfile) "#FF9800" else "#9C27B0"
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
     * Animação de entrada suave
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
     * Animação de clique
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
     * Efeito hover
     */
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

    /**
     * Efeito de celebração
     */
    private fun createCelebrationEffect(view: View) {
        val pulseAnimator = ObjectAnimator.ofFloat(view, "alpha", 1f, 0.85f, 1f)
        pulseAnimator.duration = 300
        pulseAnimator.repeatCount = 2
        pulseAnimator.start()
    }

    /**
     * Observa mudanças em tempo real nas publicações
     */
    fun observeUserPublicacoes(
        userId: String,
        onUpdate: (Int) -> Unit
    ): ValueEventListener {
        val userPublicacoesRef = database.getReference("userPublicacoes").child(userId)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val quantidade = snapshot.childrenCount.toInt()
                onUpdate(quantidade)
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("PublicacaoManager", "Erro ao observar publicações: ${error.message}")
            }
        }

        userPublicacoesRef.addValueEventListener(listener)
        return listener
    }

    /**
     * Remove o listener de observação
     */
    fun removeObserver(userId: String, listener: ValueEventListener) {
        database.getReference("userPublicacoes")
            .child(userId)
            .removeEventListener(listener)
    }
}




