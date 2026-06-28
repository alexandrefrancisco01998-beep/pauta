package com.ap.pautaa.escola

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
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

    inner class StoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivFoto: ShapeableImageView = view.findViewById(R.id.ivStoryFoto)
        val tvNome: TextView = view.findViewById(R.id.tvStoryNome)
        val frameBorder: FrameLayout = view.findViewById(R.id.imgStory)

        fun bind(professor: ProfessorStory) {
            tvNome.text = professor.nome

            carregarFotoStory(professor.foto)

            // Border PRO no FrameLayout
            if (ProStatusChecker.isLoaded) {
                frameBorder.setBackgroundResource(
                    if (ProStatusChecker.isPro(professor.id)) R.drawable.border_gradient
                    else android.R.color.transparent
                )
            } else {
                ProStatusChecker.isPro(professor.id) { isPro ->
                    itemView.post {
                        frameBorder.setBackgroundResource(
                            if (isPro) R.drawable.border_gradient
                            else android.R.color.transparent
                        )
                    }
                }
            }

            itemView.setOnClickListener { onClick(professor) }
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
}