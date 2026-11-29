package com.ap.pautaa.main.ui.pauta

import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.compose.material3.MaterialTheme
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Cria um [ComposeView] pronto a ser usado como `setView(...)` de um
 * `androidx.appcompat.app.AlertDialog.Builder`, sem depender de nenhum
 * layout XML.
 */
fun ComponentActivity.criarComposeViewParaDialogo(
    content: @Composable () -> Unit
): ComposeView {
    val composeView = ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
        setViewTreeLifecycleOwner(this@criarComposeViewParaDialogo)
        setViewTreeViewModelStoreOwner(this@criarComposeViewParaDialogo as? ViewModelStoreOwner)
        setViewTreeSavedStateRegistryOwner(this@criarComposeViewParaDialogo)
        setContent {
            MaterialTheme {
                content()
            }
        }
    }
    return composeView
}

/**
 * Mostra um AlertDialog "cru" (sem botões nativos) cujo corpo é 100% Compose.
 */
fun ComponentActivity.mostrarDialogoCompose(
    cancelable: Boolean = false,
    content: @Composable (fecharDialogo: () -> Unit) -> Unit
): AlertDialog {
    lateinit var dialog: AlertDialog
    val composeView = criarComposeViewParaDialogo {
        content { dialog.dismiss() }
    }
    dialog = AlertDialog.Builder(this)
        .setView(composeView)
        .setCancelable(cancelable)
        .create()

    dialog.window?.clearFlags(
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
    )
    dialog.window?.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    )

    dialog.show()
    return dialog
}