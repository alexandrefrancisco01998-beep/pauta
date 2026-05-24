package com.ap.pautaa.sala

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso
import java.text.SimpleDateFormat
import java.util.*

class MembrosAdapter(
    private val membros: List<Membro>,
    private val isUserCriador: () -> Boolean,
    private val criadorId: () -> String?,
    private val currentUserId: String,
    private val onMembroClick: (Membro) -> Unit
) : RecyclerView.Adapter<MembrosAdapter.MembroViewHolder>() {

    private val borderColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION = 15 * 60 * 1000L // 15 minutos

    inner class MembroViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgFoto: ShapeableImageView = view.findViewById(R.id.imgMembroFoto)
        val txtNome: TextView = view.findViewById(R.id.txtMembroNome)
        val txtEmail: TextView = view.findViewById(R.id.txtMembroEmail)
        val txtCargo: TextView = view.findViewById(R.id.txtMembroCargo)
        val txtDataEntrada: TextView = view.findViewById(R.id.txtMembroDataEntrada)
        val txtLimiteDisciplinas: TextView = view.findViewById(R.id.limi)
        val badgeCriador: ImageView = view.findViewById(R.id.badgeCriador)
        val indicadorGerenciar: View = view.findViewById(R.id.indicadorGerenciar)

        private val prefs = view.context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(membro: Membro) {
            val context = itemView.context

            // Nome
            txtNome.text = membro.nome

            // Badge de Criador
            badgeCriador.visibility =
                if (membro.userId == criadorId()) View.VISIBLE else View.GONE

            // Email
            if (membro.email.isNotBlank()) {
                txtEmail.text = membro.email
                txtEmail.visibility = View.VISIBLE
            } else {
                txtEmail.visibility = View.GONE
            }

            // Cargo
            val cargoDisplay = when (membro.cargo.lowercase()) {
                "admin" -> "Admin"
                "professor" -> "Professor"
                "membro" -> "Membro"
                else -> membro.cargo.replaceFirstChar { it.uppercase() }
            }
            txtCargo.text = cargoDisplay

            when (membro.cargo.lowercase()) {
                "admin" -> {
                    txtCargo.setTextColor(context.getColor(R.color.color_text))
                    txtCargo.setBackgroundResource(R.drawable.pro_badge_backgroun)
                }
                else -> {
                    txtCargo.setTextColor(context.getColor(R.color.color_text))
                    txtCargo.setBackgroundResource(R.drawable.rounded_white_bg)
                }
            }

            // Data de entrada
            membro.dataEntrada?.let { timestamp ->
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                txtDataEntrada.text = "Entrou em ${sdf.format(timestamp.toDate())}"
            } ?: run {
                txtDataEntrada.text = "Data desconhecida"
            }

            // Limite de disciplinas
            if (membro.limiteDisciplinas != null) {
                txtLimiteDisciplinas.visibility = View.VISIBLE
                txtLimiteDisciplinas.text = "Limite: ${membro.limiteDisciplinas} disciplinas"
            } else {
                txtLimiteDisciplinas.visibility = View.GONE
            }

            // Indicador de gerenciamento
            val podeGerenciar = isUserCriador() && membro.userId != criadorId()
            indicadorGerenciar.visibility = if (podeGerenciar) View.VISIBLE else View.GONE

            // Foto
            if (!membro.fotoUrl.isNullOrBlank()) {
                Picasso.get()
                    .load(membro.fotoUrl)
                    .placeholder(R.drawable.profile_shannice)
                    .error(R.drawable.profile_shannice)
                    .fit()
                    .centerCrop()
                    .into(imgFoto)
            } else {
                imgFoto.setImageResource(R.drawable.profile_shannice)
            }

            // Borda PRO
            applyBorderWithCache(membro.userId, membro.email)

            // Click
            if (podeGerenciar) {
                itemView.setOnClickListener { onMembroClick(membro) }
                itemView.isClickable = true
                itemView.isFocusable = true
            } else {
                itemView.setOnClickListener(null)
                itemView.isClickable = false
                itemView.isFocusable = false
            }
        }

        private fun applyBorderWithCache(userId: String, email: String) {
            // 1. Cache em memoria
            val cachedColor = borderColorCache[userId]
            if (cachedColor != null) {
                setBorderColor(cachedColor)
                return
            }

            // 2. SharedPreferences
            val savedColor = prefs.getInt("${userId}_color", -1)
            val savedTimestamp = prefs.getLong("${userId}_timestamp", 0)
            if (savedColor != -1 && !isCacheExpired(savedTimestamp)) {
                borderColorCache[userId] = savedColor
                setBorderColor(savedColor)
                return
            }

            // 3. Rede — verifica PRO via pagantes_professores
            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) Color.parseColor("#A855F7") else Color.parseColor("#808080")

                borderColorCache[userId] = color

                prefs.edit()
                    .putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis())
                    .apply()

                setBorderColor(color)
            }
        }

        private fun setBorderColor(color: Int) {
            imgFoto.strokeColor = ColorStateList.valueOf(color)
        }

        private fun isCacheExpired(timestamp: Long): Boolean {
            return System.currentTimeMillis() - timestamp > CACHE_DURATION
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MembroViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_membro, parent, false)
        return MembroViewHolder(view)
    }

    override fun onBindViewHolder(holder: MembroViewHolder, position: Int) {
        holder.bind(membros[position])
    }

    override fun getItemCount() = membros.size

    fun clearCache(context: Context) {
        borderColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}