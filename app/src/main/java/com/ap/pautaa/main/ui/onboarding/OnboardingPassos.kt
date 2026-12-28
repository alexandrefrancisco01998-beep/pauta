package com.ap.pautaa.main.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.ap.pautaa.main.theme.AppTheme

/* ════════════════════════════════════════════════════════════════════════
 *  PASSO 1 — CRIAR TURMA
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
internal fun PassoCriarTurma(
    carregando: Boolean,
    erro: String?,
    onConfirmar: (
        nome: String,
        classe: String,
        descricao: String,
        diretor: String
    ) -> Unit,
    onAcaoContinuarChange: (PassoAcaoContinuar) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var diretor by remember { mutableStateOf("") }

    val podeContinuar =
        nome.isNotBlank() &&
                classe.isNotBlank() &&
                !carregando

    LaunchedEffect(
        podeContinuar,
        nome,
        classe,
        descricao,
        diretor
    ) {
        onAcaoContinuarChange(
            PassoAcaoContinuar(
                habilitado = podeContinuar,
                onClick = {
                    onConfirmar(
                        nome,
                        classe,
                        descricao,
                        diretor
                    )
                }
            )
        )
    }

    PassoScaffold(
        titulo = stringResource(R.string.onboarding_turma_titulo),
        subtitulo = stringResource(R.string.onboarding_turma_subtitulo),
        erro = erro
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_turma_label_nome
                    )
                )
            },
            placeholder = {
                Text(
                    stringResource(
                        R.string.onboarding_turma_placeholder_nome
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = classe,
            onValueChange = { classe = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_turma_label_classe
                    )
                )
            },
            placeholder = {
                Text(
                    stringResource(
                        R.string.onboarding_turma_placeholder_classe
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = diretor,
            onValueChange = { diretor = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_turma_label_diretor
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = descricao,
            onValueChange = { descricao = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_turma_label_descricao
                    )
                )
            },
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
    onConfirmar: (
        nome: String,
        professor: String,
        cargaHoraria: String,
        detalhes: String
    ) -> Unit,
    onAcaoContinuarChange: (PassoAcaoContinuar) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var professor by remember { mutableStateOf("") }
    var cargaHoraria by remember { mutableStateOf("") }
    var detalhes by remember { mutableStateOf("") }

    val podeContinuar =
        nome.isNotBlank() &&
                !carregando

    LaunchedEffect(
        podeContinuar,
        nome,
        professor,
        cargaHoraria,
        detalhes
    ) {
        onAcaoContinuarChange(
            PassoAcaoContinuar(
                habilitado = podeContinuar,
                onClick = {
                    onConfirmar(
                        nome,
                        professor,
                        cargaHoraria,
                        detalhes
                    )
                }
            )
        )
    }

    PassoScaffold(
        titulo = stringResource(
            R.string.onboarding_disciplina_titulo
        ),
        subtitulo = if (nomeTurma.isNotBlank()) {
            stringResource(
                R.string.onboarding_disciplina_subtitulo_com_turma,
                nomeTurma
            )
        } else {
            stringResource(
                R.string.onboarding_disciplina_subtitulo_sem_turma
            )
        },
        erro = erro
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_disciplina_label_nome
                    )
                )
            },
            placeholder = {
                Text(
                    stringResource(
                        R.string.onboarding_disciplina_placeholder_nome
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = professor,
            onValueChange = { professor = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_disciplina_label_professor
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = cargaHoraria,
            onValueChange = { cargaHoraria = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_disciplina_label_carga_horaria
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = detalhes,
            onValueChange = { detalhes = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_disciplina_label_detalhes
                    )
                )
            },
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
    onConfirmar: (
        nome: String,
        genero: String,
        idade: Int
    ) -> Unit,
    onInserirExemplo: () -> Unit,
    onAcaoContinuarChange: (PassoAcaoContinuar) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var genero by remember { mutableStateOf("H") }
    var idadeText by remember { mutableStateOf("") }

    val idade = idadeText.toIntOrNull()

    val podeContinuar =
        nome.isNotBlank() &&
                idade != null &&
                !carregando

    LaunchedEffect(
        podeContinuar,
        nome,
        genero,
        idadeText
    ) {
        onAcaoContinuarChange(
            PassoAcaoContinuar(
                habilitado = podeContinuar,
                onClick = {
                    onConfirmar(
                        nome,
                        genero,
                        idade ?: 0
                    )
                }
            )
        )
    }

    PassoScaffold(
        titulo = stringResource(
            R.string.onboarding_aluno_titulo
        ),
        subtitulo = if (nomeTurma.isNotBlank()) {
            stringResource(
                R.string.onboarding_aluno_subtitulo_com_turma,
                nomeTurma
            )
        } else {
            stringResource(
                R.string.onboarding_aluno_subtitulo_sem_turma
            )
        },
        erro = erro
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_aluno_label_nome
                    )
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = idadeText,
            onValueChange = { texto ->
                if (texto.all { it.isDigit() }) {
                    idadeText = texto
                }
            },
            label = {
                Text(
                    stringResource(
                        R.string.onboarding_aluno_label_idade
                    )
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        SeletorGenero(
            generoSelecionado = genero,
            onGeneroChange = {
                genero = it
            }
        )

        if (nomeTurma.isNotBlank()) {
            Spacer(Modifier.height(24.dp))

            OutlinedButton(
                onClick = onInserirExemplo,
                enabled = !carregando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Inserir lista de exemplo (${AlunosExemplo.lista.size} alunos)")
            }
        }
    }
}


/* ════════════════════════════════════════════════════════════════════════
 *  SELETOR DE GÉNERO
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
private fun SeletorGenero(
    generoSelecionado: String,
    onGeneroChange: (String) -> Unit
) {
    Column {
        Text(
            text = stringResource(
                R.string.onboarding_aluno_label_genero
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "H" to stringResource(
                    R.string.onboarding_aluno_genero_masculino
                ),
                "M" to stringResource(
                    R.string.onboarding_aluno_genero_feminino
                )
            ).forEach { (valor, rotulo) ->

                FilterChip(
                    selected = generoSelecionado == valor,
                    onClick = {
                        onGeneroChange(valor)
                    },
                    label = {
                        Text(rotulo)
                    }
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
            text = if (nomeTurma.isNotBlank()) {
                stringResource(
                    R.string.onboarding_concluido_titulo_sucesso
                )
            } else {
                stringResource(
                    R.string.onboarding_concluido_titulo_inicio
                )
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        val resumoTurmaStr =
            stringResource(
                R.string.onboarding_concluido_resumo_turma,
                nomeTurma
            )

        val resumoDisciplinaStr =
            stringResource(
                R.string.onboarding_concluido_resumo_disciplina,
                nomeDisciplina ?: ""
            )

        val resumoAlunoStr =
            stringResource(
                R.string.onboarding_concluido_resumo_aluno,
                nomeAluno ?: ""
            )

        val resumo = buildList {
            if (nomeTurma.isNotBlank()) {
                add(resumoTurmaStr)
            }

            if (nomeDisciplina != null) {
                add(resumoDisciplinaStr)
            }

            if (nomeAluno != null) {
                add(resumoAlunoStr)
            }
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
                text = stringResource(
                    R.string.onboarding_concluido_texto_vazio
                ),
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
            Text(
                text = stringResource(
                    R.string.onboarding_btn_inicio
                ),
                fontWeight = FontWeight.SemiBold
            )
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

        Spacer(Modifier.height(24.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun PassoCriarTurmaPreview() {
    AppTheme {
        PassoCriarTurma(
            carregando = false,
            erro = null,
            onConfirmar = { _, _, _, _ -> },
            onAcaoContinuarChange = {}
        )
    }
}