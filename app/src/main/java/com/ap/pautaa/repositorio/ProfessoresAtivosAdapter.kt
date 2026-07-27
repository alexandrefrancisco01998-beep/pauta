package com.ap.pautaa.repositorio

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso
import kotlin.math.abs

class ProfessoresAtivosAdapter(
    private val currentUserId: String?,
    private val onProfessorClick: (Professor, ShapeableImageView) -> Unit,
    private val onConectarClick: (Professor) -> Unit
) : ListAdapter<Professor, ProfessoresAtivosAdapter.AtivoViewHolder>(AtivosDiffCallback()) {

    companion object {
        private const val COLOR_ONLINE  = "#4CAF50"
        private const val COLOR_DEFAULT = "#BDBDBD"
        const val PAYLOAD_ONLINE = "ONLINE_PAYLOAD"
        const val PAYLOAD_FOLLOW = "follow_status_changed"
    }

    private val lastActiveCache = mutableMapOf<String, Long>()

    // FIX: set local para preservar estado de follow mesmo após submitList
    private val localFollowing = mutableSetOf<String>()

    // =========================================================================
    // FOLLOW STATUS — atualiza apenas o botão sem rebind completo
    // =========================================================================

    fun updateFollowStatus(professorId: String, isFollowing: Boolean) {
        if (isFollowing) localFollowing.add(professorId) else localFollowing.remove(professorId)
        val index = currentList.indexOfFirst { it.id == professorId }
        if (index != -1) notifyItemChanged(index, PAYLOAD_FOLLOW)
    }

    // =========================================================================
    // VIEW HOLDER
    // =========================================================================

    inner class AtivoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val imgAtivo:           ShapeableImageView = itemView.findViewById(R.id.img_ativo)
        private val viewAtivoIndicator: View               = itemView.findViewById(R.id.view_ativo_indicator)
        private val txtOnlineLabel:     TextView           = itemView.findViewById(R.id.txt_ativo_online_label)
        private val txtName:            TextView           = itemView.findViewById(R.id.txt_ativo_name)
        private val txtRole:            TextView           = itemView.findViewById(R.id.txt_ativo_role)
        private val txtBadge:           TextView           = itemView.findViewById(R.id.txt_ativo_badge)
        private val btnConectar:        TextView           = itemView.findViewById(R.id.btn_ativo_conectar)

        fun bind(professor: Professor) {
            bindAvatar(professor)
            bindOnlineState(professor)
            bindTexts(professor)
            bindBadge(professor)
            bindConectarButton(professor)
            bindClicks(professor)
        }

        //  Avatar
        private fun bindAvatar(professor: Professor) {
            val photoUrl = professor.photoUrl.trim()
            if (photoUrl.isNotEmpty() && isValidUrl(photoUrl)) {
                imgAtivo.scaleType = ImageView.ScaleType.CENTER_CROP
                imgAtivo.setImageDrawable(null)
                try {
                    Picasso.get()
                        .load(photoUrl)
                        .placeholder(R.drawable.ic_person)
                        .error(R.drawable.ic_person)
                        .fit()
                        .centerCrop()
                        .into(imgAtivo)
                } catch (e: Exception) {
                    showInitialAvatar(professor)
                }
            } else {
                showInitialAvatar(professor)
            }

            // Background PRO — usa UID em vez de email
            if (ProStatusChecker.isLoaded) {
                // Instantâneo — sem rede
                imgAtivo.setBackgroundResource(
                    if (ProStatusChecker.isPro(professor.id)) R.drawable.border_gradient
                    else R.drawable.profile_border
                )
            } else {
                // Fallback enquanto carrega
                ProStatusChecker.isPro(professor.id) { isPro ->
                    itemView.post {
                        imgAtivo.setBackgroundResource(
                            if (isPro) R.drawable.border_gradient
                            else R.drawable.profile_border
                        )
                    }
                }
            }
        }


        private fun showInitialAvatar(professor: Professor) {
            val inicial = professor.name.trim().firstOrNull()?.uppercaseChar() ?: '?'
            val cor = getAvatarColor(professor.name)
            imgAtivo.setImageDrawable(null)
            imgAtivo.scaleType = ImageView.ScaleType.FIT_XY
            imgAtivo.setImageDrawable(TextAvatarDrawable(inicial.toString(), cor))
        }

        private fun getAvatarColor(name: String): Int {
            val colors = listOf(
                Color.parseColor("#2ecc71"), // emerald
                Color.parseColor("#27ae60"), // nephritis
                Color.parseColor("#3498db"), // peter river
                Color.parseColor("#2980b9"), // belize hole
                Color.parseColor("#9b59b6"), // amethyst
                Color.parseColor("#8e44ad"), // wisteria
                Color.parseColor("#34495e"), // wet asphalt
                Color.parseColor("#2c3e50"), // midnight blue
                Color.parseColor("#f39c12"), // orange
                Color.parseColor("#e67e22"), // carrot
                Color.parseColor("#d35400"), // pumpkin
                Color.parseColor("#e74c3c"), // alizarin
                Color.parseColor("#c0392b"), // pomegranate
                Color.parseColor("#95a5a6"), // concrete
                Color.parseColor("#7f8c8d")  // asbestos
            )
            val index = abs(name.trim().hashCode()) % colors.size
            return colors[index]
        }

        //  Estado online

        fun bindOnlineState(professor: Professor) {
            val lastActiveMs = lastActiveCache[professor.id] ?: professor.lastActive

            if (professor.isOnline) {
                viewAtivoIndicator.visibility = View.VISIBLE
                txtOnlineLabel.text           = " Online"
                txtOnlineLabel.setTextColor(parseColor(COLOR_ONLINE))
                imgAtivo.strokeColor = ColorStateList.valueOf(parseColor(COLOR_ONLINE))
            } else {
                viewAtivoIndicator.visibility = View.GONE
                imgAtivo.strokeColor = ColorStateList.valueOf(parseColor(COLOR_DEFAULT))
                txtOnlineLabel.text = when {
                    lastActiveMs > 0L -> formatLastActive(lastActiveMs)
                    else              -> ""
                }
                txtOnlineLabel.setTextColor(parseColor("#888888"))
            }
        }

        //  Textos

        private fun bindTexts(professor: Professor) {
            txtName.text = professor.name.trim().take(30)
            txtRole.text = professor.role.ifEmpty { "Professor" }
        }

        //  Badge

        private fun bindBadge(professor: Professor) {
            // Oculta o badge inicialmente enquanto carrega
            txtBadge.visibility = View.INVISIBLE

            val db = com.google.firebase.database.FirebaseDatabase.getInstance()
            db.getReference("userPublicacoes")
                .child(professor.id)
                .addListenerForSingleValueEvent(object :
                    com.google.firebase.database.ValueEventListener {

                    override fun onDataChange(
                        snapshot: com.google.firebase.database.DataSnapshot
                    ) {
                        val totalLivros = snapshot.childrenCount.toInt()
                        if (totalLivros >= 5) {
                            txtBadge.text       = "Top Contribuidor"
                            txtBadge.visibility = View.VISIBLE
                        } else {
                            txtBadge.text       = ""
                            txtBadge.visibility = View.INVISIBLE
                        }
                    }

                    override fun onCancelled(
                        error: com.google.firebase.database.DatabaseError
                    ) {
                        txtBadge.visibility = View.INVISIBLE
                    }
                })
        }

        //  Botão SEGUIR / SEGUINDO

        fun bindConectarButton(professor: Professor) {
            val isOwnProfile = professor.id == currentUserId
            // FIX: verifica tanto o campo do modelo como o set local
            val isFollowing = professor.isFollowing || professor.id in localFollowing
            when {
                isOwnProfile -> {
                    btnConectar.visibility = View.INVISIBLE
                }
                isFollowing -> {
                    btnConectar.text       = "Seguindo"
                    btnConectar.isEnabled  = true
                    btnConectar.visibility = View.VISIBLE
                    btnConectar.setBackgroundResource(R.drawable.bg_follow_added)
                    btnConectar.setTextColor(itemView.context.getColor(R.color.color_text))
                }
                else -> {
                    btnConectar.text       = "Seguir"
                    btnConectar.isEnabled  = true
                    btnConectar.visibility = View.VISIBLE
                    btnConectar.setBackgroundResource(R.drawable.bg_follow)
                    btnConectar.setTextColor(itemView.context.getColor(R.color.color_text))
                }
            }
        }

        //  Cliques

        private fun bindClicks(professor: Professor) {
            itemView.setOnClickListener { onProfessorClick(professor, imgAtivo) }
            btnConectar.setOnClickListener {
                // FIX: verifica estado real (modelo + set local)
                val isFollowing = professor.isFollowing || professor.id in localFollowing
                if (isFollowing) {
                    onConectarClick(professor)
                } else {
                    btnConectar.text      = "A seguir..."
                    btnConectar.isEnabled = false
                    onConectarClick(professor)
                }
            }
        }

        //  Util 

        private fun isValidUrl(url: String) =
            url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true)

        private fun parseColor(hex: String) = try {
            Color.parseColor(hex)
        } catch (_: Exception) { Color.GRAY }
    }

    // =========================================================================
    // ADAPTER
    // =========================================================================

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AtivoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_professor_ativo, parent, false)
        return AtivoViewHolder(view)
    }

    override fun onBindViewHolder(holder: AtivoViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(holder: AtivoViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(holder, position, payloads)
            return
        }
        val changes = payloads.toSet()
        if (PAYLOAD_ONLINE in changes) holder.bindOnlineState(getItem(position))
        if (PAYLOAD_FOLLOW in changes) holder.bindConectarButton(getItem(position))
        // Se tiver os dois payloads juntos, ambos são tratados acima
    }

    fun updateOnlineStatus(userId: String, isOnline: Boolean, lastActiveMs: Long = 0L) {
        if (lastActiveMs > 0L) lastActiveCache[userId] = lastActiveMs
        val index = currentList.indexOfFirst { it.id == userId }
        if (index != -1) {
            currentList[index].isOnline = isOnline
            notifyItemChanged(index, PAYLOAD_ONLINE)
        }
    }

    // =========================================================================
    // DIFF
    // =========================================================================

    private class AtivosDiffCallback : DiffUtil.ItemCallback<Professor>() {
        override fun areItemsTheSame(oldItem: Professor, newItem: Professor) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Professor, newItem: Professor) =
            oldItem.isOnline    == newItem.isOnline    &&
                    oldItem.isFollowing == newItem.isFollowing &&
                    oldItem.name        == newItem.name        &&
                    oldItem.photoUrl    == newItem.photoUrl

        // FIX: payload granular para follow — evita rebind completo desnecessário
        override fun getChangePayload(oldItem: Professor, newItem: Professor): Any? {
            val changes = mutableSetOf<String>()
            if (oldItem.isOnline != newItem.isOnline) changes.add(PAYLOAD_ONLINE)
            if (oldItem.isFollowing != newItem.isFollowing) changes.add(PAYLOAD_FOLLOW)
            return if (changes.isNotEmpty()) changes else null
        }
    }
}

// =============================================================================
// UTILITÁRIO — "ativo há X"
// =============================================================================

fun formatLastActive(lastActiveMs: Long): String {
    val diff    = System.currentTimeMillis() - lastActiveMs
    val minutes = diff / 60_000L

    return when {
        minutes < 1    -> "agora mesmo"
        minutes < 60   -> "ativo há ${minutes}min"
        minutes < 120  -> {
            val mins = minutes % 60
            if (mins == 0L) "ativo há 1h" else "ativo há 1h ${mins}min"
        }
        minutes < 1440 -> "ativo há ${minutes / 60}h"
        else -> {
            val dias = minutes / 1440
            "ativo há $dias ${if (dias == 1L) "dia" else "dias"}"
        }
    }
}
