package com.ap.pautaa.main.ui.exames

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Tela de Lançamento de Exames — puramente de apresentação.
 *
 * Toda a lógica de negócio e transações (carregar disciplinas/alunos,
 * validar nota, salvar com debounce) vive no ExamesViewModel. Este
 * Composable só observa o StateFlow e repassa eventos do usuário.
 *
 * Layout: Spinner de Disciplinas no topo + tabela única com colunas
 * Nº | Nome | 1ª Chamada | 2ª Chamada (sem card de configurações,
 * sem contadores).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamesScreen(viewModel: ExamesViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {

        // ---- Spinner de Disciplinas ----
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (uiState.disciplinas.isNotEmpty()) expanded = true },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.disciplinaSelecionada?.nome ?: "Selecione a disciplina",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                uiState.disciplinas.forEach { disciplina ->
                    DropdownMenuItem(
                        text = { Text(disciplina.nome) },
                        onClick = {
                            viewModel.selecionarDisciplina(disciplina)
                            expanded = false
                        }
                    )
                }
            }
        }

        // ---- Tabela ----
        when {
            uiState.carregandoDisciplinas || uiState.carregandoAlunos -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            uiState.disciplinaSelecionada == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Nenhuma disciplina encontrada para esta turma",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                TabelaExames(
                    alunos = uiState.alunos,
                    isEducacaoFisica = viewModel.isEducacaoFisica(),
                    onNotaDigitada = { aluno, chamada, texto -> viewModel.onNotaDigitada(aluno, chamada, texto) },
                    onFocoPerdido = { aluno, chamada, texto -> viewModel.onFocoPerdido(aluno, chamada, texto) }
                )
            }
        }
    }
}

@Composable
private fun TabelaExames(
    alunos: List<AlunoExame>,
    isEducacaoFisica: Boolean,
    onNotaDigitada: (AlunoExame, Int, String) -> Unit,
    onFocoPerdido: (AlunoExame, Int, String) -> Unit
) {
    val headerColor = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {

        Row(
            modifier = Modifier.fillMaxWidth().background(headerColor).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CelulaCabecalho("Nº", Modifier.weight(0.5f))
            CelulaCabecalho("Nome", Modifier.weight(2f))
            CelulaCabecalho("1ª Chamada", Modifier.weight(1.2f))
            CelulaCabecalho("2ª Chamada", Modifier.weight(1.2f))
        }

        if (alunos.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("Nenhum aluno para exibir", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(alunos, key = { _, item -> item.alunoId }) { index, aluno ->
                LinhaAluno(
                    numero = index + 1,
                    aluno = aluno,
                    isEducacaoFisica = isEducacaoFisica,
                    borderColor = borderColor,
                    onNotaDigitada = onNotaDigitada,
                    onFocoPerdido = onFocoPerdido
                )
            }
        }
    }
}

@Composable
private fun CelulaCabecalho(texto: String, modifier: Modifier) {
    Text(
        text = texto,
        modifier = modifier.padding(horizontal = 4.dp),
        color = Color.White,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
private fun LinhaAluno(
    numero: Int,
    aluno: AlunoExame,
    isEducacaoFisica: Boolean,
    borderColor: Color,
    onNotaDigitada: (AlunoExame, Int, String) -> Unit,
    onFocoPerdido: (AlunoExame, Int, String) -> Unit
) {
    var texto1 by remember(aluno.alunoId) {
        mutableStateOf(
            when (val nota = aluno.notaExame) {
                is Float -> nota.toString()
                is String -> nota
                else -> ""
            }
        )
    }
    var texto2 by remember(aluno.alunoId) { mutableStateOf("") }
    var erro1 by remember(aluno.alunoId) { mutableStateOf<String?>(null) }
    var erro2 by remember(aluno.alunoId) { mutableStateOf<String?>(null) }

    fun validar(texto: String): String? {
        val t = texto.trim()
        if (t.isEmpty() || isEducacaoFisica) return null
        val nota = t.toFloatOrNull() ?: return "Digite um número válido"
        if (nota < 0 || nota > 20) return "Nota deve estar entre 0 e 20"
        return null
    }

    Row(
        modifier = Modifier.fillMaxWidth().border(0.5.dp, borderColor).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = numero.toString(),
            modifier = Modifier.weight(0.5f).padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = aluno.alunoNome,
            modifier = Modifier.weight(2f).padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2
        )
        CampoNota(
            valor = texto1,
            erro = erro1,
            isEducacaoFisica = isEducacaoFisica,
            modifier = Modifier.weight(1.2f).padding(horizontal = 4.dp),
            onValorChanged = {
                texto1 = it
                erro1 = validar(it)
                onNotaDigitada(aluno, 1, it)
            },
            onFocoPerdido = { onFocoPerdido(aluno, 1, texto1) }
        )
        CampoNota(
            valor = texto2,
            erro = erro2,
            isEducacaoFisica = isEducacaoFisica,
            modifier = Modifier.weight(1.2f).padding(horizontal = 4.dp),
            onValorChanged = {
                texto2 = it
                erro2 = validar(it)
                onNotaDigitada(aluno, 2, it)
            },
            onFocoPerdido = { onFocoPerdido(aluno, 2, texto2) }
        )
    }
}

@Composable
private fun CampoNota(
    valor: String,
    erro: String?,
    isEducacaoFisica: Boolean,
    modifier: Modifier = Modifier,
    onValorChanged: (String) -> Unit,
    onFocoPerdido: () -> Unit
) {
    var tinhaFoco by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = valor,
        onValueChange = onValorChanged,
        enabled = true,
        singleLine = true,
        isError = erro != null,
        supportingText = erro?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
        placeholder = { Text(if (isEducacaoFisica) "Bom/Suf./Insuf." else "0-20") },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isEducacaoFisica) KeyboardType.Text else KeyboardType.Decimal
        ),
        modifier = modifier
            .height(64.dp)
            .onFocusChanged { focusState ->
                if (tinhaFoco && !focusState.isFocused) {
                    onFocoPerdido()
                }
                tinhaFoco = focusState.isFocused
            },
        textStyle = MaterialTheme.typography.bodyMedium
    )
}
