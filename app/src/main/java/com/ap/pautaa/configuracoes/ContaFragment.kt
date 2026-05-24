
package com.ap.pautaa.configuracoes

import com.ap.pautaa.configuracoes.BaseFragment
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.ap.pautaa.Main
import com.ap.pautaa.R
import com.ap.pautaa.repositorio.PresenceManager
import com.app.beee.PerfilDialogHelper
import com.google.firebase.auth.FirebaseAuth

/**
 * Sub-fragment: Conta
 * Acções: Alterar palavra-passe, Políticas de privacidade, Terminar sessão, Eliminar conta
 */
class ContaFragment : BaseFragment() {

    companion object {
        fun newInstance() = ContaFragment()
    }

    // ── HELPERS ───────────────────────────────────────────────────────────────
    private lateinit var dialogHelper: PerfilDialogHelper

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_conta, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dialogHelper = PerfilDialogHelper(requireActivity())

        // ── BACK ──────────────────────────────────────────────────────────────
        view.findViewById<ImageButton>(R.id.btn_sub_back).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        // ── ALTERAR SENHA ─────────────────────────────────────────────────────
        view.findViewById<TextView>(R.id.btn_alterar_senha).setOnClickListener {
            val email = FirebaseAuth.getInstance().currentUser?.email
            if (!email.isNullOrEmpty()) {
                FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), getString(R.string.email_redefinicao_enviado), Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                    }
            }
        }

        // ── POLÍTICAS DE PRIVACIDADE ──────────────────────────────────────────
        view.findViewById<TextView>(R.id.btn_politicas).setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://beeifpexamesmat.web.app/termos.html")))
        }

        // ── TERMINAR SESSÃO — igual ao PerfilFragment ─────────────────────────
        view.findViewById<TextView>(R.id.btn_terminar_sessao).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.sair_da_conta))
                .setMessage(getString(R.string.deseja_realmente_sair_da_sua_conta))
                .setPositiveButton("Sair") { _, _ ->
                    val uid = FirebaseAuth.getInstance().currentUser?.uid
                    if (uid != null) {
                        // 1. Marca offline e aguarda confirmação do RTDB
                        PresenceManager.pararComCallback(uid) {
                            // 2. Só depois faz signOut (MyApp limpa o cache automaticamente)
                            FirebaseAuth.getInstance().signOut()
                            val intent = Intent(requireContext(), Main::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                            startActivity(intent)
                            requireActivity().finish()
                        }
                    } else {
                        // Sem uid — faz logout directo
                        FirebaseAuth.getInstance().signOut()
                        val intent = Intent(requireContext(), Main::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        requireActivity().finish()
                    }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        // ── ELIMINAR CONTA — igual ao PerfilFragment ──────────────────────────
        view.findViewById<TextView>(R.id.btn_eliminar_conta).setOnClickListener {
            dialogHelper.deletarTodosOsDadosEDeslogar(FirebaseAuth.getInstance())
        }
    }
}