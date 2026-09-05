package com.ap.pautaa.main.ui.perfil

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

/**
 * Ecrã "Nova avaliação" — full-screen com toolbar, no mesmo padrão do
 * [NovoCertificadoBottomSheet] (Dialog usePlatformDefaultWidth = false,
 * sem depender de Navigation Compose). Pede Nota, Ano e o PDF da
 * avaliação pedagógica, e grava em userAvaliacoes/{userId}/{id} — o
 * mesmo caminho já lido por [PerfilInteracaoViewModel.carregarAvaliacoes].
 *
 * Chamado a partir de [UltimaAvaliacaoBottomSheet] com um simples
 * `if (mostrarNovaAvaliacao) { ... }`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaAvaliacaoBottomSheet(
    userId: String,
    onDismiss: () -> Unit,
    onSalvo: () -> Unit
) {
    var nota by remember { mutableStateOf("") }
    var ano by remember { mutableStateOf("") }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var tipoPrivacidade by remember { mutableStateOf(TipoPrivacidade.PARTICULAR) }
    var salvando by remember { mutableStateOf(false) }
    var expandedAno by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    val anos = (1990..2026).reversed().map { it.toString() }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> pdfUri = uri }

    val msgErroCampos = stringResource(R.string.erro_preencher_campos_pdf)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.avaliacao_nova_titulo),
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    Icons.Default.ArrowBack,
                                    contentDescription = stringResource(R.string.acao_fechar)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.statusBarsPadding()
                    )
                },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Button(
                            onClick = {
                                if (nota.isBlank() || ano.isBlank() || pdfUri == null) {
                                    erro = msgErroCampos
                                    return@Button
                                }
                                salvando = true
                                salvarAvaliacao(
                                    userId = userId,
                                    nota = nota,
                                    ano = ano,
                                    uri = pdfUri!!,
                                    privado = tipoPrivacidade.privado,
                                    onSucesso = { salvando = false; onSalvo() },
                                    onErro = { msg -> salvando = false; erro = msg }
                                )
                            },
                            enabled = !salvando,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (salvando) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(stringResource(R.string.acao_salvar))
                            }
                        }
                        erro?.let {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .align(Alignment.CenterHorizontally)
                            .size(88.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Assignment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    OutlinedTextField(
                        value = nota,
                        onValueChange = { nota = it },
                        label = { Text(stringResource(R.string.campo_nota)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp)
                    )

                    ExposedDropdownMenuBox(
                        expanded = expandedAno,
                        onExpandedChange = { expandedAno = it },
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        OutlinedTextField(
                            value = ano,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.campo_ano)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedAno) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandedAno,
                            onDismissRequest = { expandedAno = false }
                        ) {
                            anos.forEach { opcao ->
                                DropdownMenuItem(
                                    text = { Text(opcao) },
                                    onClick = { ano = opcao; expandedAno = false }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.acao_anexar_pdf))
                    }

                    pdfUri?.let { uri ->
                        Text(
                            text = uri.lastPathSegment ?: stringResource(R.string.arquivo_generico_pdf),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    SeletorPrivacidade(
                        tipo = tipoPrivacidade,
                        onTipoChange = { tipoPrivacidade = it },
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Faz upload do PDF da avaliação para o Firebase Storage do utilizador
 * logado e grava a referência em userAvaliacoes/{userId}/{id} — mesmo
 * schema (nota, ano, documentUrl, documentName, privado, timestamp) já
 * lido por PerfilInteracaoViewModel.carregarAvaliacoes.
 */
private fun salvarAvaliacao(
    userId: String,
    nota: String,
    ano: String,
    uri: Uri,
    privado: Boolean,
    onSucesso: () -> Unit,
    onErro: (String) -> Unit
) {
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    if (currentUserId == null || currentUserId != userId) {
        onErro("Só podes adicionar avaliações ao teu próprio perfil")
        return
    }

    val storageRef = FirebaseStorage.getInstance().reference
        .child("avaliacoes/$currentUserId/${UUID.randomUUID()}.pdf")

    storageRef.putFile(uri)
        .addOnSuccessListener {
            storageRef.downloadUrl.addOnSuccessListener { downloadUrl ->
                val id = FirebaseDatabase.getInstance()
                    .getReference("userAvaliacoes").child(currentUserId).push().key
                    ?: return@addOnSuccessListener onErro("Erro ao gerar ID")

                val dados = mapOf(
                    "nota" to nota,
                    "ano" to ano,
                    "documentUrl" to downloadUrl.toString(),
                    "documentName" to "avaliacao_$ano.pdf",
                    "privado" to privado,
                    "timestamp" to System.currentTimeMillis()
                )

                FirebaseDatabase.getInstance()
                    .getReference("userAvaliacoes").child(currentUserId).child(id)
                    .setValue(dados)
                    .addOnSuccessListener { onSucesso() }
                    .addOnFailureListener { e -> onErro(e.message ?: "Erro ao salvar") }
            }
        }
        .addOnFailureListener { e -> onErro(e.message ?: "Erro no upload") }
}
