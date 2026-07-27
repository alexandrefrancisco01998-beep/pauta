package com.ap.pautaa.seguir

import com.ap.pautaa.configuracoes.BaseFragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityOptionsCompat
import androidx.core.view.ViewCompat
import com.google.android.material.imageview.ShapeableImageView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.repositorio.AmigoActivity
import com.google.firebase.auth.FirebaseAuth
import androidx.fragment.app.activityViewModels  // ← Para ViewModel compartilhado
abstract class BaseSeguidoresFragment : BaseFragment() {

    protected val viewModel: SeguidoresViewModel by activityViewModels()
    protected val auth = FirebaseAuth.getInstance()

    protected lateinit var recyclerView: RecyclerView
    protected lateinit var progressBar: ProgressBar
    protected lateinit var txtEmpty: LinearLayout
    protected lateinit var adapter: SeguidoresAdapter

    protected var userId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_seguidores, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userId = requireActivity().intent.getStringExtra("USER_ID")

        initViews(view)
        setupRecyclerView()
        observeViewModel()
    }

    private fun initViews(view: View) {
        recyclerView = view.findViewById(R.id.recycler_view_seguidores)
        progressBar = view.findViewById(R.id.progress_bar)
        txtEmpty = view.findViewById(R.id.txt_empty)
    }


    private fun setupRecyclerView() {
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        adapter = SeguidoresAdapter(
            seguidoresList = mutableListOf(),
            onSeguidorClick = { seguidor, sharedImage -> onSeguidorClick(seguidor, sharedImage) },
            onFollowClick = if (showFollowButton()) {
                { seguidor -> onFollowButtonClick(seguidor) }
            } else null,
            showFollowButton = showFollowButton(),
            currentUserId = auth.currentUser?.uid
        )
        recyclerView.adapter = adapter
    }

    protected abstract fun observeViewModel()
    protected abstract fun showFollowButton(): Boolean

    protected fun onFollowButtonClick(seguidor: Seguidor) {
        if (seguidor.isFollowing) {
            viewModel.unfollowUser(seguidor.id)
        } else {
            viewModel.followUser(seguidor.id)
        }
    }


    protected fun onSeguidorClick(seguidor: Seguidor, sharedImage: ShapeableImageView) {
        val currentUserId = auth.currentUser?.uid

        when {
            seguidor.id == currentUserId -> {
                // Pr¨®prio perfil: sem transi0Š40Š0o, ¨¦ outra tela
                val intent = Intent(requireContext(), AmigoActivity::class.java)
                intent.putExtra("USER_ID", seguidor.id)
                startActivity(intent)
            }
            seguidor.id == userId -> {
                Toast.makeText(requireContext(), getString(R.string.este_e_o_perfil_atual), Toast.LENGTH_SHORT).show()
            }
            else -> {
                // Nome est¨¢vel (sem identityHashCode) ¡ª mesmo padr0Š0o do TodosProfessoresActivity
                val transitionName = "foto_${seguidor.id}"
                ViewCompat.setTransitionName(sharedImage, transitionName)

                val intent = Intent(requireContext(), AmigoActivity::class.java).apply {
                    putExtra("AMIGO_ID", seguidor.id)
                    putExtra("TRANSITION_NAME", transitionName)
                }

                val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                    requireActivity(), sharedImage, transitionName
                )
                startActivity(intent, options.toBundle())
            }
        }
    }

    protected fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        recyclerView.visibility = if (show) View.GONE else View.VISIBLE
    }

    protected fun showEmptyState(show: Boolean, mensagem: String = "") {
        txtEmpty.visibility = if (show) View.VISIBLE else View.GONE
        recyclerView.visibility = if (show) View.GONE else View.VISIBLE

        if (show && mensagem.isNotEmpty()) {
            txtEmpty.findViewById<TextView>(R.id.txt_empty_title)?.text = mensagem
        }
    }

    protected fun updateAdapter(lista: List<Seguidor>) {
        if (lista.isEmpty()) {
            showEmptyState(true, getEmptyMessage())
        } else {
            showEmptyState(false)
            adapter.updateData(lista)
        }
    }

    protected abstract fun getEmptyMessage(): String
}



