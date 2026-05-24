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
 * Sub-fragment: Informações de Contacto
 * Campos: Email, Telefone, WhatsApp
 */
class InfoContactoFragment : BaseFragment() {

    companion object {
        fun newInstance() = InfoContactoFragment()
    }

    private val firestore = FirebaseFirestore.getInstance()
    private val userId get() = FirebaseAuth.getInstance().currentUser?.uid

    private lateinit var edtEmail: TextInputEditText
    private lateinit var edtTelefone: TextInputEditText
    private lateinit var edtWhatsapp: TextInputEditText
    private lateinit var btnGuardarEmail: TextView
    private lateinit var btnGuardarTelefone: TextView
    private lateinit var btnGuardarWhatsapp: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_info_contacto, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<ImageButton>(R.id.btn_sub_back).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        edtEmail          = view.findViewById(R.id.edt_email)
        edtTelefone       = view.findViewById(R.id.edt_telefone)
        edtWhatsapp       = view.findViewById(R.id.edt_whatsapp)
        btnGuardarEmail   = view.findViewById(R.id.btn_guardar_email)
        btnGuardarTelefone = view.findViewById(R.id.btn_guardar_telefone)
        btnGuardarWhatsapp = view.findViewById(R.id.btn_guardar_whatsapp)

        carregarDados()

        btnGuardarEmail.setOnClickListener {
            val v = edtEmail.text.toString().trim()
            if (v.isEmpty()) { edtEmail.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("email", v, btnGuardarEmail)
        }
        btnGuardarTelefone.setOnClickListener {
            val v = edtTelefone.text.toString().trim()
            if (v.isEmpty()) { edtTelefone.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("telefone", v, btnGuardarTelefone)
        }
        btnGuardarWhatsapp.setOnClickListener {
            val v = edtWhatsapp.text.toString().trim()
            if (v.isEmpty()) { edtWhatsapp.error = getString(R.string.campo_obrigatorio); return@setOnClickListener }
            guardarCampo("whatsapp", v, btnGuardarWhatsapp)
        }
    }

    private fun carregarDados() {
        val prefs = requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
        edtEmail.setText(prefs.getString("email", ""))
        edtTelefone.setText(prefs.getString("telefone", ""))
        edtWhatsapp.setText(prefs.getString("whatsapp", ""))

        userId?.let { uid ->
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val email    = doc.getString("email")    ?: ""
                        val telefone = doc.getString("telefone") ?: ""
                        val whatsapp = doc.getString("whatsapp") ?: ""
                        edtEmail.setText(email)
                        edtTelefone.setText(telefone)
                        edtWhatsapp.setText(whatsapp)
                        prefs.edit()
                            .putString("email", email)
                            .putString("telefone", telefone)
                            .putString("whatsapp", whatsapp)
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
