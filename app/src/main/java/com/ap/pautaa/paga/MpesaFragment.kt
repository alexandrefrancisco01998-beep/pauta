package com.ap.pautaa.paga

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.google.android.material.snackbar.Snackbar

class MpesaFragment : BaseFragment() {

    private var alreadyCopied = false
    private var lastClickTime = 0L

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {

        val view = inflater.inflate(R.layout.fragment_mpesa, container, false)

        val btnCopy = view.findViewById<ImageView>(R.id.btn_copy_emola_number)
        val txtNumber = view.findViewById<TextView>(R.id.txt_emola_number)

        btnCopy.setOnClickListener {

            val currentTime = System.currentTimeMillis()
            if (currentTime - lastClickTime < 1200) return@setOnClickListener
            lastClickTime = currentTime

            if (alreadyCopied) {
                Snackbar.make(view, getString(R.string.numero_ja_copiado), Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val number = txtNumber.text.toString()

            val clipboard =
                requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

            val clip = ClipData.newPlainText("Número e-Mola", number)
            clipboard.setPrimaryClip(clip)

            // Animação
            animateCopy(btnCopy)

            // Trocar ícone para check
            btnCopy.setImageResource(R.drawable.ic_check)

            // Snackbar
            Snackbar.make(view, getString(R.string.numero_copiado_com_sucesso), Snackbar.LENGTH_SHORT).show()

            alreadyCopied = true
        }

        return view
    }

    private fun animateCopy(view: View) {
        view.animate()
            .scaleX(0.85f)
            .scaleY(0.85f)
            .setDuration(120)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120)
                    .start()
            }.start()
    }
}