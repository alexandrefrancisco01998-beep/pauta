package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ComprovativoServico
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

/**
 * Bottom sheet "Anos de Serviço" integrado com ModalBottomSheet nativo M3.
 * - Suporta parada no estado intermediário (skipPartiallyExpanded = false).
 * - Possui Header fixo no topo (TopAppBar) contendo o título e o botão de "Salvar".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnosServicoBottomSheet(
    userId: String,
    anoInicioAtual: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    // Configura o estado do ModalBottomSheet para NÃO ignorar o estado parcialmente expandido
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = false
    )

    val viewModel: PerfilInteracaoViewModel = viewModel()
    val context = LocalContext.current
    var anoInicio by remember { mutableStateOf(anoInicioAtual) }
    var tipoPrivacidadeAno by remember { mutableStateOf(TipoPrivacidade.PARTICULAR) }
    var salvando by remember { mutableStateOf(false) }
    var documentoUri by remember { mutableStateOf<Uri?>(null) }
    var tipoPrivacidadeDoc by remember { mutableStateOf(TipoPrivacidade.PARTICULAR) }
    var enviandoDoc by remember { mutableStateOf(false) }
    var mensagem by remember { mutableStateOf<String?>(null) }
    var comprovativoParaApagar by remember { mutableStateOf<ComprovativoServico?>(null) }

    LaunchedEffect(userId) { viewModel.carregarComprovativosServico(userId) }
    val documentos by viewModel.comprovativosServico

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> documentoUri = uri }

    val anoAtual = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    val anosCalculado = anoInicio.toIntOrNull()?.let { (anoAtual - it).coerceAtLeast(0) }
    val sufixoAnos = stringResource(R.string.sufixo_anos)

    val executarSalvarHeader = {
        salvando = true
        viewModel.salvarAnoInicioServico(userId, anoInicio, tipoPrivacidadeAno.privado) { sucesso ->
            salvando = false
            mensagem = if (sucesso)
                context.getString(R.string.msg_ano_inicio_atualizado)
            else
                context.getString(R.string.erro_generico_salvar)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // --- HEADER FIXO NO TOPO ---
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.perfil_card_anos_servico),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.fechar)
                        )
                    }
                },
                actions = {
                    if (ehDono) {
                        if (salvando) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(24.dp)
                                    .padding(end = 12.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            TextButton(
                                onClick = { executarSalvarHeader() },
                                enabled = anoInicio.length == 4
                            ) {
                                Text(
                                    text = stringResource(R.string.acao_salvar_ano_inicio),
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = anosCalculado?.let { "$it $sufixoAnos" } ?: "—",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = stringResource(R.string.anos_servico_subtitulo),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (ehDono) {
                    OutlinedTextField(
                        value = anoInicio,
                        onValueChange = { anoInicio = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(stringResource(R.string.campo_ano_inicio_atividades)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp)
                    )

                    SeletorPrivacidade(
                        tipo = tipoPrivacidadeAno,
                        onTipoChange = { tipoPrivacidadeAno = it },
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp))

                Text(
                    text = stringResource(R.string.anos_servico_documentos_titulo),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                if (documentos.isEmpty()) {
                    Text(
                        text = stringResource(R.string.anos_servico_sem_documentos),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                    )
                } else {
                    Column {
                        documentos.forEach { doc ->
                            ComprovativoItemRow(
                                comprovativo = doc,
                                ehDono = ehDono,
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(doc.documentUrl)))
                                },
                                onApagar = { comprovativoParaApagar = doc }
                            )
                            HorizontalDivider()
                        }
                    }
                }

                if (ehDono) {
                    OutlinedButton(
                        onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.acao_anexar_comprovativo))
                    }

                    documentoUri?.let { uri ->
                        Text(
                            text = uri.lastPathSegment ?: stringResource(R.string.arquivo_generico_documento),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        SeletorPrivacidade(
                            tipo = tipoPrivacidadeDoc,
                            onTipoChange = { tipoPrivacidadeDoc = it },
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Button(
                            onClick = {
                                enviandoDoc = true
                                enviarComprovativo(userId, uri, tipoPrivacidadeDoc.privado) { sucesso ->
                                    enviandoDoc = false
                                    if (sucesso) documentoUri = null
                                    mensagem = if (sucesso)
                                        context.getString(R.string.msg_documento_enviado)
                                    else
                                        context.getString(R.string.erro_enviar_documento)
                                }
                            },
                            enabled = !enviandoDoc,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Text(
                                if (enviandoDoc) stringResource(R.string.estado_a_enviar)
                                else stringResource(R.string.acao_enviar_documento)
                            )
                        }
                    }
                }

                mensagem?.let {
                    Text(
                        text = it,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }

    comprovativoParaApagar?.let { doc ->
        ConfirmarApagarDialog(
            onConfirmar = {
                viewModel.apagarComprovativoServico(userId, doc.id) {}
                comprovativoParaApagar = null
            },
            onCancelar = { comprovativoParaApagar = null }
        )
    }
}

@Composable
private fun ComprovativoItemRow(
    comprovativo: ComprovativoServico,
    ehDono: Boolean,
    onClick: () -> Unit,
    onApagar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.InsertDriveFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier
                .padding(start = 14.dp)
                .weight(1f)
        ) {
            Text(
                text = comprovativo.titulo.ifBlank { comprovativo.documentName },
                fontSize = 14.sp
            )
            if (comprovativo.ano.isNotBlank()) {
                Text(
                    text = comprovativo.ano,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (ehDono) {
            ItemMenuMaisOpcoes(onApagar = onApagar)
        }
    }
}

private fun enviarComprovativo(
    userId: String,
    uri: Uri,
    privado: Boolean,
    onDone: (Boolean) -> Unit
) {
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    if (currentUserId == null || currentUserId != userId) { onDone(false); return }

    val ref = FirebaseStorage.getInstance().reference
        .child("comprovativos_servico/$currentUserId/${UUID.randomUUID()}")

    ref.putFile(uri)
        .addOnSuccessListener {
            ref.downloadUrl.addOnSuccessListener { url ->
                val id = FirebaseDatabase.getInstance()
                    .getReference("userComprovativosServico").child(currentUserId).push().key
                    ?: return@addOnSuccessListener onDone(false)

                val dados = mapOf(
                    "titulo" to "Comprovativo de Serviço",
                    "ano" to java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString(),
                    "documentUrl" to url.toString(),
                    "documentName" to (uri.lastPathSegment ?: "comprovativo"),
                    "privado" to privado,
                    "timestamp" to System.currentTimeMillis()
                )
                FirebaseDatabase.getInstance()
                    .getReference("userComprovativosServico").child(currentUserId).child(id)
                    .setValue(dados)
                    .addOnSuccessListener { onDone(true) }
                    .addOnFailureListener { onDone(false) }
            }
        }
        .addOnFailureListener { onDone(false) }
}
