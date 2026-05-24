package com.ap.pautaa.repositorio

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.squareup.picasso.Picasso


class PerfilOverlayFragment : BaseFragment() {

    companion object {
        fun newInstance(amigoId: String, nome: String, bio: String): PerfilOverlayFragment {
            return PerfilOverlayFragment().apply {
                arguments = Bundle().apply {
                    putString("AMIGO_ID", amigoId)
                    putString("NOME", nome)
                    putString("BIO", bio)
                }
            }
        }
    }

    private var followersCount = 0
    private var followingCount = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_perfil_overlay, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val nome = arguments?.getString("NOME") ?: ""
        val bio = arguments?.getString("BIO") ?: ""
        val amigoId = arguments?.getString("AMIGO_ID") ?: ""

        val txtNome = view.findViewById<TextView>(R.id.txt_header_name)
        val txtBio = view.findViewById<TextView>(R.id.txt_specialty)
        val txtFollowers = view.findViewById<TextView>(R.id.seguindo)
        val txtFollowing = view.findViewById<TextView>(R.id.txt_followers)
        val imgProfile = view.findViewById<ShapeableImageView>(R.id.img_header_profile)

        txtNome.text = nome
        txtBio.text = bio

        // ========== FOTO (OFFLINE FIRST) ==========
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(amigoId)
            .get(Source.CACHE)
            .addOnSuccessListener { doc ->
                val photoUrl = doc.getString("photoUrl") ?: ""
                if (photoUrl.isNotEmpty()) {
                    Picasso.get()
                        .load(photoUrl)
                        .placeholder(R.drawable.ic_person)
                        .into(imgProfile)
                }
            }

        // ========== SEGUIDORES / SEGUINDO ==========
        val userRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(amigoId)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            followersCount = snapshot.childrenCount.toInt()
            txtFollowers.text = formatFollowersCount(followersCount)
        }

        userRef.child("following").get().addOnSuccessListener { snapshot ->
            followingCount = snapshot.childrenCount.toInt()
            txtFollowing.text = formatFollowingCount(followingCount)
        }

        // ========== FECHAR ==========
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            fecharFragment()
        }

        view.findViewById<View>(R.id.btn_fechar).setOnClickListener {
            fecharFragment()
        }
    }

    private fun formatFollowersCount(count: Int): String {
        return when {
            count >= 1_000_000 -> String.format("%.1fM Seguidores", count / 1_000_000.0)
            count >= 1_000 -> String.format("%.1fK Seguidores", count / 1_000.0)
            count == 1 -> "1 Seguidor"
            else -> "$count Seguidores"
        }
    }

    private fun formatFollowingCount(count: Int): String {
        return when {
            count >= 1_000_000 -> String.format("%.1fM Seguindo", count / 1_000_000.0)
            count >= 1_000 -> String.format("%.1fK Seguindo", count / 1_000.0)
            else -> "$count Seguindo"
        }
    }

    private fun fecharFragment() {
        requireActivity()
            .findViewById<FrameLayout>(R.id.fragment_container)
            .visibility = View.GONE

        parentFragmentManager.popBackStack()
    }
}
