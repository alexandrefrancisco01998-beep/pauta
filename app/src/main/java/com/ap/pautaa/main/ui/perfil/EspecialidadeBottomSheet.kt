package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.DisposableEffect
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EspecialidadeBottomSheet(
    userId: String,
    especialidadeAtual: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var instituicao by remember { mutableStateOf(especialidadeAtual) }
    val formacao = rememberFormacao(userId)
    // Preenchidos quando os dados guardados chegam.
    var ano by remember(formacao) { mutableStateOf(formacao?.ano.orEmpty()) }
    var nivel by remember(formacao) { mutableStateOf(formacao?.nivel.orEmpty()) }
    var area by remember(formacao) { mutableStateOf(formacao?.especialidade.orEmpty()) }
    var salvando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    FormBottomSheet(
        titulo = "Formação",
        onDismiss = onDismiss,
        onSalvar = if (ehDono) {
            {
                salvando = true
                FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
                    .updateChildren(mapOf<String, Any>(
                        "formacaoAno" to ano,
                        "formacaoNivel" to nivel.trim(),
                        "formacaoEspecialidade" to area.trim()
                    ))
                    .addOnSuccessListener {
                        viewModel.salvarEspecialidade(userId, instituicao.trim(), false) { ok ->
                            salvando = false
                            if (ok) onDismiss() else erro = "Erro ao salvar"
                        }
                    }
                    .addOnFailureListener { salvando = false; erro = "Erro ao salvar" }
            }
        } else null,
        podeSalvar = formacao != null && instituicao.isNotBlank() && (ano.isEmpty() || ano.length == 4),
        salvando = salvando,
        erro = erro
    ) {
        if (ehDono) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LogoInstituicaoImage(instituicaoNome = instituicao, tamanho = 44.dp)
                    Box(modifier = Modifier.weight(1f)) {
                        Campo(instituicao, stringResource(R.string.perfil_instituicao_formacao)) { 
                            instituicao = it
                        }
                    }
                }

                val sugestoes = remember(instituicao) {
                    if (instituicao.isBlank()) emptyList()
                    else InstituicaoLogoManager.TODAS_INSTITUICOES.filter { inst ->
                        inst.nome.contains(instituicao, ignoreCase = true)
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
                                    LogoInstituicaoImage(instituicaoNome = item.nome, tamanho = 32.dp)
                                    Text(item.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Campo(ano, stringResource(R.string.perfil_ano_conclusao), numero = true) { ano = it.filter(Char::isDigit).take(4) }

            val opcoesFormacao = listOf("10+1", "12+3", "12+1", "10+3", "Licenciatura")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Formação (ex: 10+1)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    opcoesFormacao.forEach { opt ->
                        FilterChip(
                            selected = area == opt,
                            onClick = { area = opt },
                            label = { Text(opt, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                Campo(area, "Formação (ex: 10+1)") { area = it }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LogoInstituicaoImage(instituicaoNome = especialidadeAtual, tamanho = 44.dp)
                Text(especialidadeAtual.ifBlank { stringResource(R.string.perfil_sem_dados) }, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

data class Formacao(val ano: String = "", val nivel: String = "", val especialidade: String = "")

/** Lê os campos da formação em userPerfilData/{uid}. Devolve null enquanto carrega. */
@Composable
fun rememberFormacao(userId: String): Formacao? {
    var formacao by remember(userId) { mutableStateOf<Formacao?>(null) }
    DisposableEffect(userId) {
        val ref = FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                fun ler(chave: String) = s.child(chave).value as? String ?: ""
                formacao = Formacao(ler("formacaoAno"), ler("formacaoNivel"), ler("formacaoEspecialidade"))
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    return formacao
}
