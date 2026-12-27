package com.ap.pautaa.main.ui.perfil

import androidx.compose.runtime.DisposableEffect
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import androidx.compose.foundation.layout.*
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
        titulo = stringResource(R.string.perfil_card_especialidade),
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
            Campo(instituicao, stringResource(R.string.perfil_instituicao_formacao)) { instituicao = it }
            Campo(ano, stringResource(R.string.perfil_ano_conclusao), numero = true) { ano = it.filter(Char::isDigit).take(4) }
            Campo(nivel, stringResource(R.string.perfil_card_categoria)) { nivel = it }
            Campo(area, stringResource(R.string.perfil_especialidade)) { area = it }
        } else Text(especialidadeAtual.ifBlank { stringResource(R.string.perfil_sem_dados) })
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
