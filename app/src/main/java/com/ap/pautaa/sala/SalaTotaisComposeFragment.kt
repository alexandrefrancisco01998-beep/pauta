package com.ap.pautaa.sala

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment

/**
 * Fragment "casca" que hospeda [SalaTotaisScreen] (Compose) dentro do
 * sistema de navegação por Fragments/BackStack já existente em [AlunoActivity].
 *
 * Migração parcial: só esta tela virou Compose por enquanto. O resto de
 * AlunoActivity (chips, bottom sheet, busca, etc.) continua em View/XML.
 */
class SalaTotaisComposeFragment : Fragment() {

    private var salaId: String = ""

    companion object {
        private const val ARG_SALA_ID = "SALA_ID"

        fun newInstance(salaId: String): SalaTotaisComposeFragment =
            SalaTotaisComposeFragment().apply {
                arguments = Bundle().apply { putString(ARG_SALA_ID, salaId) }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        salaId = arguments?.getString(ARG_SALA_ID) ?: ""

        return ComposeView(requireContext()).apply {
            // Evita recomposição/leak ao destruir a view do Fragment
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SalaTotaisScreen(
                    salaId = salaId,
                    onBack = { parentFragmentManager.popBackStack() }
                )
            }
        }
    }
}
