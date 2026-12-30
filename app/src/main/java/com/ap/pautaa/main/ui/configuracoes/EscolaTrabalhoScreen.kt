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
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.R

/**
 * Ecrã: Escola e Trabalho.
 * Card: Escola e ZIP.
 */
@Composable
fun EscolaTrabalhoScreen(
    onBack: () -> Unit,
    onEscolaAlterada: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val escolaHelper = remember { EscolaHelper(context) }

    var escola by remember { mutableStateOf(escolaHelper.getNomeEscola() ?: "") }
    var zip by remember { mutableStateOf(carregarCampoDoCache(context, "zip")) }

    var salvandoCard by remember { mutableStateOf(false) }

    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    LaunchedEffect(Unit) {
        if (escola.isNotBlank()) {
            onEscolaAlterada(escola)
        }
        carregarPerfilDoFirestore { doc ->
            val novaEscola = doc.getString("nomeEscola") ?: escola
            escola = novaEscola
            zip = doc.getString("zip") ?: zip
            escolaHelper.salvarNomeEscola(novaEscola)
            if (novaEscola.isNotBlank()) {
                onEscolaAlterada(novaEscola)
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
        // Card: Escola e ZIP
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
                            salvandoCard = true
                            val vEscola = escola.trim()
                            val vZip = zip.trim()
                            escolaHelper.salvarNomeEscola(vEscola)
                            guardarCampoPerfil(context, "nomeEscola", vEscola, usuarioNaoAutenticado, erroAoGuardar) { erro1 ->
                                guardarCampoPerfil(context, "zip", vZip, usuarioNaoAutenticado, erroAoGuardar) { erro2 ->
                                    salvandoCard = false
                                    Toast.makeText(context, erro1 ?: erro2 ?: sucesso, Toast.LENGTH_SHORT).show()
                                    if (erro1 == null && vEscola.isNotBlank()) {
                                        onEscolaAlterada(vEscola)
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
