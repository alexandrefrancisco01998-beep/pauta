package com.ap.pautaa

import com.ap.pautaa.extensions.logScreenView
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.DialogFragment

class BottomSheetFragment : DialogFragment() {

    private lateinit var progressBar: ProgressBar
    private lateinit var loadingText: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val rootView = inflater.inflate(R.layout.bottom_sheet_eventos, container, false)

        progressBar = rootView.findViewById(R.id.progressBar)
        loadingText = rootView.findViewById(R.id.loadingText)

        return rootView
    }

    fun updateMessage(message: String) {
        loadingText.text = message
    }

    fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}
