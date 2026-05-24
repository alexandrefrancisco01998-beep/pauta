package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment

class PerguntaFragment : BaseFragment() {

    companion object {
        fun newInstance(): PerguntaFragment = PerguntaFragment()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.activity_pergunta, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnSignUp = view.findViewById<LinearLayout>(R.id.buttonContainer)
        val btnLogIn = view.findViewById<LinearLayout>(R.id.btnLogIn)

        btnSignUp.setOnClickListener {
            val intent = Intent(requireContext(), Main::class.java)
            startActivity(intent)
        }

        btnLogIn.setOnClickListener {
            val intent = Intent(requireContext(), RegisterActivity::class.java)
            startActivity(intent)
        }

        requireActivity().window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.color_surface)
        @Suppress("DEPRECATION")
        requireActivity().window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
    }
}