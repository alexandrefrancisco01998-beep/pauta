package com.ap.pautaa.configuracoes

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.ap.pautaa.R

class ConfigSubFragment : BaseFragment() {

    companion object {
        private const val ARG_TITLE = "cfg_title"

        fun newInstance(titleResId: Int) = ConfigSubFragment().apply {
            arguments = Bundle().apply { putInt(ARG_TITLE, titleResId) }
        }
    }

    private lateinit var txtSubTitle: TextView
    private lateinit var btnSubBack: ImageButton

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_config_sub, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        txtSubTitle = view.findViewById(R.id.txt_sub_title)
        btnSubBack  = view.findViewById(R.id.btn_sub_back)

        val titleResId = arguments?.getInt(ARG_TITLE) ?: 0
        if (titleResId != 0) {
            txtSubTitle.text = getString(titleResId)
        }

        btnSubBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }
}