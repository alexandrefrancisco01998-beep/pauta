package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy

/**
 * Bottom sheet "Tempo de Serviço" — alinhado ao mesmo padrão dos restantes
 * cards do Perfil (Escalão, Especialidade): TopAppBar fixa com botão de
 * fechar e ação "Salvar" no header, snap parcial (skipPartiallyExpanded =
 * false) igual ao "Salvos" do Google Maps, e HorizontalDivider a separar
 * o header do corpo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnosServicoBottomSheet(
    anosAtuais: Int,
    onGuardar: (Int) -> Unit,
    fechar: () -> Unit
) {
    var textoAnos by remember { mutableStateOf(anosAtuais.toString()) }
    var salvando by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val executarSalvar = {
        val novosAnos = textoAnos.toIntOrNull() ?: anosAtuais
        salvando = true
        onGuardar(novosAnos)
    }

    ModalBottomSheet(
        onDismissRequest = fechar,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // --- HEADER FIXO NO TOPO ---
            TopAppBar(
                title = {
                    Text(
                        text = "Tempo de Serviço",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = fechar) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar"
                        )
                    }
                },
                actions = {
                    if (salvando) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .padding(end = 12.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        TextButton(
                            onClick = { executarSalvar() },
                            enabled = textoAnos.isNotBlank()
                        ) {
                            Text(
                                text = "Salvar",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider()

            // --- CORPO ROLÁVEL ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = textoAnos,
                    onValueChange = { textoAnos = it },
                    label = { Text("Anos de serviço") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
