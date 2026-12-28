package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LogoUniversidadeImage(nomeOuCurso = curso, tamanho = 44.dp)
                Box(modifier = Modifier.weight(1f)) {
                    Campo(curso, stringResource(R.string.campo_curso)) { curso = it }
                }
            }

            val sugestoes = remember(curso) {
                if (curso.isBlank()) emptyList()
                else UniversidadeLogoManager.TODAS_UNIVERSIDADES.filter { univ ->
                    univ.nome.contains(curso, ignoreCase = true) || univ.id.contains(curso, ignoreCase = true)
                }.take(4)
            }

            if (sugestoes.isNotEmpty() && !sugestoes.any { it.nome.equals(curso, ignoreCase = true) }) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        sugestoes.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { curso = item.nome }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LogoUniversidadeImage(nomeOuCurso = item.nome, tamanho = 32.dp)
                                Text(item.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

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
