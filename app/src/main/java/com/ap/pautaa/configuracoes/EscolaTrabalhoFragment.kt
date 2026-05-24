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
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.R
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Sub-fragment: Escola e Trabalho
 * Campos: Nome da escola, Provincia, Distrito
 */
class EscolaTrabalhoFragment : BaseFragment() {

    companion object {
        fun newInstance() = EscolaTrabalhoFragment()
    }

    private val firestore = FirebaseFirestore.getInstance()
    private val userId get() = FirebaseAuth.getInstance().currentUser?.uid

    private lateinit var edtEscola: TextInputEditText
    private lateinit var edtProvincia: TextInputEditText
    private lateinit var edtDistrito: TextInputEditText
    private lateinit var btnGuardarEscola: TextView
    private lateinit var btnGuardarProvincia: TextView
    private lateinit var btnGuardarDistrito: TextView
    private lateinit var escolaHelper: EscolaHelper

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_escola_trabalho, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        escolaHelper = EscolaHelper(requireContext())

        view.findViewById<ImageButton>(R.id.btn_sub_back).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        edtEscola          = view.findViewById(R.id.edt_escola)
        edtProvincia       = view.findViewById(R.id.edt_provincia)
        edtDistrito        = view.findViewById(R.id.edt_distrito)
        btnGuardarEscola   = view.findViewById(R.id.btn_guardar_escola)
        btnGuardarProvincia = view.findViewById(R.id.btn_guardar_provincia)
        btnGuardarDistrito = view.findViewById(R.id.btn_guardar_distrito)

        carregarDados()

        btnGuardarEscola.setOnClickListener {
            val v = edtEscola.text.toString().trim()
            if (v.isEmpty()) { edtEscola.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }

            escolaHelper.salvarNomeEscola(v)
            guardarCampo("nomeEscola", v, btnGuardarEscola)

            // Notifica o HomeFragment para atualizar a UI
            val mainActivity = activity as? com.ap.pautaa.main.MainActivity
            mainActivity?.supportFragmentManager?.fragments
                ?.filterIsInstance<com.ap.pautaa.bottomnavapp.fragments.HomeFragment>()
                ?.firstOrNull()
                ?.carregarNomeDaEscola()
        }
        btnGuardarProvincia.setOnClickListener {
            val v = edtProvincia.text.toString().trim()
            if (v.isEmpty()) { edtProvincia.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("provincia", v, btnGuardarProvincia)
        }
        btnGuardarDistrito.setOnClickListener {
            val v = edtDistrito.text.toString().trim()
            if (v.isEmpty()) { edtDistrito.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("distrito", v, btnGuardarDistrito)
        }
    }

    private fun carregarDados() {
        val prefs = requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        edtEscola.setText(escolaHelper.getNomeEscola() ?: "")
        edtProvincia.setText(prefs.getString("provincia", ""))
        edtDistrito.setText(prefs.getString("distrito", ""))

        userId?.let { uid ->
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val escola    = doc.getString("nomeEscola") ?: ""
                        val provincia = doc.getString("provincia")  ?: ""
                        val distrito  = doc.getString("distrito")   ?: ""
                        edtEscola.setText(escola)
                        edtProvincia.setText(provincia)
                        edtDistrito.setText(distrito)
                        escolaHelper.salvarNomeEscola(escola)
                        prefs.edit()
                            .putString("provincia", provincia)
                            .putString("distrito", distrito)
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
                Toast.makeText(requireContext(), getString(R.string.guardado_com_sucesso), Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
            }
    }
}
