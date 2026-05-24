package com.ap.pautaa.sala

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso
import kotlin.text.ifEmpty

class SalaAdapter(
    private val salas: List<Sala>,
    private val onSalaLongClick: (Sala) -> Unit,
    private val onMembrosClick: (Sala) -> Unit,
    private val onAlunosClick: (Sala) -> Unit,
    private val onDisciplinasClick: (Sala) -> Unit
) : RecyclerView.Adapter<SalaAdapter.SalaViewHolder>() {

    private val borderColorCache = mutableMapOf<String, Int>()
    private val badgeColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION = 15 * 60 * 1000L // 15 minutos

    inner class SalaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgCriador: ShapeableImageView = view.findViewById(R.id.imgCriadorSala)
        val txtNome: TextView = view.findViewById(R.id.txtNomeSala)
        val txtClasse: TextView = view.findViewById(R.id.txtClasseSala)
        val txtCriador: TextView = view.findViewById(R.id.txtCriadorSala)
        val txtCategoria: TextView = view.findViewById(R.id.txtCategoria)
        val txtDescricao: TextView = view.findViewById(R.id.txtDescricaoSala)
        val txtMembros: TextView = view.findViewById(R.id.txtTotalMembros)
        val txtAtividade: TextView = view.findViewById(R.id.txtUltimaAtividade)
        val btnAlunos: AppCompatButton = view.findViewById(R.id.btnAlunosSala)
        val btnDisciplinas: AppCompatButton = view.findViewById(R.id.btnDisciplinasSala)
        val container: View = view.findViewById(R.id.containerSala)
        val badgeAdm: TextView = view.findViewById(R.id.badgeAdm)

        private val prefs = view.context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(sala: Sala) {
            // ===== TEXTOS =====
            txtNome.text = sala.nome

            if (sala.classe.isNotBlank()) {
                txtClasse.text = sala.classe
                txtClasse.visibility = View.VISIBLE
            } else {
                txtClasse.visibility = View.GONE
            }

            txtCriador.text = "Por: ${sala.criadorNome.ifEmpty { "Desconhecido" }}"
            txtCategoria.text = sala.categoria ?: "Geral"
            txtDescricao.text =
                if (sala.descricao.isNotBlank()) sala.descricao else "Sem descricao"
            txtMembros.text = "${sala.totalMembros} membros"
            txtAtividade.text = formatarUltimaAtividade(sala.ultimaAtividade.toDate().time)

            // ===== IMAGEM DO CRIADOR =====
            val fotoUrl = sala.criadorFoto
            if (!fotoUrl.isNullOrBlank()) {
                Picasso.get()
                    .load(fotoUrl)
                    .placeholder(R.drawable.profile_shannice)
                    .error(R.drawable.profile_shannice)
                    .fit()
                    .centerCrop()
                    .into(imgCriador)
            } else {
                imgCriador.setImageResource(R.drawable.profile_shannice)
            }

            // ===== BORDA E BADGE PRO =====
            applyProStyleWithCache(sala.criadorId, sala.criadorEmail)

            // ===== ACOES =====
            container.setOnLongClickListener {
                onSalaLongClick(sala)
                true
            }
            txtMembros.setOnClickListener {
                onMembrosClick(sala)
            }
            btnAlunos.setOnClickListener {
                onAlunosClick(sala)
            }
            btnDisciplinas.setOnClickListener {
                onDisciplinasClick(sala)
            }
        }

        private fun applyProStyleWithCache(userId: String, email: String) {
            // 1. Cache em memoria
            val cachedBorderColor = borderColorCache[userId]
            val cachedBadgeColor = badgeColorCache[userId]
            if (cachedBorderColor != null && cachedBadgeColor != null) {
                setBorderColor(cachedBorderColor)
                setBadgeColor(cachedBadgeColor)
                return
            }

            // 2. SharedPreferences
            val savedBorderColor = prefs.getInt("${userId}_color", -1)
            val savedBadgeColor = prefs.getInt("${userId}_badge", -1)
            val savedTimestamp = prefs.getLong("${userId}_timestamp", 0)
            if (savedBorderColor != -1 && savedBadgeColor != -1 && !isCacheExpired(savedTimestamp)) {
                borderColorCache[userId] = savedBorderColor
                badgeColorCache[userId] = savedBadgeColor
                setBorderColor(savedBorderColor)
                setBadgeColor(savedBadgeColor)
                return
            }

            // 3. Rede — verifica PRO via pagantes_professores
            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) Color.parseColor("#A855F7") else Color.parseColor("#808080")

                borderColorCache[userId] = color
                badgeColorCache[userId] = color

                prefs.edit()
                    .putInt("${userId}_color", color)
                    .putInt("${userId}_badge", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis())
                    .apply()

                setBorderColor(color)
                setBadgeColor(color)
            }
        }

        private fun setBorderColor(color: Int) {
            imgCriador.strokeColor = ColorStateList.valueOf(color)
        }

        private fun setBadgeColor(color: Int) {
            badgeAdm.setBackgroundColor(color)
        }

        private fun isCacheExpired(timestamp: Long): Boolean {
            return System.currentTimeMillis() - timestamp > CACHE_DURATION
        }

        private fun formatarUltimaAtividade(timestamp: Long): String {
            val agora = System.currentTimeMillis()
            val diferenca = agora - timestamp

            val minutos = diferenca / 60000
            val horas = diferenca / 3600000
            val dias = diferenca / 86400000

            return when {
                minutos < 1 -> "Agora"
                minutos < 60 -> "Ativo ha ${minutos}min"
                horas < 24 -> "Ativo ha ${horas}h"
                dias < 7 -> "Ativo ha ${dias}d"
                else -> "Inativo"
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SalaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sala, parent, false)
        return SalaViewHolder(view)
    }

    override fun onBindViewHolder(holder: SalaViewHolder, position: Int) {
        holder.bind(salas[position])
    }

    override fun getItemCount() = salas.size

    fun clearCache(context: Context) {
        borderColorCache.clear()
        badgeColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}