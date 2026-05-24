package com.ap.pautaa.seguir


import android.os.Bundle
import android.view.View
import android.widget.Toast

class SeguindoFragment : BaseSeguidoresFragment() {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        userId?.let { viewModel.loadSeguindo(it) }
    }

    override fun observeViewModel() {
        viewModel.seguindo.observe(viewLifecycleOwner) { lista ->
            updateAdapter(lista)
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            showLoading(loading)
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun showFollowButton() = false

    override fun getEmptyMessage() = "Não está seguindo ninguém"

    companion object {
        fun newInstance() = SeguindoFragment()
    }
}

