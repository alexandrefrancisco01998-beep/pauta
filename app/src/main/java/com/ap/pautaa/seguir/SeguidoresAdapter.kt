package com.ap.pautaa.seguir

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso

class SeguidoresAdapter(
    private val seguidoresList: MutableList<Seguidor>,
    private val onSeguidorClick: (Seguidor) -> Unit,
    private val onFollowClick: ((Seguidor) -> Unit)? = null,
    private val showFollowButton: Boolean = false,
    private val currentUserId: String? = null
) : RecyclerView.Adapter<SeguidoresAdapter.SeguidorViewHolder>() {

    private val borderColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION   = 15 * 60 * 1000L

    // =========================================================================
    // VIEW HOLDER
    // =========================================================================

    inner class SeguidorViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imgProfile: ShapeableImageView = itemView.findViewById(R.id.img_profile)
        val txtName: TextView              = itemView.findViewById(R.id.txt_name)
        val txtSpecialty: TextView         = itemView.findViewById(R.id.txt_specialty)
        val btnFollow: ImageView           = itemView.findViewById(R.id.btn_follow)
        val iconArrow: ImageView           = itemView.findViewById(R.id.icon_arrow)
        val badgeOnline: View              = itemView.findViewById(R.id.badge_online)

        private val prefs = itemView.context
            .getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(seguidor: Seguidor) {
            // Nome
            txtName.text = if (seguidor.name.startsWith("@")) {
                seguidor.name
            } else {
                "@${seguidor.name}"
            }

            // Especialidade
            txtSpecialty.text = seguidor.specialty.ifEmpty { "Professor" }

            // Foto
            if (seguidor.photoUrl.isNotEmpty()) {
                Picasso.get()
                    .load(seguidor.photoUrl)
                    .placeholder(R.drawable.ic_person)
                    .error(R.drawable.ic_person)
                    .into(imgProfile)
            } else {
                imgProfile.setImageResource(R.drawable.ic_person)
            }

            // Borda PRO
            applyBorderWithCache(seguidor.id, seguidor.email)

            // Botão / seta / badge
            bindFollowButton(seguidor)

            // Click no item
            itemView.setOnClickListener { onSeguidorClick(seguidor) }
        }

        /**
         * Regras de visibilidade (igual ao ProfessoresListAdapter):
         *
         *  Online + não segue  → badge   botão seguir   seta 
         *  Online + já segue   → badge   botão          seta 
         *  Offline + não segue → badge   botão seguir   seta 
         *  Offline + já segue  → badge   botão          seta 
         *  Próprio utilizador  → badge (se online) botão  seta 
         */
        private fun bindFollowButton(seguidor: Seguidor) {
            val isNotCurrentUser       = seguidor.id != currentUserId
            val shouldShowFollowButton = showFollowButton && isNotCurrentUser

            // Badge online — sempre que isOnline = true
            badgeOnline.visibility = if (seguidor.isOnline) View.VISIBLE else View.GONE

            when {
                // Próprio utilizador ou flag desligada → seta
                !shouldShowFollowButton -> {
                    btnFollow.visibility = View.GONE
                    iconArrow.visibility = View.VISIBLE
                    btnFollow.setOnClickListener(null)
                }

                // Já segue → seta (badge trata-se acima)
                seguidor.isFollowing -> {
                    btnFollow.visibility = View.GONE
                    iconArrow.visibility = View.VISIBLE
                    btnFollow.setOnClickListener(null)
                }

                // Não segue → botão seguir (aparece mesmo se online)
                else -> {
                    btnFollow.visibility = View.VISIBLE
                    iconArrow.visibility = View.GONE
                    btnFollow.setBackgroundResource(R.drawable.bg_follow)
                    btnFollow.setImageResource(R.drawable.ic_person_add)
                    btnFollow.imageTintList = null // remove tint herdado do XML

                    btnFollow.setOnClickListener(null)
                    btnFollow.setOnClickListener { onFollowClick?.invoke(seguidor) }
                }
            }
        }

        private fun applyBorderWithCache(userId: String, email: String) {
            // 1. Cache em memória
            val cachedColor = borderColorCache[userId]
            if (cachedColor != null) {
                setBorderColor(cachedColor)
                return
            }

            // 2. SharedPreferences
            val savedColor     = prefs.getInt("${userId}_color", -1)
            val savedTimestamp = prefs.getLong("${userId}_timestamp", 0)
            if (savedColor != -1 && !isCacheExpired(savedTimestamp)) {
                borderColorCache[userId] = savedColor
                setBorderColor(savedColor)
                return
            }

            // 3. Rede — verifica PRO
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
            imgProfile.strokeColor = ColorStateList.valueOf(color)
        }

        private fun isCacheExpired(timestamp: Long): Boolean {
            return System.currentTimeMillis() - timestamp > CACHE_DURATION
        }
    }

    // =========================================================================
    // ADAPTER
    // =========================================================================

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SeguidorViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_seguidor, parent, false)
        return SeguidorViewHolder(view)
    }

    override fun onBindViewHolder(holder: SeguidorViewHolder, position: Int) {
        holder.bind(seguidoresList[position])
    }

    override fun getItemCount(): Int = seguidoresList.size

    // =========================================================================
    // FUNÇÕES PÚBLICAS
    // =========================================================================

    fun updateData(newList: List<Seguidor>) {
        val diffCallback = SeguidoresDiffCallback(seguidoresList, newList)
        val diffResult   = DiffUtil.calculateDiff(diffCallback)
        seguidoresList.clear()
        seguidoresList.addAll(newList)
        diffResult.dispatchUpdatesTo(this)
    }

    fun updateItem(seguidor: Seguidor) {
        val index = seguidoresList.indexOfFirst { it.id == seguidor.id }
        if (index != -1) {
            seguidoresList[index] = seguidor
            notifyItemChanged(index)
        }
    }

    /** Actualiza só o estado online sem rebind completo. */
    fun updateOnlineStatus(userId: String, isOnline: Boolean) {
        val index = seguidoresList.indexOfFirst { it.id == userId }
        if (index != -1) {
            seguidoresList[index].isOnline = isOnline
            notifyItemChanged(index)
        }
    }

    /** Actualiza só o estado de follow sem rebind completo. */
    fun updateFollowStatus(userId: String, isFollowing: Boolean) {
        val index = seguidoresList.indexOfFirst { it.id == userId }
        if (index != -1) {
            seguidoresList[index].isFollowing = isFollowing
            notifyItemChanged(index)
        }
    }

    fun clearCache(context: Context) {
        borderColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

// =============================================================================
// DIFF CALLBACK
// =============================================================================

class SeguidoresDiffCallback(
    private val oldList: List<Seguidor>,
    private val newList: List<Seguidor>
) : DiffUtil.Callback() {

    override fun getOldListSize() = oldList.size
    override fun getNewListSize() = newList.size

    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        return oldList[oldItemPosition].id == newList[newItemPosition].id
    }

    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        val old = oldList[oldItemPosition]
        val new = newList[newItemPosition]
        return old == new &&
                old.isOnline    == new.isOnline &&
                old.isFollowing == new.isFollowing
    }
}