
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
import com.ap.pautaa.sala.Sala
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Callback
import com.squareup.picasso.NetworkPolicy
import com.squareup.picasso.Picasso


class TurmasAdapter(
    private val turmas: List<Sala>,
    private val onClick: (Sala) -> Unit
    
) : RecyclerView.Adapter<TurmasAdapter.TurmaViewHolder>() {

    private val borderColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION = 15 * 60 * 1000L

    inner class TurmaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNome: TextView = view.findViewById(R.id.tvTurmaNome)
        val tvProfessor: TextView = view.findViewById(R.id.tvProfessorNome)
        val tvMembros: TextView = view.findViewById(R.id.tvTurmaMembros)
        val ivFoto: ShapeableImageView = view.findViewById(R.id.ivProfessorFoto)

        private val prefs = view.context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(turma: Sala) {
            tvNome.text = turma.nome
            tvProfessor.text = turma.criadorNome
            tvMembros.text = "${turma.totalMembros} alunos"

            carregarFotoProfessor(turma.criadorFoto)
            applyBorderWithCache(turma.criadorId, turma.criadorEmail)

            itemView.setOnClickListener {
                onClick(turma)
            }
        }

        private fun carregarFotoProfessor(fotoUrl: String?) {
            val url = fotoUrl?.trim()

            if (url.isNullOrEmpty()) {
                ivFoto.setImageResource(R.drawable.profile_shannice)
                return
            }

            Picasso.get()
                .load(url)
                .resize(200, 200)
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
                            .resize(200, 200)
                            .centerCrop()
                            .config(Bitmap.Config.RGB_565)
                            .placeholder(R.drawable.profile_shannice)
                            .error(R.drawable.profile_shannice)
                            .into(ivFoto)
                    }
                })
        }

        private fun applyBorderWithCache(criadorId: String, criadorEmail: String) {
            val cachedColor = borderColorCache[criadorId]
            if (cachedColor != null) {
                setBorderColor(cachedColor)
                return
            }

            val savedColor = prefs.getInt("${criadorId}_color", -1)
            val savedTimestamp = prefs.getLong("${criadorId}_timestamp", 0)

            if (savedColor != -1 && !isCacheExpired(savedTimestamp)) {
                borderColorCache[criadorId] = savedColor
                setBorderColor(savedColor)
                return
            }

            ProStatusChecker.isPro(criadorEmail) { isPro ->
                val color = if (isPro) {
                    Color.parseColor("#A855F7")
                } else {
                    Color.parseColor("#808080")
                }

                borderColorCache[criadorId] = color

                prefs.edit()
                    .putInt("${criadorId}_color", color)
                    .putLong("${criadorId}_timestamp", System.currentTimeMillis())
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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TurmaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_turma_escola, parent, false)
        return TurmaViewHolder(view)
    }

    override fun onBindViewHolder(holder: TurmaViewHolder, position: Int) {
        holder.bind(turmas[position])
    }

    override fun getItemCount(): Int = turmas.size

    override fun onViewRecycled(holder: TurmaViewHolder) {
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