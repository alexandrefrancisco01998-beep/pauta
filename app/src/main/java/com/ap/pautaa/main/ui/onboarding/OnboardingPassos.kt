package com.ap.pautaa.main.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/* ════════════════════════════════════════════════════════════════════════
 *  PASSO 1 — CRIAR TURMA
 *  Mesmos 4 campos do DialogoCriarTurma existente (nome, classe, descrição,
 *  diretor), só que como tela cheia em vez de dialog.
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
internal fun PassoCriarTurma(
    carregando: Boolean,
    erro: String?,
    onConfirmar: (nome: String, classe: String, descricao: String, diretor: String) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var diretor by remember { mutableStateOf("") }

    val podeContinuar = nome.isNotBlank() && classe.isNotBlank() && !carregando

    PassoScaffold(
        titulo = "Crie a sua primeira turma",
        subtitulo = "É a partir dela que você organiza disciplinas, alunos e pautas.",
        erro = erro,
        botaoTexto = "Continuar",
        botaoHabilitado = podeContinuar,
        carregando = carregando,
        onBotaoClick = { onConfirmar(nome, classe, descricao, diretor) }
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = { Text("Nome da turma") },
            placeholder = { Text("Ex: 10ª Classe A") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = classe,
            onValueChange = { classe = it },
            label = { Text("Classe") },
            placeholder = { Text("Ex: 10ª") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = diretor,
            onValueChange = { diretor = it },
            label = { Text("Diretor(a) de turma (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = descricao,
            onValueChange = { descricao = it },
            label = { Text("Descrição (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  PASSO 2 — CRIAR DISCIPLINA
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
internal fun PassoCriarDisciplina(
    nomeTurma: String,
    carregando: Boolean,
    erro: String?,
    onConfirmar: (nome: String, professor: String, cargaHoraria: String, detalhes: String) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var professor by remember { mutableStateOf("") }
    var cargaHoraria by remember { mutableStateOf("") }
    var detalhes by remember { mutableStateOf("") }

    val podeContinuar = nome.isNotBlank() && !carregando

    PassoScaffold(
        titulo = "Adicione uma disciplina",
        subtitulo = if (nomeTurma.isNotBlank()) {
            "Primeira disciplina de \"$nomeTurma\"."
        } else {
            "Toda turma precisa de ao menos uma disciplina."
        },
        erro = erro,
        botaoTexto = "Continuar",
        botaoHabilitado = podeContinuar,
        carregando = carregando,
        onBotaoClick = { onConfirmar(nome, professor, cargaHoraria, detalhes) }
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = { Text("Nome da disciplina") },
            placeholder = { Text("Ex: Matemática") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = professor,
            onValueChange = { professor = it },
            label = { Text("Professor (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = cargaHoraria,
            onValueChange = { cargaHoraria = it },
            label = { Text("Carga horária (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = detalhes,
            onValueChange = { detalhes = it },
            label = { Text("Detalhes (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  PASSO 3 — CRIAR ALUNO
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
internal fun PassoCriarAluno(
    nomeTurma: String,
    carregando: Boolean,
    erro: String?,
    onConfirmar: (nome: String, genero: String, idade: Int) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var genero by remember { mutableStateOf("H") }
    var idadeText by remember { mutableStateOf("") }

    val idade = idadeText.toIntOrNull()
    val podeContinuar = nome.isNotBlank() && idade != null && !carregando

    PassoScaffold(
        titulo = "Adicione o primeiro aluno",
        subtitulo = if (nomeTurma.isNotBlank()) {
            "Quem estuda em \"$nomeTurma\"?"
        } else {
            "Você pode adicionar o resto da turma depois."
        },
        erro = erro,
        botaoTexto = "Concluir",
        botaoHabilitado = podeContinuar,
        carregando = carregando,
        onBotaoClick = { onConfirmar(nome, genero, idade ?: 0) }
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = { Text("Nome do aluno") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = idadeText,
            onValueChange = { texto -> if (texto.all { it.isDigit() }) idadeText = texto },
            label = { Text("Idade") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        SeletorGenero(generoSelecionado = genero, onGeneroChange = { genero = it })
    }
}

@Composable
private fun SeletorGenero(generoSelecionado: String, onGeneroChange: (String) -> Unit) {
    Column {
        Text(
            text = "Gênero",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("H" to "Masculino", "M" to "Feminino").forEach { (valor, rotulo) ->
                androidx.compose.material3.FilterChip(
                    selected = generoSelecionado == valor,
                    onClick = { onGeneroChange(valor) },
                    label = { Text(rotulo) }
                )
            }
        }
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  PASSO FINAL — RESUMO
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
internal fun PassoConcluido(
    nomeTurma: String,
    nomeDisciplina: String?,
    nomeAluno: String?,
    onFinalizar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.height(72.dp)
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = if (nomeTurma.isNotBlank()) "Tudo pronto! 🎉" else "Vamos começar!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))

        val resumo = buildList {
            if (nomeTurma.isNotBlank()) add("Turma \"$nomeTurma\" criada")
            if (nomeDisciplina != null) add("Disciplina \"$nomeDisciplina\" adicionada")
            if (nomeAluno != null) add("Aluno \"$nomeAluno\" adicionado")
        }

        if (resumo.isNotEmpty()) {
            Text(
                text = resumo.joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        } else {
            Text(
                text = "Você pode criar sua turma, disciplinas e alunos quando quiser, a partir do Início.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = onFinalizar,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("Ir para o Início", fontWeight = FontWeight.SemiBold)
        }
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  SCAFFOLD COMPARTILHADO ENTRE OS PASSOS 1–3
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
private fun PassoScaffold(
    titulo: String,
    subtitulo: String,
    erro: String?,
    botaoTexto: String,
    botaoHabilitado: Boolean,
    carregando: Boolean,
    onBotaoClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = titulo,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitulo,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))

        content()

        if (erro != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = erro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = onBotaoClick,
            enabled = botaoHabilitado,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (carregando) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(botaoTexto, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(0.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.height(18.dp)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
