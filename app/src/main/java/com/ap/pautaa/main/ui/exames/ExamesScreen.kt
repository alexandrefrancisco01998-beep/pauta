package com.ap.pautaa.main.ui.exames

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.derivedStateOf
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamesScreen(viewModel: ExamesViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var expanded by remember { mutableStateOf(false) }

    // Estado da rolagem para controlar o encolhimento do Spinner
    val lazyListState = rememberLazyListState()

    // O Spinner encolhe/recolhe quando a lista é rolada além do primeiro item
    val showSpinner by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 50
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // ---- Spinner de Disciplinas (Com animação de encolhimento/recolhimento) ----
        AnimatedVisibility(
            visible = showSpinner,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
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
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                    lazyListState = lazyListState,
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
    lazyListState: androidx.compose.foundation.lazy.LazyListState,
    isEducacaoFisica: Boolean,
    onNotaDigitada: (AlunoExame, Int, String) -> Unit,
    onFocoPerdido: (AlunoExame, Int, String) -> Unit
) {
    // Fundo do cabeçalho alterado para corresponder exatamente ao background do Spinner (surfaceVariant)
    val headerColor = MaterialTheme.colorScheme.surfaceVariant
    val headerTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerColor)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CelulaCabecalho("Nº", Modifier.weight(0.5f), headerTextColor)
            CelulaCabecalho("Nome", Modifier.weight(2f), headerTextColor)
            CelulaCabecalho("1ª Chamada", Modifier.weight(1.2f), headerTextColor)
            CelulaCabecalho("2ª Chamada", Modifier.weight(1.2f), headerTextColor)
        }

        if (alunos.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("Nenhum aluno para exibir", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        LazyColumn(
            state = lazyListState,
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
private fun CelulaCabecalho(texto: String, modifier: Modifier, textColor: Color) {
    Text(
        text = texto,
        modifier = modifier.padding(horizontal = 4.dp),
        color = textColor,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, borderColor)
            .padding(vertical = 6.dp),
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
        // 1ª Chamada
        CampoNota(
            valor = aluno.notaExame1,
            erro = aluno.erroExame1,
            enabled = true,
            isEducacaoFisica = isEducacaoFisica,
            modifier = Modifier.weight(1.2f).padding(horizontal = 4.dp),
            onValorChanged = { onNotaDigitada(aluno, 1, it) },
            onFocoPerdido = { onFocoPerdido(aluno, 1, aluno.notaExame1) }
        )
        // 2ª Chamada (Bloqueada se o aluno já realizou a 1ª chamada)
        CampoNota(
            valor = aluno.notaExame2,
            erro = aluno.erroExame2,
            enabled = aluno.podeRealizarExame2,
            isEducacaoFisica = isEducacaoFisica,
            modifier = Modifier.weight(1.2f).padding(horizontal = 4.dp),
            onValorChanged = { onNotaDigitada(aluno, 2, it) },
            onFocoPerdido = { onFocoPerdido(aluno, 2, aluno.notaExame2) }
        )
    }
}

@Composable
private fun CampoNota(
    valor: String,
    erro: String?,
    enabled: Boolean,
    isEducacaoFisica: Boolean,
    modifier: Modifier = Modifier,
    onValorChanged: (String) -> Unit,
    onFocoPerdido: () -> Unit
) {
    var tinhaFoco by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        OutlinedTextField(
            value = valor,
            onValueChange = onValorChanged,
            enabled = enabled,
            singleLine = true,
            isError = erro != null,
            placeholder = { Text(if (isEducacaoFisica) "Nota" else "0-20") },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isEducacaoFisica) KeyboardType.Text else KeyboardType.Decimal
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (tinhaFoco && !focusState.isFocused) {
                        onFocoPerdido()
                    }
                    tinhaFoco = focusState.isFocused
                },
            textStyle = MaterialTheme.typography.bodyMedium
        )
        if (erro != null) {
            Text(
                text = erro,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp)
            )
        }
    }
}