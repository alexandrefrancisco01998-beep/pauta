package com.ap.pautaa.main.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast

/**
 * Copia [texto] para a área de transferência e mostra um Toast de
 * confirmação. Substitui a lógica de clipboard que estava duplicada
 * em 3 lugares diferentes no HomeScreen original (código da sala
 * criada, código da sala selecionada, informações da sala).
 */
fun Context.copiarParaClipboard(
    label: String,
    texto: String,
    mensagemToast: String = "Código copiado"
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, texto))
    Toast.makeText(this, mensagemToast, Toast.LENGTH_SHORT).show()
}
