package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaManager
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.Calendar

// ─────────────────────────────────────────────────────────
//  MODELO UNIFICADO — turma local, sala criada ou sala onde entrei
// ─────────────────────────────────────────────────────────

private enum class OrigemItemHome { LOCAL, CRIADA_NA_ESCOLA, MEMBRO_NA_ESCOLA }

private data class ItemHome(
    val origem: OrigemItemHome,
    val nome: String,
    val classe: String,
    val descricao: String,
    val turmaLocal: TurmaEntity? = null,
    val sala: Sala? = null
) {
    val chaveUnica: String
        get() = when (origem) {
            OrigemItemHome.LOCAL -> "local_${turmaLocal?.id}"
            else -> "sala_${sala?.id}"
        }
}

@Composable
fun HomeScreen(
    escolaNome: String = "",
    onDisciplina: (TurmaEntity) -> Unit,
    onAlunos: (TurmaEntity) -> Unit,
    onPauta: (TurmaEntity) -> Unit,
    onPresenca: (TurmaEntity) -> Unit,
    onExames: (TurmaEntity) -> Unit,
    onMapas: (TurmaEntity) -> Unit,
    onHorario: (TurmaEntity) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val viewModel: TurmaViewModel = viewModel(factory = TurmaViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsState()

    // Manager e estado das salas remotas (criadas na escola + onde sou membro)
    val salaManager = remember {
        runCatching { SalaManager(context) }.getOrNull()
    }
    var salasCriadas by remember { mutableStateOf<List<Sala>>(emptyList()) }
    var salasMembro by remember { mutableStateOf<List<Sala>>(emptyList()) }

    // Fluxo em tempo real: assim que "entrar por código" ou "criar na escola"
    // grava a referência no Firestore, este listener dispara sozinho e
    // atualiza o HomeScreen — não é preciso recarregar manualmente.
    // Protegido: sem Firebase inicializado ou sem sessão, o Home mostra só
    // as turmas locais em vez de crashar.
    LaunchedEffect(salaManager) {
        if (salaManager == null) return@LaunchedEffect
        runCatching {
            salaManager.fluxoMinhasSalas()
                .catch { /* sem sessão ou erro de rede — mantém últimas salas conhecidas */ }
                .collect { refs ->
                    val salasCompletas = runCatching { salaManager.buscarSalasPorRefs(refs) }
                        .getOrDefault(emptyList())
                    salasCriadas = salasCompletas.filter { sala ->
                        refs.find { it.salaId == sala.id }?.tipo == "criador"
                    }
                    salasMembro = salasCompletas.filter { sala ->
                        refs.find { it.salaId == sala.id }?.tipo != "criador"
                    }
                }
        }
    }

    // Estado do diálogo "Criar localmente"
    var mostrarDialogoCriar by remember { mutableStateOf(false) }

    // Estado do diálogo "Entrar por código"
    var mostrarDialogoEntrar by remember { mutableStateOf(false) }
    var entrandoNaSala by remember { mutableStateOf(false) }
    var erroEntrar by remember { mutableStateOf<String?>(null) }

    // Estado do diálogo "Criar na minha escola"
    var mostrarDialogoCriarNaEscola by remember { mutableStateOf(false) }
    var criandoSala by remember { mutableStateOf(false) }
    var erroCriarSala by remember { mutableStateOf<String?>(null) }
    var salaCriadaComSucesso by remember { mutableStateOf<Sala?>(null) }

    val turmasLocais = uiState.turmas

    val itensHome = remember(turmasLocais, salasCriadas, salasMembro) {
        turmasLocais.map { turma ->
            ItemHome(
                origem = OrigemItemHome.LOCAL,
                nome = turma.nome,
                classe = turma.classe,
                descricao = turma.descricao,
                turmaLocal = turma
            )
        } + salasCriadas.map { sala ->
            ItemHome(
                origem = OrigemItemHome.CRIADA_NA_ESCOLA,
                nome = sala.nome,
                classe = sala.classe,
                descricao = sala.descricao,
                sala = sala
            )
        } + salasMembro.map { sala ->
            ItemHome(
                origem = OrigemItemHome.MEMBRO_NA_ESCOLA,
                nome = sala.nome,
                classe = sala.classe,
                descricao = sala.descricao,
                sala = sala
            )
        }
    }

    if (mostrarDialogoCriar) {
        DialogoCriarTurma(
            onConfirmar = { nome, descricao, classe, diretor ->
                viewModel.addTurma(nome, descricao, classe, diretor)
                mostrarDialogoCriar = false
            },
            onDismiss = { mostrarDialogoCriar = false }
        )
    }

    if (mostrarDialogoEntrar) {
        DialogoEntrarSala(
            carregando = entrandoNaSala,
            mensagemErro = erroEntrar,
            onConfirmar = { codigo ->
                if (salaManager == null) {
                    erroEntrar = "Serviço indisponível no momento. Tente novamente."
                } else {
                    erroEntrar = null
                    entrandoNaSala = true
                    coroutineScope.launch {
                        val resultado = runCatching { salaManager.entrarNaSala(codigo) }
                            .getOrElse { Result.failure(it) }
                        entrandoNaSala = false
                        resultado.onSuccess {
                            mostrarDialogoEntrar = false
                        }
                        resultado.onFailure { erro ->
                            erroEntrar = erro.message ?: "Não foi possível entrar na sala"
                        }
                    }
                }
            },
            onDismiss = {
                if (!entrandoNaSala) {
                    mostrarDialogoEntrar = false
                    erroEntrar = null
                }
            }
        )
    }

    if (mostrarDialogoCriarNaEscola) {
        DialogoCriarSalaNaEscola(
            carregando = criandoSala,
            mensagemErro = erroCriarSala,
            onConfirmar = { nome, classe, descricao ->
                if (salaManager == null) {
                    erroCriarSala = "Serviço indisponível no momento. Tente novamente."
                } else {
                    erroCriarSala = null
                    criandoSala = true
                    coroutineScope.launch {
                        val resultado = runCatching {
                            salaManager.criarSala(nome = nome, classe = classe, descricao = descricao)
                        }.getOrElse { Result.failure(it) }
                        criandoSala = false
                        resultado.onSuccess { sala ->
                            mostrarDialogoCriarNaEscola = false
                            salaCriadaComSucesso = sala
                        }
                        resultado.onFailure { erro ->
                            erroCriarSala = erro.message ?: "Não foi possível criar a sala"
                        }
                    }
                }
            },
            onDismiss = {
                if (!criandoSala) {
                    mostrarDialogoCriarNaEscola = false
                    erroCriarSala = null
                }
            }
        )
    }

    salaCriadaComSucesso?.let { sala ->
        DialogoCodigoSalaCriada(
            sala = sala,
            onFechar = { salaCriadaComSucesso = null }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            item {
                CabecalhoEscola(
                    escolaNome = escolaNome,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            if (itensHome.isNotEmpty()) {
                items(itensHome, key = { it.chaveUnica }) { item ->
                    when (item.origem) {
                        OrigemItemHome.LOCAL -> {
                            val turma = item.turmaLocal!!
                            CardTurma(
                                turma = turma,
                                onDisciplina = { onDisciplina(turma) },
                                onAlunos = { onAlunos(turma) },
                                onPauta = { onPauta(turma) },
                                onPresenca = { onPresenca(turma) },
                                onExames = { onExames(turma) },
                                onMapas = { onMapas(turma) },
                                onHorario = { onHorario(turma) },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                        OrigemItemHome.CRIADA_NA_ESCOLA, OrigemItemHome.MEMBRO_NA_ESCOLA -> {
                            CardSala(
                                sala = item.sala!!,
                                souCriador = item.origem == OrigemItemHome.CRIADA_NA_ESCOLA,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

        }

        var speedDialExpandido by remember { mutableStateOf(false) }

        if (speedDialExpandido) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { speedDialExpandido = false }
            )
        }

        HomeSpeedDial(
            expandido = speedDialExpandido,
            onExpandidoChange = { speedDialExpandido = it },
            onEntrarNaTurma = {
                speedDialExpandido = false
                mostrarDialogoEntrar = true
            },
            onCriarNaEscola = {
                speedDialExpandido = false
                mostrarDialogoCriarNaEscola = true
            },
            onCriarLocalmente = {
                speedDialExpandido = false
                mostrarDialogoCriar = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────
//  CABEÇALHO — escola ou saudação por hora do dia
// ─────────────────────────────────────────────────────────

@Composable
private fun CabecalhoEscola(escolaNome: String, modifier: Modifier = Modifier) {
    // Quando não há escola definida, a TopBar mostra "Escola" genérico
    // e aqui mostramos a saudação personalizada por hora do dia.
    // Quando há escola, a TopBar já a mostra — não duplicamos aqui.
    if (escolaNome.isNotBlank()) return

    val hora = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val saudacao = remember(hora) {
        when (hora) {
            in 5..11  -> "Bom dia, senhor professor"
            in 12..17 -> "Boa tarde, senhor professor"
            else      -> "Boa noite, senhor professor"
        }
    }

    Column(modifier = modifier) {
        Text(
            text = saudacao,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Defina a sua escola em Configurações",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ─────────────────────────────────────────────────────────
//  DIÁLOGO CRIAR TURMA LOCALMENTE
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoCriarTurma(
    onConfirmar: (nome: String, descricao: String, classe: String, diretor: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var diretor by remember { mutableStateOf("") }
    var erroNome by remember { mutableStateOf(false) }
    var erroClasse by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova turma local") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; erroNome = false },
                    label = { Text("Nome da turma *") },
                    isError = erroNome,
                    supportingText = if (erroNome) ({ Text("Campo obrigatório") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = classe,
                    onValueChange = { classe = it; erroClasse = false },
                    label = { Text("Classe *") },
                    isError = erroClasse,
                    supportingText = if (erroClasse) ({ Text("Campo obrigatório") }) else null,
                    singleLine = true,
                    placeholder = { Text("Ex: 6ª Classe") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    label = { Text("Período / Descrição") },
                    singleLine = true,
                    placeholder = { Text("Ex: Manhã") },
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
            }
        },
        confirmButton = {
            TextButton(onClick = {
                erroNome = nome.isBlank()
                erroClasse = classe.isBlank()
                if (!erroNome && !erroClasse) {
                    onConfirmar(nome.trim(), descricao.trim(), classe.trim(), diretor.trim())
                }
            }) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  DIÁLOGO ENTRAR NUMA TURMA POR CÓDIGO
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoEntrarSala(
    carregando: Boolean,
    mensagemErro: String?,
    onConfirmar: (codigo: String) -> Unit,
    onDismiss: () -> Unit
) {
    var codigo by remember { mutableStateOf("") }
    var erroCodigo by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entrar numa turma") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Peça o código de acesso ao professor que criou a turma na escola.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = codigo,
                    onValueChange = {
                        codigo = it.uppercase()
                        erroCodigo = false
                    },
                    label = { Text("Código da sala *") },
                    isError = erroCodigo,
                    supportingText = if (erroCodigo) ({ Text("Informe o código") }) else null,
                    singleLine = true,
                    enabled = !carregando,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )
                if (mensagemErro != null) {
                    Text(
                        text = mensagemErro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (carregando) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Entrando na sala...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !carregando,
                onClick = {
                    val codigoTrim = codigo.trim()
                    erroCodigo = codigoTrim.isBlank()
                    if (!erroCodigo) {
                        onConfirmar(codigoTrim)
                    }
                }
            ) {
                Text("Entrar")
            }
        },
        dismissButton = {
            TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  DIÁLOGO CRIAR SALA NA ESCOLA
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoCriarSalaNaEscola(
    carregando: Boolean,
    mensagemErro: String?,
    onConfirmar: (nome: String, classe: String, descricao: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var erroNome by remember { mutableStateOf(false) }
    var erroClasse by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Criar na minha escola") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; erroNome = false },
                    label = { Text("Nome da turma *") },
                    isError = erroNome,
                    supportingText = if (erroNome) ({ Text("Campo obrigatório") }) else null,
                    singleLine = true,
                    enabled = !carregando,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = classe,
                    onValueChange = { classe = it; erroClasse = false },
                    label = { Text("Classe *") },
                    isError = erroClasse,
                    supportingText = if (erroClasse) ({ Text("Campo obrigatório") }) else null,
                    singleLine = true,
                    placeholder = { Text("Ex: 6ª Classe") },
                    enabled = !carregando,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    label = { Text("Período / Descrição") },
                    singleLine = true,
                    placeholder = { Text("Ex: Manhã") },
                    enabled = !carregando,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                if (mensagemErro != null) {
                    Text(
                        text = mensagemErro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (carregando) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Criando sala...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !carregando,
                onClick = {
                    erroNome = nome.isBlank()
                    erroClasse = classe.isBlank()
                    if (!erroNome && !erroClasse) {
                        onConfirmar(nome.trim(), classe.trim(), descricao.trim())
                    }
                }
            ) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  DIÁLOGO CÓDIGO DA SALA CRIADA
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoCodigoSalaCriada(
    sala: Sala,
    onFechar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Sala criada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nome: ${sala.nome}")
                Text("Classe: ${sala.classe}")
                Text(
                    text = "Código de acesso:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = sala.codigo,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Compartilhe este código com outros professores.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("OK") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  SPEED DIAL
// ─────────────────────────────────────────────────────────

private data class SpeedDialOpcao(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun HomeSpeedDial(
    expandido: Boolean,
    onExpandidoChange: (Boolean) -> Unit,
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    modifier: Modifier = Modifier
) {
    val opcoes = listOf(
        SpeedDialOpcao("Entrar numa turma", Icons.AutoMirrored.Filled.Login) {
            onEntrarNaTurma()
        },
        SpeedDialOpcao("Criar na minha escola", Icons.Default.School) {
            onExpandidoChange(false)
            onCriarNaEscola()
        },
        SpeedDialOpcao("Criar localmente", Icons.Default.Smartphone) {
            onCriarLocalmente()
        }
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (expandido) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                opcoes.forEach { opcao ->
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable(onClick = opcao.onClick)
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = opcao.icon,
                                contentDescription = opcao.label,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = opcao.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        LargeFloatingActionButton(
            onClick = { onExpandidoChange(!expandido) }
        ) {
            val rotacao = if (expandido) 45f else 0f
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = if (expandido) "Fechar opções" else "Nova turma",
                modifier = Modifier.rotate(rotacao)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CARD TURMA
// ─────────────────────────────────────────────────────────

private data class AtalhoTurma(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun CardTurma(
    turma: TurmaEntity,
    onDisciplina: () -> Unit,
    onAlunos: () -> Unit,
    onPauta: () -> Unit,
    onPresenca: () -> Unit,
    onExames: () -> Unit,
    onMapas: () -> Unit,
    onHorario: () -> Unit,
    modifier: Modifier = Modifier
) {
    val atalhos = listOf(
        AtalhoTurma("Disciplinas", Icons.Default.MenuBook, onDisciplina),
        AtalhoTurma("Alunos", Icons.Default.Groups, onAlunos),
        AtalhoTurma("Pauta", Icons.Default.Assignment, onPauta),
        AtalhoTurma("Presença", Icons.Default.EventAvailable, onPresenca),
        AtalhoTurma("Exames", Icons.Default.Quiz, onExames),
        AtalhoTurma("Mapas", Icons.Default.Map, onMapas)
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = turma.nome,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = turma.classe,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    turma.descricao.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.SyncAlt,
                    contentDescription = "Sincronizar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                atalhos.forEach { atalho ->
                    AtalhoBotao(atalho)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable(onClick = onHorario)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Horário",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CARD SALA (Firestore) — criada na escola ou onde sou membro
// ─────────────────────────────────────────────────────────

@Composable
private fun CardSala(
    sala: Sala,
    souCriador: Boolean,
    modifier: Modifier = Modifier
) {
    val atalhosLabels = listOf(
        "Disciplinas" to Icons.Default.MenuBook,
        "Alunos" to Icons.Default.Groups,
        "Pauta" to Icons.Default.Assignment,
        "Presença" to Icons.Default.EventAvailable,
        "Exames" to Icons.Default.Quiz,
        "Mapas" to Icons.Default.Map
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = sala.nome,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = sala.classe,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sala.descricao.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (souCriador) "Criada por mim na escola" else "Sala em que participo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "Sala da escola",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                atalhosLabels.forEach { (label, icon) ->
                    AtalhoBotao(AtalhoTurma(label, icon) { /* navegação ainda não implementada */ })
                }
            }
        }
    }
}

@Composable
private fun AtalhoBotao(atalho: AtalhoTurma) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = atalho.onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = atalho.icon,
            contentDescription = atalho.label,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = atalho.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AtalhoNumero(valor: Int, label: String) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$valor",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
