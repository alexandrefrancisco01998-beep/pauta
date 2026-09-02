package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.SalaRef

@Composable
fun DialogoConfirmacaoDestrutiva(
    titulo: String,
    mensagem: String,
    textoConfirmar: String = "Excluir",
    carregando: Boolean = false,
    textoCarregando: String = "Processando...",
    onConfirmar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!carregando) onDismiss() },
        title = { Text(titulo, fontWeight = FontWeight.Bold) },
        text = {
            if (carregando) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(textoCarregando)
                }
            } else {
                Text(mensagem)
            }
        },
        confirmButton = {
            Button(
                enabled = !carregando,
                onClick = onConfirmar,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(textoConfirmar, color = MaterialTheme.colorScheme.onError)
            }
        },
        dismissButton = {
            TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun DialogoCodigoAcesso(
    nome: String,
    codigo: String,
    classe: String? = null,
    onCopiar: () -> Unit,
    onDismiss: () -> Unit
) {
    val corpo = buildString {
        append(nome)
        if (!classe.isNullOrBlank()) append("\nClasse: $classe")
        append("\n\nCódigo de acesso:\n\n$codigo")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Código da Sala", fontWeight = FontWeight.Bold) },
        text = { Text(corpo) },
        confirmButton = {
            Button(onClick = onCopiar, shape = RoundedCornerShape(8.dp)) {
                Text("Copiar Código")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}

@Composable
fun OpcaoItem(
    icon: ImageVector,
    label: String,
    corTexto: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = corTexto, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = corTexto)
    }
}

@Composable
fun DialogoCriarTurma(
    onConfirmar: (nome: String, descricao: String, classe: String, diretor: String) -> Unit,
    onDismiss: () -> Unit
) {
    TurmaFormDialog(
        title = "Nova turma local",
        initial = null,
        onDismiss = onDismiss,
        onConfirm = onConfirmar
    )
}

@Composable
fun DialogoEditarTurma(
    turma: TurmaEntity,
    onConfirmar: (nome: String, descricao: String, classe: String, diretor: String) -> Unit,
    onDismiss: () -> Unit
) {
    TurmaFormDialog(
        title = "Editar turma",
        initial = turma,
        onDismiss = onDismiss,
        onConfirm = onConfirmar
    )
}

@Composable
private fun TurmaFormDialog(
    title: String,
    initial: TurmaEntity?,
    onDismiss: () -> Unit,
    onConfirm: (nome: String, descricao: String, classe: String, diretor: String) -> Unit
) {
    var nome by remember {
        mutableStateOf(TextFieldValue(initial?.nome ?: "", TextRange(initial?.nome?.length ?: 0)))
    }
    var classe by remember {
        mutableStateOf(TextFieldValue(initial?.classe ?: "", TextRange(initial?.classe?.length ?: 0)))
    }
    var descricao by remember {
        mutableStateOf(TextFieldValue(initial?.descricao ?: "", TextRange(initial?.descricao?.length ?: 0)))
    }
    var diretor by remember {
        mutableStateOf(TextFieldValue(initial?.diretor ?: "", TextRange(initial?.diretor?.length ?: 0)))
    }

    val podeGuardar = nome.text.isNotBlank() && classe.text.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    Button(
                        enabled = podeGuardar,
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            onConfirm(
                                nome.text.trim(),
                                descricao.text.trim(),
                                classe.text.trim(),
                                diretor.text.trim()
                            )
                        }
                    ) {
                        Text("Guardar")
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = nome,
                        onValueChange = { nome = it },
                        label = { Text("Nome da turma *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = classe,
                        onValueChange = { classe = it },
                        label = { Text("Classe *") },
                        placeholder = { Text("Ex: 6ª Classe") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = descricao,
                        onValueChange = { descricao = it },
                        label = { Text("Período / Descrição") },
                        placeholder = { Text("Ex: Manhã") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = diretor,
                        onValueChange = { diretor = it },
                        label = { Text("Director de turma") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
fun DialogoOpcoesTurma(
    nomeTurma: String,
    onEditar: () -> Unit,
    onGerirOnline: () -> Unit,
    onApagar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(nomeTurma, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OpcaoItem(Icons.Outlined.Edit, "Editar", onClick = onEditar)
                OpcaoItem(Icons.Outlined.CloudUpload, "Gerir Online", onClick = onGerirOnline)
                OpcaoItem(
                    Icons.Outlined.Delete,
                    "Apagar",
                    corTexto = MaterialTheme.colorScheme.error,
                    onClick = onApagar
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun DialogoGerirOnline(
    carregando: Boolean,
    onPublicar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!carregando) onDismiss() },
        title = { Text("Gerir Online", fontWeight = FontWeight.Bold) },
        text = {
            if (carregando) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Publicando turma...")
                }
            } else {
                Text("Tem certeza que deseja publicar esta turma online? Os colegas poderão acessá-la através da sua escola.")
            }
        },
        confirmButton = {
            Button(enabled = !carregando, onClick = onPublicar, shape = RoundedCornerShape(8.dp)) {
                Text("Publicar")
            }
        },
        dismissButton = {
            TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun DialogoCriarSala(
    carregando: Boolean,
    onConfirmar: (nome: String, classe: String, descricao: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf(TextFieldValue("")) }
    var classe by remember { mutableStateOf(TextFieldValue("")) }
    var descricao by remember { mutableStateOf(TextFieldValue("")) }

    AlertDialog(
        onDismissRequest = { if (!carregando) onDismiss() },
        title = { Text("Criar Sala na Escola", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome da sala") }, singleLine = true, enabled = !carregando, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(classe, { classe = it }, label = { Text("Classe (ex: 7ª classe)") }, singleLine = true, enabled = !carregando, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição (opcional)") }, singleLine = true, enabled = !carregando, modifier = Modifier.fillMaxWidth())
                if (carregando) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Criando...")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !carregando,
                shape = RoundedCornerShape(8.dp),
                onClick = {
                    if (nome.text.isBlank() || classe.text.isBlank()) return@Button
                    onConfirmar(nome.text.trim(), classe.text.trim(), descricao.text.trim())
                }
            ) { Text("Criar Sala") }
        },
        dismissButton = { TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun DialogoEntrarSala(
    carregando: Boolean,
    onConfirmar: (codigo: String) -> Unit,
    onDismiss: () -> Unit
) {
    var codigo by remember { mutableStateOf(TextFieldValue("")) }

    AlertDialog(
        onDismissRequest = { if (!carregando) onDismiss() },
        title = { Text("Entrar numa Sala", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = codigo,
                    onValueChange = { newValue ->
                        val upper = newValue.text.uppercase()
                        codigo = if (upper != newValue.text) newValue.copy(text = upper) else newValue
                    },
                    label = { Text("Código da sala") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
                if (carregando) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Entrando...")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !carregando,
                shape = RoundedCornerShape(8.dp),
                onClick = { if (codigo.text.isNotBlank()) onConfirmar(codigo.text.trim()) }
            ) { Text("Entrar") }
        },
        dismissButton = { TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun DialogoEditarSala(
    salaRef: SalaRef,
    carregando: Boolean,
    onConfirmar: (nome: String, classe: String, descricao: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf(TextFieldValue(salaRef.nome, TextRange(salaRef.nome.length))) }
    var classe by remember { mutableStateOf(TextFieldValue(salaRef.classe, TextRange(salaRef.classe.length))) }
    var descricao by remember { mutableStateOf(TextFieldValue("")) }

    AlertDialog(
        onDismissRequest = { if (!carregando) onDismiss() },
        title = { Text("Editar Sala", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome da sala") }, singleLine = true, enabled = !carregando, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(classe, { classe = it }, label = { Text("Classe") }, singleLine = true, enabled = !carregando, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição (opcional)") }, singleLine = true, enabled = !carregando, modifier = Modifier.fillMaxWidth())
                if (carregando) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Salvando...")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !carregando,
                shape = RoundedCornerShape(8.dp),
                onClick = {
                    if (nome.text.isBlank() || classe.text.isBlank()) return@Button
                    onConfirmar(nome.text.trim(), classe.text.trim(), descricao.text.trim())
                }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun DialogoOpcoesSala(
    sala: SalaRef,
    souCriador: Boolean,
    onVerCodigo: () -> Unit,
    onInformacoes: () -> Unit,
    onEditar: () -> Unit,
    onApagar: () -> Unit,
    onSair: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${sala.nome} - ${sala.classe}", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OpcaoItem(Icons.Outlined.Info, "Ver Código", onClick = onVerCodigo)
                OpcaoItem(Icons.Outlined.Info, "Informações", onClick = onInformacoes)
                if (souCriador) {
                    OpcaoItem(Icons.Outlined.Edit, "Editar Sala", onClick = onEditar)
                    OpcaoItem(
                        Icons.Outlined.Delete,
                        "Deletar Sala",
                        corTexto = MaterialTheme.colorScheme.error,
                        onClick = onApagar
                    )
                } else {
                    OpcaoItem(
                        Icons.AutoMirrored.Filled.Logout,
                        "Sair da Sala",
                        corTexto = MaterialTheme.colorScheme.error,
                        onClick = onSair
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}

@Composable
fun DialogoInfoSala(
    nome: String,
    carregando: Boolean,
    criadorNome: String?,
    descricao: String?,
    codigo: String?,
    totalMembros: Int?,
    onCopiarCodigo: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(nome, fontWeight = FontWeight.Bold) },
        text = {
            if (carregando || codigo == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Carregando...")
                }
            } else {
                Text(
                    "Criador: ${criadorNome.orEmpty()}\n\n" +
                            "Descrição: ${descricao?.ifBlank { "Sem descrição" } ?: "Sem descrição"}\n\n" +
                            "Código: $codigo\nMembros: ${totalMembros ?: 0}"
                )
            }
        },
        confirmButton = {
            Button(enabled = codigo != null, onClick = onCopiarCodigo, shape = RoundedCornerShape(8.dp)) {
                Text("Copiar Código")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}