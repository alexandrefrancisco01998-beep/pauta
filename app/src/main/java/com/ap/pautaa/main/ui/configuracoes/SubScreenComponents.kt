package com.ap.pautaa.main.ui.configuracoes

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Helpers e componentes partilhados pelos sub-ecrãs de Configurações
 * (Perfil Público, Conta, Dados Pessoais, Escola/Trabalho, Info Contacto).
 * Substituem, respetivamente: ConfigSubFragment.kt (cabeçalho) e a
 * duplicação de "carregar do cache + Firestore" / "guardar campo" que
 * existia em cada *Fragment.kt antigo.
 */

// ── Activity a partir do Context do Compose (para APIs que pedem Activity, ex.: PerfilDialogHelper) ──
internal fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

// ── Cabeçalho comum — substitui fragment_config_sub.xml / ConfigSubFragment.kt ──
@Composable
internal fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).size(40.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Mesmo "shape" dos cards do ecrã principal de Configurações (cantos 12dp, stroke subtil). */
@Composable
internal fun cardShape(): Modifier = Modifier
    .clip(RoundedCornerShape(12.dp))
    .background(MaterialTheme.colorScheme.surface)
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))

/**
 * Campo de texto com o seu próprio botão "Guardar", replicando o padrão dos
 * sub-fragments antigos: cada campo grava de forma independente, com o
 * botão a dar lugar a um spinner enquanto guarda.
 *
 * Nota: o texto "Guardar" está fixo aqui (tal como estava fixo no layout
 * XML original, não vinha de stringResource) — troca por stringResource
 * se já tiveres esse recurso nas 3 línguas.
 */
@Composable
internal fun EditableFieldCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isSaving: Boolean,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 10.dp, end = 10.dp)
            .then(cardShape())
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = singleLine,
            isError = errorText != null,
            supportingText = errorText?.let { msg -> { Text(msg, color = MaterialTheme.colorScheme.error) } },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = onSave) {
                    Text("Guardar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ── Dados: cache local (perfil_cache) + Firestore (users/{uid}) ──

internal fun carregarCampoDoCache(context: Context, campo: String): String =
    context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE).getString(campo, "") ?: ""

/** Lê o documento users/{uid} uma vez e devolve-o via callback (só corre se existir utilizador autenticado e o doc existir). */
internal fun carregarPerfilDoFirestore(onResult: (DocumentSnapshot) -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    FirebaseFirestore.getInstance().collection("users").document(uid).get()
        .addOnSuccessListener { doc -> if (doc.exists()) onResult(doc) }
}

/** Grava um campo em users/{uid} e atualiza o cache local; onResult recebe null em sucesso ou a mensagem de erro. */
internal fun guardarCampoPerfil(
    context: Context,
    campo: String,
    valor: String,
    onResult: (erro: String?) -> Unit
) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null) {
        onResult("Utilizador não autenticado")
        return
    }
    FirebaseFirestore.getInstance().collection("users").document(uid)
        .update(campo, valor)
        .addOnSuccessListener {
            context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                .edit().putString(campo, valor).apply()
            onResult(null)
        }
        .addOnFailureListener { e -> onResult(e.message ?: "Erro ao guardar") }
}
