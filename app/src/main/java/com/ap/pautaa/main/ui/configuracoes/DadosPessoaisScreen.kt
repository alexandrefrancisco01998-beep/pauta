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
import com.ap.pautaa.R

/**
 * Ecrã: Dados Pessoais — substitui DadosPessoaisFragment.kt.
 * Campos: Especialidade (obrigatório), Bio / Sobre mim.
 */
@Composable
fun DadosPessoaisScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var especialidade by remember { mutableStateOf(carregarCampoDoCache(context, "specialty")) }
    var bio by remember { mutableStateOf(carregarCampoDoCache(context, "about")) }
    var erroEspecialidade by remember { mutableStateOf<String?>(null) }
    var salvandoEspecialidade by remember { mutableStateOf(false) }
    var salvandoBio by remember { mutableStateOf(false) }

    val obrigatorio = stringResource(R.string.campo_obrigatorio)
    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    LaunchedEffect(Unit) {
        carregarPerfilDoFirestore { doc ->
            especialidade = doc.getString("specialty") ?: especialidade
            bio = doc.getString("about") ?: bio
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        EditableFieldCard(
            label = stringResource(R.string.especialidade),
            value = especialidade,
            onValueChange = { especialidade = it; erroEspecialidade = null },
            isSaving = salvandoEspecialidade,
            errorText = erroEspecialidade,
            onSave = {
                val v = especialidade.trim()
                if (v.isEmpty()) {
                    erroEspecialidade = obrigatorio
                } else {
                    salvandoEspecialidade = true
                    guardarCampoPerfil(context, "specialty", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoEspecialidade = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )

        EditableFieldCard(
            label = stringResource(R.string.bio_sobre_mim),
            value = bio,
            onValueChange = { bio = it },
            isSaving = salvandoBio,
            singleLine = false,
            onSave = {
                salvandoBio = true
                guardarCampoPerfil(context, "about", bio.trim(), usuarioNaoAutenticado, erroAoGuardar) { erro ->
                    salvandoBio = false
                    Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}
