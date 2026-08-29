package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno

@Composable
fun AlunoFormDialog(
    title: String,
    initial: Aluno?,
    onDismiss: () -> Unit,
    onConfirm: (nome: String, genero: String, idade: Int, temDef: Boolean, tipoDef: String, ehOrfao: Boolean, tipoOrfao: String) -> Unit
) {
    var nome by remember { mutableStateOf(initial?.nome ?: "") }
    var genero by remember { mutableStateOf(initial?.genero ?: "H") }
    var idadeText by remember { mutableStateOf(initial?.idade?.toString() ?: "") }
    var temDeficiencia by remember { mutableStateOf(initial?.temDeficiencia ?: false) }
    var tipoDeficiencia by remember { mutableStateOf(initial?.tipoDeficiencia ?: "") }
    var ehOrfao by remember { mutableStateOf(initial?.ehOrfao ?: false) }
    var tipoOrfao by remember { mutableStateOf(initial?.tipoOrfao ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = idadeText,
                    onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) idadeText = it },
                    label = { Text("Idade") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Género", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenderPill("Masculino", genero == "H") { genero = "H" }
                    GenderPill("Feminino", genero == "M") { genero = "M" }
                }

                ToggleRow("Órfão(ã)", ehOrfao) { ehOrfao = it }
                AnimatedVisibility(visible = ehOrfao) {
                    OutlinedTextField(
                        value = tipoOrfao,
                        onValueChange = { tipoOrfao = it },
                        label = { Text("Órfão de (Pai / Mãe / Ambos)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ToggleRow("Tem deficiência", temDeficiencia) { temDeficiencia = it }
                AnimatedVisibility(visible = temDeficiencia) {
                    OutlinedTextField(
                        value = tipoDeficiencia,
                        onValueChange = { tipoDeficiencia = it },
                        label = { Text("Tipo de deficiência") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nome.isNotBlank() && idadeText.isNotBlank(),
                onClick = {
                    onConfirm(
                        nome.trim(), genero, idadeText.toIntOrNull() ?: 0,
                        temDeficiencia, tipoDeficiencia.trim(),
                        ehOrfao, tipoOrfao.trim()
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun GenderPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        tween(200), label = "genderPillBg"
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(200), label = "genderPillFg"
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
