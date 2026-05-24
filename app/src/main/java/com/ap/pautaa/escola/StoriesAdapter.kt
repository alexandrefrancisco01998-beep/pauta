
package com.ap.pautaa.escola

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Callback
import com.squareup.picasso.NetworkPolicy
import com.squareup.picasso.Picasso

class StoriesAdapter(
    private val professores: List<ProfessorStory>,
    private val onClick: (ProfessorStory) -> Unit
) : RecyclerView.Adapter<StoriesAdapter.StoryViewHolder>() {

    private val borderColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION = 15 * 60 * 1000L

    inner class StoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivFoto: ShapeableImageView = view.findViewById(R.id.ivStoryFoto)
        val tvNome: TextView = view.findViewById(R.id.tvStoryNome)

        private val prefs = view.context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(professor: ProfessorStory) {
            tvNome.text = professor.nome

            carregarFotoStory(professor.foto)
            applyBorderWithCache(professor.id, professor.email)

            itemView.setOnClickListener {
                onClick(professor)
            }
        }

        private fun carregarFotoStory(fotoUrl: String?) {
            val url = fotoUrl?.trim()

            if (url.isNullOrEmpty()) {
                ivFoto.setImageResource(R.drawable.profile_shannice)
                return
            }

            Picasso.get()
                .load(url)
                .resize(180, 180)
                .centerCrop()
                .config(Bitmap.Config.RGB_565)
                .networkPolicy(NetworkPolicy.OFFLINE)
                .placeholder(R.drawable.profile_shannice)
                .error(R.drawable.profile_shannice)
                .into(ivFoto, object : Callback {

                    override fun onSuccess() {}

                    override fun onError(e: Exception?) {
                        Picasso.get()
                            .load(url)
                            .resize(180, 180)
                            .centerCrop()
                            .config(Bitmap.Config.RGB_565)
                            .placeholder(R.drawable.profile_shannice)
                            .error(R.drawable.profile_shannice)
                            .into(ivFoto)
                    }
                })
        }

        private fun applyBorderWithCache(userId: String, email: String) {
            val cachedColor = borderColorCache[userId]
            if (cachedColor != null) {
                setBorderColor(cachedColor)
                return
            }

            val savedColor = prefs.getInt("${userId}_color", -1)
            val savedTimestamp = prefs.getLong("${userId}_timestamp", 0)

            if (savedColor != -1 && !isCacheExpired(savedTimestamp)) {
                borderColorCache[userId] = savedColor
                setBorderColor(savedColor)
                return
            }

            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) {
                    Color.parseColor("#A855F7")
                } else {
                    Color.parseColor("#808080")
                }

                borderColorCache[userId] = color

                prefs.edit()
                    .putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis())
                    .apply()

                setBorderColor(color)
            }
        }

        private fun setBorderColor(color: Int) {
            ivFoto.strokeColor = ColorStateList.valueOf(color)
        }

        private fun isCacheExpired(timestamp: Long): Boolean {
            return System.currentTimeMillis() - timestamp > CACHE_DURATION
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_story, parent, false)
        return StoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: StoryViewHolder, position: Int) {
        holder.bind(professores[position])
    }

    override fun getItemCount(): Int = professores.size

    override fun onViewRecycled(holder: StoryViewHolder) {
        super.onViewRecycled(holder)
        Picasso.get().cancelRequest(holder.ivFoto)
        holder.ivFoto.setImageDrawable(null)
    }

    fun clearCache(context: Context) {
        borderColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}