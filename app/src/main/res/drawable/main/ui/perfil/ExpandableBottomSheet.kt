package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy

/**
 * Bottom sheet que abre parcialmente expandido (mostrando só uma pequena
 * parte do conteúdo) e que o utilizador pode arrastar para cima até ficar
 * quase em ecrã inteiro, ou para baixo para recolher outra vez — ao estilo
 * do cartão de detalhes de um local no Google Maps.
 *
 * Ao contrário do [FullScreenBottomSheet] (que é sempre fixo em ecrã
 * inteiro e sem drag handle), este usa [SheetValue.PartiallyExpanded] como
 * estado inicial e [SheetValue.Expanded] como estado de arrasto, com
 * [BottomSheetDefaults.DragHandle] visível.
 *
 * O conteúdo é passado como um [LazyListScope], para que haja scroll
 * automático quando o sheet está no estado Expanded e o conteúdo é maior
 * que o espaço parcialmente visível.
 *
 * @param onDismiss chamado quando o sheet é fechado (arrastado para fora,
 * toque fora, ou botão de recuar).
 * @param sheetState permite ao chamador observar/controlar o estado
 * (por exemplo, para saber se está PartiallyExpanded ou Expanded). Por
 * omissão cria um novo estado com skipPartiallyExpanded = false.
 * @param content conteúdo em estilo LazyColumn (usa item { } / items { }).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandableBottomSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    content: LazyListScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        // heightIn garante que, mesmo com pouco conteúdo, o sheet ainda
        // pode ser arrastado até perto do topo do ecrã (SheetValue.Expanded),
        // e não fica "preso" à altura mínima do conteúdo.
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 1.dp),
            contentPadding = contentPadding,
            content = content
        )
    }
}
