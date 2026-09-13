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
import androidx.compose.ui.text.input.KeyboardType
import com.ap.pautaa.R

/**
 * Ecrã: Informações de Contacto — substitui InfoContactoFragment.kt.
 * Campos: Email, Telefone, WhatsApp.
 */
@Composable
fun InfoContactoScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var email by remember { mutableStateOf(carregarCampoDoCache(context, "email")) }
    var telefone by remember { mutableStateOf(carregarCampoDoCache(context, "telefone")) }
    var whatsapp by remember { mutableStateOf(carregarCampoDoCache(context, "whatsapp")) }
    var erroEmail by remember { mutableStateOf<String?>(null) }
    var erroTelefone by remember { mutableStateOf<String?>(null) }
    var erroWhatsapp by remember { mutableStateOf<String?>(null) }
    var salvandoEmail by remember { mutableStateOf(false) }
    var salvandoTelefone by remember { mutableStateOf(false) }
    var salvandoWhatsapp by remember { mutableStateOf(false) }

    val obrigatorio = stringResource(R.string.campo_obrigatorio)
    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    LaunchedEffect(Unit) {
        carregarPerfilDoFirestore { doc ->
            email = doc.getString("email") ?: email
            telefone = doc.getString("telefone") ?: telefone
            whatsapp = doc.getString("whatsapp") ?: whatsapp
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        EditableFieldCard(
            label = stringResource(R.string.email),
            value = email,
            onValueChange = { email = it; erroEmail = null },
            isSaving = salvandoEmail,
            errorText = erroEmail,
            keyboardType = KeyboardType.Email,
            onSave = {
                val v = email.trim()
                if (v.isEmpty()) {
                    erroEmail = obrigatorio
                } else {
                    salvandoEmail = true
                    guardarCampoPerfil(context, "email", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoEmail = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )

        EditableFieldCard(
            label = stringResource(R.string.telefone),
            value = telefone,
            onValueChange = { telefone = it; erroTelefone = null },
            isSaving = salvandoTelefone,
            errorText = erroTelefone,
            keyboardType = KeyboardType.Phone,
            onSave = {
                val v = telefone.trim()
                if (v.isEmpty()) {
                    erroTelefone = obrigatorio
                } else {
                    salvandoTelefone = true
                    guardarCampoPerfil(context, "telefone", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoTelefone = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )

        EditableFieldCard(
            label = stringResource(R.string.whatsapp),
            value = whatsapp,
            onValueChange = { whatsapp = it; erroWhatsapp = null },
            isSaving = salvandoWhatsapp,
            errorText = erroWhatsapp,
            keyboardType = KeyboardType.Phone,
            onSave = {
                val v = whatsapp.trim()
                if (v.isEmpty()) {
                    erroWhatsapp = obrigatorio
                } else {
                    salvandoWhatsapp = true
                    guardarCampoPerfil(context, "whatsapp", v, usuarioNaoAutenticado, erroAoGuardar) { erro ->
                        salvandoWhatsapp = false
                        Toast.makeText(context, erro ?: sucesso, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}
