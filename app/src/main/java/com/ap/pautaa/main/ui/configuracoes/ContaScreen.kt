package com.ap.pautaa.main.ui.configuracoes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import com.ap.pautaa.repositorio.PresenceManager
import com.ap.pautaa.PerfilDialogHelper
import com.google.firebase.auth.FirebaseAuth

/**
 * Ecrã: Conta — substitui ContaFragment.kt.
 * Ações: Alterar palavra-passe, Políticas de privacidade, Terminar sessão, Eliminar conta.
 */
@Composable
fun ContaScreen(onBack: () -> Unit, onSessaoTerminada: () -> Unit = onBack) {
    val context = LocalContext.current
    var mostrarDialogoSair by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        ContaAcaoItem(stringResource(R.string.alterar_palavra_passe)) {
            val email = FirebaseAuth.getInstance().currentUser?.email
            if (!email.isNullOrEmpty()) {
                FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnSuccessListener {
                        Toast.makeText(context, context.getString(R.string.email_redefinicao_enviado), Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener { e -> Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show() }
            }
        }

        ContaAcaoItem(stringResource(R.string.politicas_privacidade)) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://beeifpexamesmat.web.app/termos.html")))
        }

        ContaAcaoItem(stringResource(R.string.terminar_sessao)) { mostrarDialogoSair = true }

        ContaAcaoItem(stringResource(R.string.eliminar_conta), corDestrutiva = true) {
            val activity = context.findActivity() ?: return@ContaAcaoItem
            PerfilDialogHelper(activity, onContaApagada = onSessaoTerminada)
                .deletarTodosOsDadosEDeslogar(FirebaseAuth.getInstance())
        }
    }

    if (mostrarDialogoSair) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoSair = false },
            title = { Text(stringResource(R.string.sair_da_conta)) },
            text = { Text(stringResource(R.string.deseja_realmente_sair_da_sua_conta)) },
            confirmButton = {
                TextButton(onClick = {
                    mostrarDialogoSair = false
                    terminarSessao(context, onSessaoTerminada)
                }) { Text(stringResource(R.string.sair)) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoSair = false }) { Text(stringResource(R.string.cancelar)) }
            }
        )
    }
}

/**
 * Marca offline no RTDB, só depois faz signOut. Não reinicia Activity nenhuma —
 * LoginScreen já não é uma Activity separada, é a própria rota Perfil do NavHost
 * reagindo ao signOut() (ver PerfilViewModel.iniciar: uid == null -> precisaLogin = true).
 * onSessaoTerminada apenas fecha as telas de Configurações/Conta para voltar à
 * rota Perfil, onde o LoginScreen já aparece sozinho.
 */
private fun terminarSessao(context: Context, onSessaoTerminada: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val irParaLogin = {
        onSessaoTerminada()
    }
    if (uid != null) {
        PresenceManager.pararComCallback(uid) {
            FirebaseAuth.getInstance().signOut()
            irParaLogin()
        }
    } else {
        FirebaseAuth.getInstance().signOut()
        irParaLogin()
    }
}

@Composable
private fun ContaAcaoItem(titulo: String, corDestrutiva: Boolean = false, onClick: () -> Unit) {
    Text(
        text = titulo,
        color = if (corDestrutiva) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 10.dp, end = 10.dp)
            .then(cardShape())
            .clickable(onClick = onClick)
            .padding(16.dp)
    )
}