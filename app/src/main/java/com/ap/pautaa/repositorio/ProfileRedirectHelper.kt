package com.ap.pautaa.repositorio


import android.content.Context
import android.content.Intent
import com.ap.pautaa.EditTeacherProfileActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore


    object ProfileRedirectHelper {

        fun verificarPerfilCompleto(context: Context) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val nome = document.getString("name").orEmpty()
                        val especialidade = document.getString("specialty").orEmpty()
                        val photoUrl = document.getString("photoUrl").orEmpty()

                        val perfilIncompleto = nome.isEmpty() || especialidade.isEmpty() || photoUrl.isEmpty()

                        if (perfilIncompleto) {
                            val intent = Intent(context, EditTeacherProfileActivity::class.java)
                            intent.putExtra("perfil_incompleto", true)
                            intent.putExtra("user_id", uid) //  ADICIONAR ESTA LINHA
                            context.startActivity(intent)
                        }
                    }
                }
        }
    }
