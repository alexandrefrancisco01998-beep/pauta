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
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovoCertificadoBottomSheet(
    userId: String,
    onDismiss: () -> Unit,
    onSalvo: () -> Unit
) {
    var instituicao by remember { mutableStateOf("") }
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
                userId = userId, curso = curso, instituicao = instituicao, nota = nota, ano = ano,
                onSucesso = { salvando = false; onSalvo() },
                onErro = { msg -> salvando = false; erro = msg }
            )
        },
        podeSalvar = instituicao.isNotBlank() && curso.isNotBlank() && nota.isNotBlank() && ano.length == 4,
        salvando = salvando,
        erro = erro
    ) {
        // 1. Universidade ou Instituto (com logótipo e sugestões)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LogoUniversidadeImage(nomeOuCurso = instituicao, tamanho = 44.dp)
                Box(modifier = Modifier.weight(1f)) {
                    Campo(instituicao, "Universidade ou Instituto") { instituicao = it }
                }
            }

            val sugestoes = remember(instituicao) {
                if (instituicao.isBlank()) emptyList()
                else UniversidadeLogoManager.TODAS_UNIVERSIDADES.filter { univ ->
                    univ.nome.contains(instituicao, ignoreCase = true) || univ.id.contains(instituicao, ignoreCase = true)
                }.take(4)
            }

            if (sugestoes.isNotEmpty() && !sugestoes.any { it.nome.equals(instituicao, ignoreCase = true) }) {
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
                                    .clickable { instituicao = item.nome }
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

        // 2. Curso
        Campo(curso, stringResource(R.string.campo_curso)) { curso = it }

        // 3. Nota
        Campo(nota, stringResource(R.string.campo_nota), numero = true) { nota = it }

        // 4. Ano
        Campo(ano, stringResource(R.string.campo_ano), numero = true) { ano = it.take(4) }
    }
}

private fun salvarCertificado(
    userId: String,
    curso: String,
    instituicao: String,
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
        "curso" to curso.trim(),
        "instituicao" to instituicao.trim(),
        "nota" to nota.trim(),
        "ano" to ano.trim(),
        "privado" to false,
        "timestamp" to System.currentTimeMillis()
    )
    ref.setValue(dados)
        .addOnSuccessListener { onSucesso() }
        .addOnFailureListener { e -> onErro(e.message ?: "Erro ao salvar") }
}
