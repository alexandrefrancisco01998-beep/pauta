package com.ap.pautaa.main.ui.perfil

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovoCertificadoBottomSheet(
    userId: String,
    onDismiss: () -> Unit,
    onSalvo: () -> Unit
) {
    var curso by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf("") }
    var ano by remember { mutableStateOf("") }
    var salvando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    FormBottomSheet(
        titulo = stringResource(R.string.certificado_novo_titulo),
        onDismiss = onDismiss,
        onSalvar = {
            salvando = true
            salvarCertificado(
                userId = userId, curso = curso, nota = nota, ano = ano,
                onSucesso = { salvando = false; onSalvo() },
                onErro = { msg -> salvando = false; erro = msg }
            )
        },
        podeSalvar = nota.isNotBlank() && ano.length == 4 && curso.isNotBlank(),
        salvando = salvando,
        erro = erro
    ) {
        Campo(curso, stringResource(R.string.campo_curso)) { curso = it }
        Campo(nota, stringResource(R.string.campo_nota), numero = true) { nota = it }
        Campo(ano, stringResource(R.string.campo_ano), numero = true) { ano = it.take(4) }
    }
}

private fun salvarCertificado(
    userId: String,
    curso: String,
    nota: String,
    ano: String,
    onSucesso: () -> Unit,
    onErro: (String) -> Unit
) {
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    if (currentUserId == null || currentUserId != userId) {
        onErro("Só podes adicionar certificados ao teu próprio perfil")
        return
    }

    val ref = FirebaseDatabase.getInstance()
        .getReference("userCertificados").child(currentUserId).push()
    val dados = mapOf(
        "curso" to curso,
        "nota" to nota,
        "ano" to ano,
        "privado" to false,
        "timestamp" to System.currentTimeMillis()
    )
    ref.setValue(dados)
        .addOnSuccessListener { onSucesso() }
        .addOnFailureListener { e -> onErro(e.message ?: "Erro ao salvar") }
}
