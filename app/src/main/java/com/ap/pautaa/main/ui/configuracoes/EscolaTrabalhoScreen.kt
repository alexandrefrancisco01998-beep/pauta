package com.ap.pautaa.main.ui.configuracoes

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.R
import com.ap.pautaa.main.ui.perfil.PerfilInteracaoViewModel
import com.ap.pautaa.perfil.repositorio.ZipRegisto
import com.google.firebase.auth.FirebaseAuth

/**
 * Ecrã: Escola e Trabalho.
 * Sincroniza Escola e ZIP com o mesmo fluxo de ZipRegisto usado em MinhaZipBottomSheet.
 */
@Composable
fun EscolaTrabalhoScreen(
    onBack: () -> Unit,
    onEscolaAlterada: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val escolaHelper = remember { EscolaHelper(context) }
    val perfilInteracaoViewModel: PerfilInteracaoViewModel = viewModel()
    val userId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

    val registosZip by perfilInteracaoViewModel.ziRegistos
    val registoAtual = registosZip.firstOrNull()

    var escola by remember { mutableStateOf(escolaHelper.getNomeEscola() ?: "") }
    var zip by remember { mutableStateOf("") }
    var salvandoCard by remember { mutableStateOf(false) }

    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    LaunchedEffect(userId) {
        if (userId.isNotBlank()) {
            perfilInteracaoViewModel.carregarZipRegistos(userId)
        }
        if (escola.isNotBlank()) {
            onEscolaAlterada(escola)
        }
        carregarPerfilDoFirestore { doc ->
            val novaEscola = doc.getString("nomeEscola") ?: escola
            if (novaEscola.isNotBlank()) {
                escola = novaEscola
                escolaHelper.salvarNomeEscola(novaEscola)
                onEscolaAlterada(novaEscola)
            }
        }
    }

    LaunchedEffect(registoAtual) {
        registoAtual?.let { atual ->
            if (atual.nomeZip.isNotBlank()) zip = atual.nomeZip
            if (atual.nomeEscola.isNotBlank()) {
                escola = atual.nomeEscola
                escolaHelper.salvarNomeEscola(atual.nomeEscola)
                onEscolaAlterada(atual.nomeEscola)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Escola e ZIP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = escola,
                onValueChange = { escola = it },
                label = { Text(stringResource(R.string.escola)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = zip,
                onValueChange = { zip = it },
                label = { Text(stringResource(R.string.perfil_card_minha_zip)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (salvandoCard) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(
                        onClick = {
                            if (userId.isBlank()) {
                                Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }

                            val vEscola = escola.trim()
                            val vZip = zip.trim()
                            salvandoCard = true
                            escolaHelper.salvarNomeEscola(vEscola)

                            val registoAtualizado = ZipRegisto(
                                id = registoAtual?.id.orEmpty(),
                                nomeZip = vZip,
                                nomeEscola = vEscola,
                                ano = registoAtual?.ano.orEmpty(),
                                duracao = registoAtual?.duracao.orEmpty(),
                                privado = registoAtual?.privado ?: false
                            )

                            // Mantém o espelho de nomeEscola no Firestore para o cabeçalho do perfil,
                            // enquanto o ZIP segue o mesmo registo usado pelo MinhaZipBottomSheet.
                            guardarCampoPerfil(context, "nomeEscola", vEscola, usuarioNaoAutenticado, erroAoGuardar) { erroEscola ->
                                if (registoAtualizado.id.isBlank()) {
                                    perfilInteracaoViewModel.adicionarZipRegisto(userId, vZip, vEscola, "", "", false) { ok ->
                                        salvandoCard = false
                                        val msg = if (ok) sucesso else erroAoGuardar
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        if (ok && vEscola.isNotBlank()) onEscolaAlterada(vEscola)
                                    }
                                } else {
                                    perfilInteracaoViewModel.editarZipRegisto(userId, registoAtualizado.id, vZip, vEscola, registoAtualizado.ano, registoAtualizado.duracao, registoAtualizado.privado) { ok ->
                                        salvandoCard = false
                                        val msg = if (ok) sucesso else erroAoGuardar
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        if (ok && vEscola.isNotBlank()) onEscolaAlterada(vEscola)
                                    }
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
