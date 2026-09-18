package com.ap.pautaa.main.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import com.ap.pautaa.R

/**
 * Copia [texto] para a área de transferência e mostra um Toast de
 * confirmação.
 */
fun Context.copiarParaClipboard(
    label: String,
    texto: String,
    mensagemToast: String = getString(R.string.codigo_copiado)
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, texto))
    Toast.makeText(this, mensagemToast, Toast.LENGTH_SHORT).show()
}