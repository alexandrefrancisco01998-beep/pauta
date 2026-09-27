package com.ap.pautaa.main.ui.configuracoes

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.R

/**
 * Ecrã: Escola e Trabalho — substitui EscolaTrabalhoFragment.kt.
 * Campos: Nome da escola, Província, Distrito.
 *
 * Quando o nome da escola é guardado com sucesso, invoca onEscolaAlterada
 * para que o App.kt atualize o estado partilhado (escolaNome) que a
 * TopBar e a HomeScreen já observam — sem depender de HomeFragment.
 */
@Composable
fun EscolaTrabalhoScreen(
    onBack: () -> Unit,
    onEscolaAlterada: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val escolaHelper = remember { EscolaHelper(context) }

    var escola by remember { mutableStateOf(escolaHelper.getNomeEscola() ?: "") }
    var provincia by remember { mutableStateOf(carregarCampoDoCache(context, "provincia")) }
    var distrito by remember { mutableStateOf(carregarCampoDoCache(context, "distrito")) }
    var erroEscola by remember { mutableStateOf<String?>(null) }
    var erroProvincia by remember { mutableStateOf<String?>(null) }
    var erroDistrito by remember { mutableStateOf<String?>(null) }
    var salvandoEscola by remember { mutableStateOf(false) }
    var salvandoProvincia by remember { mutableStateOf(false) }
    var salvandoDistrito by remember { mutableStateOf(false) }

    val obrigatorio = stringResource(R.string.campo_obrigatorio)
    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    // Se já existir um nome de escola no cache local, reflete imediatamente
    // na TopBar/HomeScreen sem esperar o professor entrar nesta tela e
    // salvar manualmente.
    LaunchedEffect(Unit) {
        if (escola.isNotBlank()) {
            onEscolaAlterada(escola)
        }
        carregarPerfilDoFirestore { doc ->
            val novaEscola = doc.getString("nomeEscola") ?: escola
            escola = novaEscola
            provincia = doc.getString("provincia") ?: provincia
            distrito = doc.getString("distrito") ?: distrito
            escolaHelper.salvarNomeEscola(novaEscola)
            if (novaEscola.isNotBlank()) {
                // Notifica App.kt para atualizar o nome na TopBar/HomeScreen
                // mesmo quando o valor vem do Firestore, sem o professor
                // precisar salvar manualmente nesta tela.
                onEscolaAlterada(novaEscola)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        EditableFieldCard(
            label = stringResource(R.string.escola),
            value = escola,
            onValueChange = { escola = it; erroEscola = null },
            isSaving = salvandoEscola,
            errorText = erroEscola,
            onSave = {
                val v = escola.trim()
                if (v.isEmpty()) {
                    erroEscola = obrigatorio
                } else {
                    salvandoEscola = true
                    escolaHelper.salvarNomeEscola(v)
                    guardarCampoPerfil(context, "nomeEscola", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoEscola = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                        if (erro == null) {
                            // Notifica App.kt para atualizar o nome na TopBar/HomeScreen
                            onEscolaAlterada(v)
                        }
                    }
                }
            }
        )

        EditableFieldCard(
            label = stringResource(R.string.provincia),
            value = provincia,
            onValueChange = { provincia = it; erroProvincia = null },
            isSaving = salvandoProvincia,
            errorText = erroProvincia,
            onSave = {
                val v = provincia.trim()
                if (v.isEmpty()) {
                    erroProvincia = obrigatorio
                } else {
                    salvandoProvincia = true
                    guardarCampoPerfil(context, "provincia", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoProvincia = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )

        EditableFieldCard(
            label = stringResource(R.string.distrito),
            value = distrito,
            onValueChange = { distrito = it; erroDistrito = null },
            isSaving = salvandoDistrito,
            errorText = erroDistrito,
            onSave = {
                val v = distrito.trim()
                if (v.isEmpty()) {
                    erroDistrito = obrigatorio
                } else {
                    salvandoDistrito = true
                    guardarCampoPerfil(context, "distrito", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoDistrito = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}
