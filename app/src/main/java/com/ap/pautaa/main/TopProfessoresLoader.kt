package com.ap.pautaa.main


import android.widget.ImageView
import android.widget.TextView
import com.ap.pautaa.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.squareup.picasso.Picasso

class TopProfessoresLoader(
    private val imgAvatar1: ImageView,
    private val imgAvatar2: ImageView,
    private val imgAvatar3: ImageView,
    private val txtTotalProfessores: TextView
) {

    private val firestore = FirebaseFirestore.getInstance()

    fun load() {
        loadTotalProfessores()
        loadTopThreeProfessores()
    }

    private fun loadTotalProfessores() {
        firestore.collection("users")
            .get()
            .addOnSuccessListener { documents ->
                val totalProfessores = documents.size()
                val remainingCount = if (totalProfessores > 3) totalProfessores - 3 else 0
                txtTotalProfessores.text = "+$remainingCount"
            }
            .addOnFailureListener { e ->
                android.util.Log.e("TopProfessoresLoader", "Erro ao carregar total: ${e.message}")
            }
    }

    private fun loadTopThreeProfessores() {
        firestore.collection("users")
            .orderBy("followersCount", Query.Direction.DESCENDING)
            .limit(3)
            .get()
            .addOnSuccessListener { documents ->
                val topProfessores = mutableListOf<String>()

                for (document in documents) {
                    val photoUrl = document.getString("photoUrl") ?: ""
                    topProfessores.add(photoUrl)
                }

                // Carrega as imagens nos avatares
                if (topProfessores.isNotEmpty()) {
                    loadAvatar(topProfessores.getOrNull(0), imgAvatar1)
                    loadAvatar(topProfessores.getOrNull(1), imgAvatar2)
                    loadAvatar(topProfessores.getOrNull(2), imgAvatar3)
                }
            }
            .addOnFailureListener { e ->
                android.util.Log.e("TopProfessoresLoader", "Erro ao carregar top 3: ${e.message}")
            }
    }

    private fun loadAvatar(photoUrl: String?, imageView: ImageView) {
        if (!photoUrl.isNullOrEmpty()) {
            Picasso.get()
                .load(photoUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .into(imageView)
        } else {
            imageView.setImageResource(R.drawable.ic_person)
        }
    }
}
