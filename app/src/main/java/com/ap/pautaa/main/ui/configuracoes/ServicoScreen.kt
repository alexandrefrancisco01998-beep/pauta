package com.ap.pautaa.main.ui.configuracoes

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.Calendar

private data class AvaliacaoAnualItem(
    val id: String,
    val ano: String,
    val nota: String,
    val timestamp: Long = 0L
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServicoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val anoAtual = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val categoriasDisponiveis = remember { listOf("DN1", "DN2", "DN3", "DN4", "DN5") }

    // Lista de avaliações anuais
    var avaliacoes by remember { mutableStateOf<List<AvaliacaoAnualItem>>(emptyList()) }
    var dialogoAvaliacaoAberto by remember { mutableStateOf(false) }
    var avaliacaoEmEdicao by remember { mutableStateOf<AvaliacaoAnualItem?>(null) }
    var dialogAno by remember { mutableStateOf("") }
    var dialogNota by remember { mutableStateOf("") }
    var erroDialogAvaliacao by remember { mutableStateOf<String?>(null) }
    var salvandoAvaliacao by remember { mutableStateOf(false) }

    // Categoria
    var categoria by remember { mutableStateOf(carregarCampoDoCache(context, "categoria")) }
    var dialogoCategoriaAberto by remember { mutableStateOf(false) }
    var categoriaTemp by remember { mutableStateOf(categoria) }
    var salvandoCategoria by remember { mutableStateOf(false) }

    // Ano de entrada no Estado
    var anoEntradaEstado by remember {
        mutableStateOf(carregarCampoDoCache(context, "anoInicioServico"))
    }
    var erroAnos by remember { mutableStateOf<String?>(null) }
    var salvandoAnos by remember { mutableStateOf(false) }

    val obrigatorio = stringResource(R.string.campo_obrigatorio)
    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    fun recarregarAvaliacoes() {
        if (currentUserId.isBlank()) return
        FirebaseDatabase.getInstance()
            .getReference("userAvaliacoes")
            .child(currentUserId)
            .get()
            .addOnSuccessListener { snap ->
                val lista = snap.children.mapNotNull { child ->
                    val id = child.key ?: return@mapNotNull null
                    val ano = child.child("ano").value?.toString().orEmpty()
                    val nota = child.child("nota").value?.toString().orEmpty()
                    val ts = (child.child("timestamp").value as? Number)?.toLong() ?: 0L
                    if (ano.isBlank() && nota.isBlank()) null
                    else AvaliacaoAnualItem(id = id, ano = ano, nota = nota, timestamp = ts)
                }.sortedByDescending { it.ano.toIntOrNull() ?: 0 }
                avaliacoes = lista
            }
    }

    LaunchedEffect(currentUserId) {
        carregarPerfilDoFirestore { doc ->
            val catFirestore = doc.getString("categoria")
            if (!catFirestore.isNullOrBlank()) categoria = catFirestore

            val anoFirestore = doc.getString("anoInicioServico")
                ?: doc.getLong("anoInicioServico")?.toString()
                ?: doc.getLong("anosServico")?.let { anos ->
                    (anoAtual - anos.toInt()).coerceIn(1950, anoAtual).toString()
                }
            if (!anoFirestore.isNullOrBlank() && anoEntradaEstado.isBlank()) {
                anoEntradaEstado = anoFirestore.take(4)
            }
        }

        if (currentUserId.isNotBlank()) {
            val db = FirebaseDatabase.getInstance()
            db.getReference("userPerfilData").child(currentUserId).get()
                .addOnSuccessListener { snap ->
                    val catRtdb = snap.child("categoria").value as? String
                    if (!catRtdb.isNullOrBlank()) categoria = catRtdb

                    val anoInicioRaw = when (val v = snap.child("anoInicioServico").value) {
                        is Long -> v.toString()
                        is Int -> v.toString()
                        is String -> v
                        else -> ""
                    }
                    if (anoInicioRaw.isNotBlank()) {
                        anoEntradaEstado = anoInicioRaw.filter(Char::isDigit).take(4)
                    } else {
                        val anosLegado = when (val v = snap.child("anosServico").value) {
                            is Long -> v.toInt()
                            is Int -> v
                            is String -> v.toIntOrNull()
                            else -> null
                        }
                        if (anosLegado != null && anosLegado in 0..60) {
                            anoEntradaEstado = (anoAtual - anosLegado).toString()
                        }
                    }
                }

            db.getReference("trajetoriaEscalao").child(currentUserId).get()
                .addOnSuccessListener { snap ->
                    if (categoria.isBlank()) {
                        val catEscalao = snap.child("categoria_atual").child("categoria").value as? String
                            ?: snap.children.firstOrNull()?.child("categoria")?.value as? String
                            ?: ""
                        if (catEscalao.isNotBlank()) categoria = catEscalao
                    }
                }

            recarregarAvaliacoes()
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
        // 1. Avaliações anuais (lista + botão '+' + caneta de editar em cada ano)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Avaliações anuais",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        avaliacaoEmEdicao = null
                        dialogAno = anoAtual.toString()
                        dialogNota = ""
                        erroDialogAvaliacao = null
                        dialogoAvaliacaoAberto = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Adicionar avaliação"
                    )
                }
            }

            if (avaliacoes.isEmpty()) {
                Text(
                    text = "Nenhuma avaliação registada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                avaliacoes.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${item.ano} · Nota: ${item.nota}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        IconButton(
                            onClick = {
                                avaliacaoEmEdicao = item
                                dialogAno = item.ano
                                dialogNota = item.nota
                                erroDialogAvaliacao = null
                                dialogoAvaliacaoAberto = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar avaliação de ${item.ano}",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Categoria profissional (com caneta para editar)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Categoria profissional",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        categoriaTemp = categoria
                        dialogoCategoriaAberto = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar categoria",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            val subtituloCategoria = if (categoria.isBlank()) {
                "Sem categoria definida"
            } else if (anoEntradaEstado.length == 4) {
                "$categoria · Desde $anoEntradaEstado"
            } else {
                categoria
            }
            Text(
                text = subtituloCategoria,
                style = MaterialTheme.typography.bodyMedium,
                color = if (categoria.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }

        // 3. Ano de entrada no Estado
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.perfil_card_anos_servico),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = anoEntradaEstado,
                onValueChange = { anoEntradaEstado = it.filter(Char::isDigit).take(4); erroAnos = null },
                label = { Text("Ano de entrada no Estado") },
                singleLine = true,
                isError = erroAnos != null,
                supportingText = erroAnos?.let { msg ->
                    { Text(msg, color = MaterialTheme.colorScheme.error) }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (salvandoAnos) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(
                        onClick = {
                            if (currentUserId.isBlank()) {
                                Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            val anoTrim = anoEntradaEstado.trim()
                            val anoInt = anoTrim.toIntOrNull()
                            if (anoTrim.length != 4 || anoInt == null || anoInt !in 1950..anoAtual) {
                                erroAnos = obrigatorio
                                return@TextButton
                            }
                            salvandoAnos = true
                            val db = FirebaseDatabase.getInstance()
                            val agora = System.currentTimeMillis()

                            context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                                .edit()
                                .putString("anoInicioServico", anoTrim)
                                .apply()

                            db.getReference("userPerfilData")
                                .child(currentUserId)
                                .updateChildren(
                                    mapOf<String, Any>(
                                        "anoInicioServico" to anoTrim,
                                        "servicoAtualizadoEm" to agora
                                    )
                                )
                                .addOnSuccessListener {
                                    FirebaseFirestore.getInstance()
                                        .collection("users")
                                        .document(currentUserId)
                                        .set(mapOf("anoInicioServico" to anoTrim), SetOptions.merge())

                                    if (categoria.isNotBlank()) {
                                        db.getReference("trajetoriaEscalao")
                                            .child(currentUserId)
                                            .child("categoria_atual")
                                            .child("data")
                                            .setValue(anoTrim)
                                    }

                                    salvandoAnos = false
                                    Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                                }
                                .addOnFailureListener {
                                    salvandoAnos = false
                                    Toast.makeText(context, erroAoGuardar, Toast.LENGTH_SHORT).show()
                                }
                        }
                    ) {
                        Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Diálogo de adicionar/editar Avaliação
    if (dialogoAvaliacaoAberto) {
        AlertDialog(
            onDismissRequest = { if (!salvandoAvaliacao) dialogoAvaliacaoAberto = false },
            title = {
                Text(if (avaliacaoEmEdicao == null) "Nova avaliação" else "Editar avaliação")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = dialogAno,
                        onValueChange = { dialogAno = it.filter(Char::isDigit).take(4); erroDialogAvaliacao = null },
                        label = { Text(stringResource(R.string.campo_ano)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogNota,
                        onValueChange = { dialogNota = it; erroDialogAvaliacao = null },
                        label = { Text(stringResource(R.string.campo_nota)) },
                        singleLine = true,
                        isError = erroDialogAvaliacao != null,
                        supportingText = erroDialogAvaliacao?.let { msg ->
                            { Text(msg, color = MaterialTheme.colorScheme.error) }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !salvandoAvaliacao,
                    onClick = {
                        if (currentUserId.isBlank()) {
                            Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        val anoTrim = dialogAno.trim()
                        val notaTrim = dialogNota.trim()
                        if (anoTrim.length != 4 || notaTrim.isEmpty()) {
                            erroDialogAvaliacao = obrigatorio
                            return@TextButton
                        }
                        salvandoAvaliacao = true
                        val avRef = FirebaseDatabase.getInstance()
                            .getReference("userAvaliacoes")
                            .child(currentUserId)
                        val destino = avaliacaoEmEdicao?.let { avRef.child(it.id) } ?: avRef.push()
                        destino.setValue(
                            mapOf(
                                "ano" to anoTrim,
                                "nota" to notaTrim,
                                "privado" to false,
                                "timestamp" to System.currentTimeMillis()
                            )
                        ).addOnSuccessListener {
                            salvandoAvaliacao = false
                            dialogoAvaliacaoAberto = false
                            recarregarAvaliacoes()
                            Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                        }.addOnFailureListener {
                            salvandoAvaliacao = false
                            Toast.makeText(context, erroAoGuardar, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !salvandoAvaliacao,
                    onClick = { dialogoAvaliacaoAberto = false }
                ) {
                    Text(stringResource(R.string.acao_cancelar))
                }
            }
        )
    }

    // Diálogo de editar Categoria (DN1–DN5)
    if (dialogoCategoriaAberto) {
        AlertDialog(
            onDismissRequest = { if (!salvandoCategoria) dialogoCategoriaAberto = false },
            title = { Text("Editar categoria") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categoriasDisponiveis.forEach { opcao ->
                        FilterChip(
                            selected = categoriaTemp == opcao,
                            onClick = { categoriaTemp = opcao },
                            label = { Text(opcao, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !salvandoCategoria && categoriaTemp.isNotBlank(),
                    onClick = {
                        if (currentUserId.isBlank()) {
                            Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        val v = categoriaTemp.trim()
                        val anoRef = anoEntradaEstado.filter(Char::isDigit).take(4)
                        val agora = System.currentTimeMillis()
                        salvandoCategoria = true

                        guardarCampoPerfil(
                            context = context,
                            campo = "categoria",
                            valor = v,
                            usuarioNaoAutenticado = usuarioNaoAutenticado,
                            erroAoGuardar = erroAoGuardar
                        ) { erro ->
                            if (erro != null) {
                                salvandoCategoria = false
                                Toast.makeText(context, erro, Toast.LENGTH_SHORT).show()
                                return@guardarCampoPerfil
                            }

                            context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
                                .edit()
                                .putString("categoria", v)
                                .apply()

                            val db = FirebaseDatabase.getInstance()
                            db.getReference("userPerfilData")
                                .child(currentUserId)
                                .updateChildren(mapOf("categoria" to v, "escalao" to v))

                            db.getReference("trajetoriaEscalao")
                                .child(currentUserId)
                                .child("categoria_atual")
                                .setValue(
                                    mapOf(
                                        "categoria" to v,
                                        "data" to anoRef,
                                        "observacao" to if (anoRef.length == 4) "Entrada no Estado: $anoRef" else "",
                                        "timestamp" to agora
                                    )
                                )
                                .addOnSuccessListener {
                                    categoria = v
                                    salvandoCategoria = false
                                    dialogoCategoriaAberto = false
                                    Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                                }
                                .addOnFailureListener {
                                    salvandoCategoria = false
                                    Toast.makeText(context, erroAoGuardar, Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                ) {
                    Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !salvandoCategoria,
                    onClick = { dialogoCategoriaAberto = false }
                ) {
                    Text(stringResource(R.string.acao_cancelar))
                }
            }
        )
    }
}