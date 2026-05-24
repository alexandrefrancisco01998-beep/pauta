package com.ap.pautaa.grid

import com.ap.pautaa.extensions.logScreenView
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatButton
import androidx.fragment.app.DialogFragment
import com.ap.pautaa.R

class UpdateDialog(
    private val onUpdateClick: () -> Unit
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_update, null)

        view.findViewById<AppCompatButton>(R.id.btnUpdateLater)
            .setOnClickListener { dismiss() }

        view.findViewById<AppCompatButton>(R.id.btnUpdateNow)
            .setOnClickListener {
                onUpdateClick.invoke()
                dismiss()
            }

        return AlertDialog.Builder(requireContext())
            .setView(view)
            .create()
    }

    override fun onStart() {
        super.onStart()
        // Opcional: define largura do dialog para ocupar boa parte da tela
        dialog?.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}