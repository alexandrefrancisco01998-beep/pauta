package com.ap.pautaa.seguir


import android.os.Bundle
import android.view.View
import android.widget.Toast

class SeguidoresFragment : BaseSeguidoresFragment() {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        userId?.let { viewModel.loadSeguidores(it) }
    }

    override fun observeViewModel() {
        viewModel.seguidores.observe(viewLifecycleOwner) { lista ->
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

    override fun showFollowButton() = true

    override fun getEmptyMessage() = "Nenhum seguidor ainda"

    companion object {
        fun newInstance() = SeguidoresFragment()
    }
}


