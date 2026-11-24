package com.ap.pautaa.foto

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Female
import androidx.compose.material.icons.outlined.Male
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.util.NetworkUtils
import java.io.File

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
        else viewModel.resetarParaInicio(context)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            fotoUri = uri
            viewModel.processarFoto(context, uri)
        } else {
            viewModel.resetarParaInicio(context)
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
            abrirCameraDirectamente -> abrirCamera()
            abrirGaleriaDirectamente -> galleryLauncher.launch("image/*")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            // Cabeçalho Principal
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column {
                    Text(
                        text = uiState.tituloFase,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.subtituloFase,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Conteúdo dinâmico com Animações
            AnimatedContent(
                targetState = uiState.fase,
                label = "FaseImportacaoTransition"
            ) { fase ->
                when (fase) {
                    is FaseImportacao.Antecipacao, is FaseImportacao.Metodos -> {
                        PainelCaptura(
                            onTirarFoto = { abrirCamera() },
                            onGaleria = { galleryLauncher.launch("image/*") }
                        )
                    }

                    is FaseImportacao.Processando -> {
                        PainelProcessamento(statusText = uiState.statusTexto)
                    }

                    is FaseImportacao.Recompensa -> {
                        PainelResultado(
                            nomes = fase.nomes,
                            onToggle = { viewModel.alternarSelecao(it) },
                            onConfirmar = {
                                viewModel.iniciarSalvamento(context)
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
                            }
                        )
                    }

                    is FaseImportacao.Salvando -> {
                        PainelProcessamento(statusText = uiState.statusTexto)
                    }

                    is FaseImportacao.Erro -> {
                        PainelErro(
                            mensagem = fase.mensagem,
                            onTirarFoto = { abrirCamera() },
                            onGaleria = { galleryLauncher.launch("image/*") }
                        )
                    }
                }
            }
        }
    }

    if (uiState.mostrarDialogoPro) {
        DialogoPro(
            onDismiss = {
                viewModel.fecharDialogoPro()
                onDismiss()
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
private fun PainelCaptura(
    onTirarFoto: () -> Unit,
    onGaleria: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onTirarFoto,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.btn_digitalizar_camara), style = MaterialTheme.typography.titleMedium)
        }

        OutlinedButton(
            onClick = onGaleria,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.btn_escolher_galeria), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PainelProcessamento(statusText: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            CircularProgressIndicator(strokeWidth = 3.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PainelResultado(
    nomes: List<NomeDetectado>,
    onToggle: (String) -> Unit,
    onConfirmar: () -> Unit
) {
    val selecionadosCount = nomes.count { it.selecionado }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.label_selecionados_count, selecionadosCount, nomes.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LazyColumn(
            modifier = Modifier
                .heightIn(max = 320.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            items(
                items = nomes,
                key = { "${it.nome}_${it.genero}" }
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(item.nome) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.selecionado,
                        onCheckedChange = null
                    )
                    Spacer(Modifier.width(8.dp))

                    val (icon, tint) = when (item.genero) {
                        "H" -> Icons.Outlined.Male to MaterialTheme.colorScheme.primary
                        "M" -> Icons.Outlined.Female to MaterialTheme.colorScheme.tertiary
                        else -> null to MaterialTheme.colorScheme.outline
                    }

                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }

                    Text(
                        text = item.nome,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onConfirmar,
            enabled = selecionadosCount > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.btn_importar_estudantes, selecionadosCount))
        }
    }
}

@Composable
private fun PainelErro(
    mensagem: String,
    onTirarFoto: () -> Unit,
    onGaleria: () -> Unit
) {
    Column {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = mensagem,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        PainelCaptura(onTirarFoto = onTirarFoto, onGaleria = onGaleria)
    }
}

@Composable
private fun DialogoPro(
    onDismiss: () -> Unit,
    onUpgrade: () -> Unit
) {
    val context = LocalContext.current
    val temConexao = remember(context) { NetworkUtils.temInternet(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                if (temConexao) stringResource(R.string.dialogo_pro_titulo)
                else "Sem Conexão à Internet"
            )
        },
        text = {
            Text(
                if (temConexao) stringResource(R.string.dialogo_pro_texto)
                else "A digitalização de nomes por IA necessita de uma ligação ativa à internet. Ligue os dados móveis ou Wi-Fi."
            )
        },
        confirmButton = {
            if (temConexao) {
                Button(onClick = onUpgrade) { Text(stringResource(R.string.btn_obter_pro)) }
            } else {
                Button(onClick = onDismiss) { Text("Entendido") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancelar)) }
        }
    )
}