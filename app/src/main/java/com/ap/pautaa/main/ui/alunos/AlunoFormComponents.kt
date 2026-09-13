package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ap.pautaa.Aluno

// ─────────────────────────────────────────────────────────────────────────────
//  FORMULÁRIO DE ALUNO — tela cheia (Dialog sem largura de plataforma),
//  no mesmo espírito de formulários nativos como "Criar um espaço": seta de
//  voltar + título + ação principal no topo, campos simples abaixo, sem
//  cards ou destaques desnecessários.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AlunoFormDialog(
    title: String,
    initial: Aluno?,
    onDismiss: () -> Unit,
    onConfirm: (
        nome: String, genero: String, idade: Int,
        temDeficiencia: Boolean, tipoDeficiencia: String,
        ehOrfao: Boolean, tipoOrfao: String
    ) -> Unit
) {
    var nome by remember { 
        mutableStateOf(TextFieldValue(initial?.nome ?: "", TextRange(initial?.nome?.length ?: 0))) 
    }
    var genero by remember { mutableStateOf(initial?.genero ?: "H") }
    var idadeText by remember { 
        val text = initial?.idade?.toString() ?: ""
        mutableStateOf(TextFieldValue(text, TextRange(text.length))) 
    }
    var ehOrfao by remember { mutableStateOf(initial?.ehOrfao ?: false) }
    var tipoOrfao by remember { mutableStateOf(initial?.tipoOrfao ?: "") }
    var temDeficiencia by remember { mutableStateOf(initial?.temDeficiencia ?: false) }
    var tipoDeficiencia by remember { mutableStateOf(initial?.tipoDeficiencia ?: "") }

    val podeGuardar = nome.text.isNotBlank() && idadeText.text.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                // Barra superior — só o essencial, sem elevação/sombra.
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
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    Button(
                        enabled = podeGuardar,
                        shape = RoundedCornerShape(50),
                        onClick = {
                            onConfirm(
                                nome.text.trim(), genero, idadeText.text.toIntOrNull() ?: 0,
                                temDeficiencia, tipoDeficiencia.trim(),
                                ehOrfao, tipoOrfao.trim()
                            )
                        }
                    ) { Text("Guardar") }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    OutlinedTextField(
                        value = nome,
                        onValueChange = { nome = it },
                        label = { Text("Nome do aluno") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = idadeText,
                        onValueChange = { 
                            if (it.text.length <= 2 && it.text.all(Char::isDigit)) {
                                idadeText = it 
                            }
                        },
                        label = { Text("Idade") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(0.4f)
                    )

                    GeneroToggle(genero = genero, onChange = { genero = it })

                    HorizontalDivider()

                    // Linhas simples — rótulo + radio Sim/Não, sem card nem
                    // cor de fundo, para não destacar mais do que o necessário.
                    RadioRow("Órfão(ã)", ehOrfao) { ehOrfao = it }
                    AnimatedVisibility(visible = ehOrfao, enter = fadeIn(), exit = fadeOut()) {
                        OpcoesSelector(
                            opcoes = listOf("Pai", "Mãe", "Ambos"),
                            selecionado = tipoOrfao,
                            onChange = { tipoOrfao = it }
                        )
                    }

                    HorizontalDivider()

                    RadioRow("Tem deficiência", temDeficiencia) { temDeficiencia = it }
                    AnimatedVisibility(visible = temDeficiencia, enter = fadeIn(), exit = fadeOut()) {
                        OpcoesSelector(
                            opcoes = listOf(
                                "Física-Motora",
                                "Visual (Cegueira)",
                                "Auditiva (Surdez)",
                                "Intelectual",
                                "Transtornos de Fala",
                                "Hiperatividade",
                                "Autismo",
                                "Mais do que uma Deficiência"
                            ),
                            selecionado = tipoDeficiencia,
                            onChange = { tipoDeficiencia = it }
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
fun GeneroToggle(genero: String, onChange: (String) -> Unit) {
    val isFeminino = genero == "M"
    val corFeminino = Color(0xFFB5006B)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            "Menina",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.clickable { onChange("M") }
        )

        // O ícone dentro do próprio thumb muda conforme o estado:
        // Woman quando checked (Menina), Man quando unchecked (Menino).
        Switch(
            checked = isFeminino,
            onCheckedChange = { checked -> onChange(if (checked) "M" else "H") },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.surface,
                checkedTrackColor = corFeminino,
                uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                uncheckedTrackColor = MaterialTheme.colorScheme.primary
            ),
            thumbContent = {
                Icon(
                    imageVector = if (isFeminino) Icons.Default.Female else Icons.Default.Male,
                    contentDescription = if (isFeminino) "Menina" else "Menino",
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        )

        Text(
            "Menino",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.clickable { onChange("H") }
        )
    }
}

@Composable
fun OpcoesSelector(opcoes: List<String>, selecionado: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        opcoes.forEach { opcao ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChange(opcao) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selecionado == opcao, onClick = { onChange(opcao) })
                Text(opcao, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun RadioRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = checked, onClick = { onChange(true) })
            Text(
                "Sim",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clickable { onChange(true) }
            )
            Spacer(Modifier.width(24.dp))
            RadioButton(selected = !checked, onClick = { onChange(false) })
            Text(
                "Não",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clickable { onChange(false) }
            )
        }
    }
}
