package com.ap.pautaa

import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.repositorio.GridItem
import com.google.android.material.button.MaterialButton
import com.squareup.picasso.Picasso

class GridAdapter(
    private val items: List<GridItem>,
    private val onItemClick: (GridItem) -> Unit
) : RecyclerView.Adapter<GridAdapter.GridViewHolder>() {

    inner class GridViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imgItem: ImageView = itemView.findViewById(R.id.img_grid_item)
        val txtTitle: TextView = itemView.findViewById(R.id.txt_grid_title)
        val txtSubtitle: TextView = itemView.findViewById(R.id.txt_grid_subtitle)
        val btnDownload: MaterialButton? = itemView.findViewById(R.id.btn_download_pdf)

        fun bind(item: GridItem) {
            txtTitle.text = item.title
            txtSubtitle.text = item.subtitle

            // Carregar imagem do Firebase ou usar recurso local
            if (!item.imageUrl.isNullOrEmpty()) {
                Picasso.get()
                    .load(item.imageUrl)
                    .placeholder(item.imageRes)
                    .error(item.imageRes)
                    .fit()
                    .centerCrop()
                    .into(imgItem)
            } else {
                imgItem.setImageResource(item.imageRes)
            }

            if (!item.documentUrl.isNullOrEmpty()) {
                btnDownload?.visibility = View.VISIBLE
                btnDownload?.setBackgroundResource(R.drawable.nav_drawer_elite_bg)
                btnDownload?.setTextColor(Color.WHITE) // texto branco para contraste
                btnDownload?.setOnClickListener {
                    downloadDocument(item)
                }
            } else {
                btnDownload?.visibility = View.GONE
            }

            itemView.setOnClickListener {
                onItemClick(item)
            }
        }

        private fun downloadDocument(item: GridItem) {
            val context = itemView.context
            val documentUrl = item.documentUrl ?: return
            val documentName = item.documentName ?: "documento.pdf"

            try {
                val request = DownloadManager.Request(Uri.parse(documentUrl))
                    .setTitle(item.title)
                    .setDescription("Baixando ${documentName}")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, documentName)
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)

                val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                downloadManager.enqueue(request)

                Toast.makeText(context, "Download iniciado: $documentName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao baixar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_grid, parent, false)
        return GridViewHolder(view)
    }

    override fun onBindViewHolder(holder: GridViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size
}


