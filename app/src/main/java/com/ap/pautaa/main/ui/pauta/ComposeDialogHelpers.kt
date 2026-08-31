package com.ap.pautaa.main.ui.pauta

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
 *
 * Propaga manualmente os "tree owners" (Lifecycle, ViewModelStore,
 * SavedStateRegistry) para a janela do diálogo, porque `Dialog` não herda
 * automaticamente os do host Activity — sem isto, `setContent { }` falha.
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
 * O próprio conteúdo Compose é responsável por chamar `onDismiss` quando
 * o utilizador confirmar/cancelar (ex: através dos botões desenhados em Compose).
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
    dialog.show()
    return dialog
}
