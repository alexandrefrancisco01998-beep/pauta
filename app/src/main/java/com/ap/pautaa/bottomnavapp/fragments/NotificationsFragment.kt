package com.ap.pautaa.bottomnavapp.fragments

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.ap.pautaa.Cumprimento
import com.ap.pautaa.Nivel
import com.ap.pautaa.R
import com.ap.pautaa.Resultadosdeavaliacao
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

class NotificationsFragment : BaseFragment() {

    // FIX: nullable para views que podem ter visibility="gone" ou não existir
    private var btnNewChat: ImageView? = null
    private var btnLogin: TextView? = null
    private var btnDownload: TextView? = null
    private var btnVoice: ImageView? = null
    private var btnAttach: ExtendedFloatingActionButton? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?

    ): View {
        return inflater.inflate(R.layout.fragment_redes, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // FIX: usar nullable — não crasha se o ID não existir no layout

        btnDownload = view.findViewById(R.id.btn_download)
        btnAttach   = view.findViewById(R.id.fab_novo_mapa)

        btnNewChat?.setOnClickListener {
            // nova conversa
        }

        btnLogin?.setOnClickListener {
            // abrir login
        }

        btnDownload?.setOnClickListener {
            // abrir download
        }

        btnVoice?.setOnClickListener {
            // voz
        }

        btnAttach?.setOnClickListener {
            showAttachBottomSheet()
        }
    }

    // FIX: limpar referências ao destruir a view (evita memory leaks)
    override fun onDestroyView() {
        super.onDestroyView()
        btnNewChat  = null
        btnLogin    = null
        btnDownload = null
        btnVoice    = null
        btnAttach   = null
    }

    // ========================================
    // BOTTOM SHEET
    // ========================================
    private fun showAttachBottomSheet() {
        val dialog = BottomSheetDialog(requireContext())
        val sheetView = layoutInflater.inflate(R.layout.bottomsheet_attach, null)
        dialog.setContentView(sheetView)

        sheetView.findViewById<LinearLayout>(R.id.option_camera)?.setOnClickListener {
            startActivity(Intent(requireContext(), Nivel::class.java))
            dialog.dismiss()
        }

        sheetView.findViewById<LinearLayout>(R.id.option_gallery)?.setOnClickListener {
            startActivity(Intent(requireContext(), Cumprimento::class.java))
            dialog.dismiss()
        }

        sheetView.findViewById<LinearLayout>(R.id.option_file)?.setOnClickListener {
            startActivity(Intent(requireContext(), Resultadosdeavaliacao::class.java))
            dialog.dismiss()
        }

        sheetView.findViewById<LinearLayout>(R.id.option_audio)?.setOnClickListener {
            val url = "https://drive.google.com/file/d/19SgjytWxY5MiYbKHhm2XphIPAKybQsKR/view?usp=drivesdk"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            dialog.dismiss()
        }

        dialog.show()
    }
}
