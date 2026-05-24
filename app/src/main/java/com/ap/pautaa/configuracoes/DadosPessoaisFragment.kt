package com.ap.pautaa.configuracoes

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Sub-fragment: Dados Pessoais
 * Campos: Especialidade, Bio / Sobre mim
 */
class DadosPessoaisFragment : BaseFragment() {

    companion object {
        fun newInstance() = DadosPessoaisFragment()
    }

    private val firestore = FirebaseFirestore.getInstance()
    private val userId get() = FirebaseAuth.getInstance().currentUser?.uid

    private lateinit var edtEspecialidade: TextInputEditText
    private lateinit var edtBio: TextInputEditText
    private lateinit var btnGuardarEspecialidade: TextView
    private lateinit var btnGuardarBio: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_dados_pessoais, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<ImageButton>(R.id.btn_sub_back).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        edtEspecialidade       = view.findViewById(R.id.edt_especialidade)
        edtBio                 = view.findViewById(R.id.edt_bio)
        btnGuardarEspecialidade = view.findViewById(R.id.btn_guardar_especialidade)
        btnGuardarBio          = view.findViewById(R.id.btn_guardar_bio)

        carregarDados()

        btnGuardarEspecialidade.setOnClickListener {
            val v = edtEspecialidade.text.toString().trim()
            if (v.isEmpty()) { edtEspecialidade.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("specialty", v, btnGuardarEspecialidade)
        }
        btnGuardarBio.setOnClickListener {
            val v = edtBio.text.toString().trim()
            guardarCampo("about", v, btnGuardarBio)
        }
    }

    private fun carregarDados() {
        val prefs = requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        edtEspecialidade.setText(prefs.getString("specialty", ""))
        edtBio.setText(prefs.getString("about", ""))

        userId?.let { uid ->
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val specialty = doc.getString("specialty") ?: ""
                        val about     = doc.getString("about")     ?: ""
                        edtEspecialidade.setText(specialty)
                        edtBio.setText(about)
                        prefs.edit()
                            .putString("specialty", specialty)
                            .putString("about", about)
                            .apply()
                    }
                }
        }
    }

    private fun guardarCampo(campo: String, valor: String, btn: TextView) {
        val uid = userId ?: return
        btn.isEnabled = false
        firestore.collection("users").document(uid)
            .update(campo, valor)
            .addOnSuccessListener {
                requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                    .edit().putString(campo, valor).apply()
                Toast.makeText(requireContext(), getString(R.string.guardado_com_sucesso), Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
            }
    }
}
