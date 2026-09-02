package com.ap.pautaa.foto

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File

/**
 * Bottom sheet de importação de foto (nomes + género), 100% Compose.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogImportarFotoCompose(
    disciplinaId: Long,
    abrirCameraDirectamente: Boolean = false,
    abrirGaleriaDirectamente: Boolean = false,
    onDismiss: () -> Unit,
    onNomesImportados: (List<Pair<String, String>>) -> Unit,
    onAbrirLogin: () -> Unit = {},
    onAbrirPagamento: () -> Unit = {},
    viewModel: ImportarFotoViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var fotoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) fotoUri?.let { viewModel.processarFoto(context, it) }
        else viewModel.resetarParaInicio()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            fotoUri = uri
            viewModel.processarFoto(context, uri)
        } else {
            viewModel.resetarParaInicio()
        }
    }

    fun abrirCamera() {
        val fotoFile = File(context.cacheDir, "lista_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            fotoFile
        )
        fotoUri = uri
        cameraLauncher.launch(uri)
    }

    LaunchedEffect(Unit) {
        when {
            abrirCameraDirectamente  -> abrirCamera()
            abrirGaleriaDirectamente -> galleryLauncher.launch("image/*")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = uiState.tituloFase,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = uiState.subtituloFase,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))

            when (val fase = uiState.fase) {
                is FaseImportacao.Antecipacao -> {
                    BotoesFonte(
                        onTirarFoto = { abrirCamera() },
                        onGaleria = { galleryLauncher.launch("image/*") }
                    )
                }

                is FaseImportacao.Metodos -> {
                    Button(
                        onClick = {
                            Toast.makeText(
                                context,
                                "Usa o botão ao lado",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Método local") }

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = { fotoUri?.let { viewModel.processarFoto(context, it) } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Usar Inteligência Artificial") }
                }

                is FaseImportacao.Processando -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = uiState.statusTexto,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is FaseImportacao.Recompensa -> {
                    ListaNomesDetectados(
                        nomes = fase.nomes,
                        onToggle = { viewModel.alternarSelecao(it) }
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            viewModel.confirmarImportacao(
                                onSemUtilizador = {
                                    onDismiss()
                                    onAbrirLogin()
                                },
                                onImportar = { selecionados ->
                                    onNomesImportados(selecionados)
                                    onDismiss()
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(Fase.BTN_CONSOLIDAR) }
                }

                is FaseImportacao.Erro -> {
                    Text(
                        text = fase.mensagem,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    BotoesFonte(
                        onTirarFoto = { abrirCamera() },
                        onGaleria = { galleryLauncher.launch("image/*") }
                    )
                }
            }
        }
    }

    if (uiState.mostrarDialogoPro) {
        DialogoPro(
            onDismiss = {
                viewModel.fecharDialogoPro()
                onDismiss() // Fecha a folha para evitar estado pendente
            },
            onUpgrade = {
                viewModel.fecharDialogoPro()
                onDismiss()
                onAbrirPagamento()
            }
        )
    }
}

@Composable
private fun BotoesFonte(
    onTirarFoto: () -> Unit,
    onGaleria: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = onTirarFoto,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Tirar foto")
        }
        OutlinedButton(
            onClick = onGaleria,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Galeria")
        }
    }
}

@Composable
private fun ListaNomesDetectados(
    nomes: List<NomeDetectado>,
    onToggle: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.heightIn(max = 360.dp)
    ) {
        items(nomes, key = { it.nome }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = item.selecionado,
                    onCheckedChange = { onToggle(item.nome) }
                )
                Text(
                    text = when (item.genero) {
                        "H" -> "♂"
                        "M" -> "♀"
                        else -> "?"
                    },
                    color = when (item.genero) {
                        "H" -> Color(0xFF1565C0)
                        "M" -> Color(0xFFC62828)
                        else -> Color(0xFF757575)
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Text(
                    text = item.nome,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = Color(0xFFEEEEEE))
        }
    }
}

@Composable
private fun DialogoPro(
    onDismiss: () -> Unit,
    onUpgrade: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Torna-te PRO") },
        text = { Text("Esta funcionalidade está disponível apenas para utilizadores PRO.") },
        confirmButton = {
            TextButton(onClick = onUpgrade) { Text("Upgrade") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Agora não") }
        }
    )
}