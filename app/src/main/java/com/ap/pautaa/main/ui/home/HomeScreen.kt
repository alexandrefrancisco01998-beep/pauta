package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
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
import android.widget.Toast
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.BackupManager
import com.ap.pautaa.TurmaOnlineManager
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaManager
import com.ap.pautaa.sala.SalaRef
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Calendar

@Composable
fun HomeScreen(
    escolaNome: String = "",
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    onDisciplina: (TurmaEntity) -> Unit,
    onAlunos: (TurmaEntity) -> Unit,
    onPauta: (TurmaEntity) -> Unit,
    onPresenca: (TurmaEntity) -> Unit,
    onExames: (TurmaEntity) -> Unit,
    onMapas: (TurmaEntity) -> Unit,
    onHorario: (TurmaEntity) -> Unit
) {
    val context = LocalContext.current
    val viewModel: TurmaViewModel = viewModel(factory = TurmaViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsState()

    val backupManager = remember {
        BackupManager(
            context = context,
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
    }
    val salaManager = remember { SalaManager(context) }
    val firestore = remember { com.google.firebase.firestore.FirebaseFirestore.getInstance() }
    val auth = remember { com.google.firebase.auth.FirebaseAuth.getInstance() }
    val coroutineScope = rememberCoroutineScope()

    // Estado do diálogo "Criar localmente"
    var mostrarDialogoCriar by remember { mutableStateOf(false) }

    // Sala online: criar / entrar por código
    var mostrarDialogoCriarSala by remember { mutableStateOf(false) }
    var mostrarDialogoEntrarSala by remember { mutableStateOf(false) }
    var mostrarDialogoCodigoSala by remember { mutableStateOf(false) }
    var salaCriadaCodigo by remember { mutableStateOf("") }
    var carregandoSala by remember { mutableStateOf(false) }

    // Minhas salas online (Firestore) — separadas por tipo (criador/membro)
    var salasCriador by remember { mutableStateOf<List<SalaRef>>(emptyList()) }
    var salasMembro by remember { mutableStateOf<List<SalaRef>>(emptyList()) }
    var carregandoSalas by remember { mutableStateOf(false) }
    var salaSelecionada by remember { mutableStateOf<SalaRef?>(null) }
    var mostrarOpcoesSalaCriador by remember { mutableStateOf(false) }
    var mostrarOpcoesSalaMembro by remember { mutableStateOf(false) }
    var mostrarCodigoSalaSelecionada by remember { mutableStateOf(false) }
    var mostrarInfoSalaSelecionada by remember { mutableStateOf(false) }
    var infoSalaCompleta by remember { mutableStateOf<Sala?>(null) }
    var carregandoInfoSala by remember { mutableStateOf(false) }
    var mostrarDialogoEditarSala by remember { mutableStateOf(false) }
    var mostrarDialogoDeletarSala by remember { mutableStateOf(false) }
    var processandoSala by remember { mutableStateOf(false) }

    // Carregamento igual ao SalasDelegate: lê "minhasSalas" (criador) E
    // "salasComoMembro" (entrei por código) em paralelo, busca os documentos
    // completos de "salas/{id}", filtra inativas, com retry e backoff.
    suspend fun buscarSalasFirestore(uid: String): Boolean {
        val maxRetries = 3
        repeat(maxRetries) { tentativa ->
            try {
                val criadorMembroPair: Pair<com.google.firebase.firestore.QuerySnapshot, com.google.firebase.firestore.QuerySnapshot> = coroutineScope {
                    val c = async {
                        firestore.collection("users").document(uid)
                            .collection("minhasSalas").get().await()
                    }
                    val m = async {
                        firestore.collection("users").document(uid)
                            .collection("salasComoMembro").get().await()
                    }
                    Pair(c.await(), m.await())
                }
                val criadorSnap = criadorMembroPair.first
                val membroSnap = criadorMembroPair.second

                val criadorIds = criadorSnap.documents.map { it.id }
                val membroIds = membroSnap.documents.map { it.id }
                val todoIds = (criadorIds + membroIds).distinct()

                val salasDocs: Map<String, SalaRef> = coroutineScope {
                    todoIds.map { salaId ->
                        async {
                            runCatching {
                                val doc = firestore.collection("salas").document(salaId).get().await()
                                if (!doc.exists()) return@runCatching null
                                if (doc.getBoolean("ativa") == false) return@runCatching null
                                salaId to SalaRef(
                                    salaId = doc.id,
                                    nome = doc.getString("nome") ?: "",
                                    classe = doc.getString("classe") ?: "",
                                    codigo = doc.getString("codigo") ?: "",
                                    cor = doc.getString("cor") ?: "",
                                    tipo = if (salaId in criadorIds) "criador" else "membro",
                                    ultimaAtividade = doc.getTimestamp("ultimaAtividade")
                                        ?: com.google.firebase.Timestamp.now()
                                )
                            }.onFailure { e ->
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                android.util.Log.e("HomeScreen", "Erro ao buscar sala $salaId", e)
                            }.getOrNull()
                        }
                    }.map { it.await() }.filterNotNull().toMap()
                }

                salasCriador = criadorIds.mapNotNull { salasDocs[it] }
                salasMembro = membroIds.mapNotNull { salasDocs[it] }
                return true

            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("HomeScreen", "Tentativa ${tentativa + 1}/$maxRetries falhou: ${e.message}")
                if (tentativa < maxRetries - 1) kotlinx.coroutines.delay(1000L * (1 shl tentativa))
            }
        }
        return false
    }

    fun carregarMinhasSalas(usarCache: Boolean = true) {
        coroutineScope.launch {
            carregandoSalas = true
            val uid = auth.currentUser?.uid
            if (uid == null) {
                android.util.Log.w("HomeScreen", "carregarMinhasSalas: currentUser é null")
                carregandoSalas = false
                return@launch
            }
            val sucesso = buscarSalasFirestore(uid)
            if (!sucesso) {
                Toast.makeText(context, "Sem conexão. Verifique a internet e tente novamente.", Toast.LENGTH_LONG).show()
            }
            carregandoSalas = false
        }
    }

    // Recarrega sempre que o ecrã volta a ficar visível — igual ao onResume()
    // do HomeFragment, e não só uma vez como o LaunchedEffect(Unit) fazia.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                carregarMinhasSalas()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Turma selecionada por long-press no card e qual diálogo está ativo
    var turmaSelecionada by remember { mutableStateOf<TurmaEntity?>(null) }
    var mostrarOpcoes by remember { mutableStateOf(false) }
    var mostrarDialogoEditar by remember { mutableStateOf(false) }
    var mostrarDialogoApagar by remember { mutableStateOf(false) }
    var mostrarDialogoGerirOnline by remember { mutableStateOf(false) }
    var publicandoOnline by remember { mutableStateOf(false) }

    val turmasLocais = uiState.turmas

    if (mostrarDialogoCriar) {
        DialogoCriarTurma(
            onConfirmar = { nome, descricao, classe, diretor ->
                viewModel.addTurma(nome, descricao, classe, diretor)
                mostrarDialogoCriar = false
            },
            onDismiss = { mostrarDialogoCriar = false }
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

            if (salasCriador.isNotEmpty()) {
                item {
                    Text(
                        text = "Minhas Salas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                items(salasCriador, key = { it.salaId }) { salaRef ->
                    CardSala(
                        salaRef = salaRef,
                        onClick = {
                            Toast.makeText(context, salaRef.nome, Toast.LENGTH_SHORT).show()
                        },
                        onLongClick = {
                            salaSelecionada = salaRef
                            mostrarOpcoesSalaCriador = true
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            if (salasMembro.isNotEmpty()) {
                item {
                    Text(
                        text = "Salas que participo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                items(salasMembro, key = { it.salaId }) { salaRef ->
                    CardSala(
                        salaRef = salaRef,
                        onClick = {
                            Toast.makeText(context, salaRef.nome, Toast.LENGTH_SHORT).show()
                        },
                        onLongClick = {
                            salaSelecionada = salaRef
                            mostrarOpcoesSalaMembro = true
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            if (turmasLocais.isNotEmpty()) {
                items(turmasLocais, key = { it.id }) { turma ->
                    CardTurma(
                        turma = turma,
                        onDisciplina = { onDisciplina(turma) },
                        onAlunos = { onAlunos(turma) },
                        onPauta = { onPauta(turma) },
                        onPresenca = { onPresenca(turma) },
                        onExames = { onExames(turma) },
                        onMapas = { onMapas(turma) },
                        onHorario = { onHorario(turma) },
                        onLongPress = {
                            turmaSelecionada = turma
                            mostrarOpcoes = true
                        },
                        onBackup = {
                            backupManager.fazerBackupTurma(
                                turma = turma,
                                onSucesso = { codigoTurma, totalAlunos ->
                                    Toast.makeText(
                                        context,
                                        "Backup concluído! Código: $codigoTurma ($totalAlunos aluno(s))",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onErro = { mensagem ->
                                    Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show()
                                }
                            )
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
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
                mostrarDialogoEntrarSala = true
            },
            onCriarNaEscola = {
                speedDialExpandido = false
                mostrarDialogoCriarSala = true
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

    // ── Menu de opções da turma (long-press no card) ────────────────────
    if (mostrarOpcoes) {
        turmaSelecionada?.let { turma ->
            DialogoOpcoesTurma(
                nomeTurma = turma.nome,
                onEditar = {
                    mostrarOpcoes = false
                    mostrarDialogoEditar = true
                },
                onGerirOnline = {
                    mostrarOpcoes = false
                    mostrarDialogoGerirOnline = true
                },
                onApagar = {
                    mostrarOpcoes = false
                    mostrarDialogoApagar = true
                },
                onDismiss = { mostrarOpcoes = false }
            )
        }
    }

    // ── Editar turma ─────────────────────────────────────────────────────
    if (mostrarDialogoEditar) {
        turmaSelecionada?.let { turma ->
            DialogoEditarTurma(
                turma = turma,
                onConfirmar = { nome, descricao, classe, diretor ->
                    viewModel.updateTurma(
                        turma.copy(
                            nome = nome,
                            descricao = descricao,
                            classe = classe,
                            diretor = diretor
                        )
                    )
                    mostrarDialogoEditar = false
                },
                onDismiss = { mostrarDialogoEditar = false }
            )
        }
    }

    // ── Apagar turma ─────────────────────────────────────────────────────
    if (mostrarDialogoApagar) {
        turmaSelecionada?.let { turma ->
            AlertDialog(
                onDismissRequest = { mostrarDialogoApagar = false },
                title = { Text("Apagar Turma") },
                text = { Text("Deseja realmente excluir a turma '${turma.nome}'?") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteTurma(turma.id)
                        mostrarDialogoApagar = false
                    }) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { mostrarDialogoApagar = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }

    // ── Gerir online (publicar turma) ───────────────────────────────────
    if (mostrarDialogoGerirOnline) {
        turmaSelecionada?.let { turma ->
            AlertDialog(
                onDismissRequest = { if (!publicandoOnline) mostrarDialogoGerirOnline = false },
                title = { Text("Gerir Online") },
                text = {
                    if (publicandoOnline) {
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
                    TextButton(
                        enabled = !publicandoOnline,
                        onClick = {
                            publicandoOnline = true
                            val manager = TurmaOnlineManager(
                                context = context,
                                appDatabase = AppDatabase.getDatabase(context),
                                alunoHelper = AlunoHelper(context)
                            )
                            manager.publicarTurma(
                                turma = turma,
                                onSucesso = { codigoSala ->
                                    publicandoOnline = false
                                    mostrarDialogoGerirOnline = false
                                    Toast.makeText(
                                        context,
                                        "Turma publicada! Código: $codigoSala",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onErro = { mensagem ->
                                    publicandoOnline = false
                                    mostrarDialogoGerirOnline = false
                                    Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    ) {
                        Text("Publicar")
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !publicandoOnline,
                        onClick = { mostrarDialogoGerirOnline = false }
                    ) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }

    // ── Criar sala (turma na escola, online) ────────────────────────────
    if (mostrarDialogoCriarSala) {
        DialogoCriarSala(
            carregando = carregandoSala,
            onConfirmar = { nome, classe, descricao ->
                carregandoSala = true
                coroutineScope.launch {
                    val resultado = salaManager.criarSala(
                        nome = nome,
                        classe = classe,
                        descricao = descricao
                    )
                    carregandoSala = false
                    resultado.onSuccess { sala ->
                        mostrarDialogoCriarSala = false
                        salaCriadaCodigo = sala.codigo
                        mostrarDialogoCodigoSala = true
                        carregarMinhasSalas(usarCache = false)
                    }
                    resultado.onFailure { erro ->
                        Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { if (!carregandoSala) mostrarDialogoCriarSala = false }
        )
    }

    // ── Código da sala recém-criada ──────────────────────────────────────
    if (mostrarDialogoCodigoSala) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoCodigoSala = false },
            title = { Text("Sala Criada") },
            text = { Text("Código de acesso:\n\n$salaCriadaCodigo\n\nCompartilhe este código com outros professores!") },
            confirmButton = {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código", salaCriadaCodigo))
                    Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Copiar Código")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoCodigoSala = false }) { Text("OK") }
            }
        )
    }

    // ── Entrar numa sala por código ──────────────────────────────────────
    if (mostrarDialogoEntrarSala) {
        DialogoEntrarSala(
            carregando = carregandoSala,
            onConfirmar = { codigo ->
                carregandoSala = true
                coroutineScope.launch {
                    val resultado = salaManager.entrarNaSala(codigo)
                    carregandoSala = false
                    resultado.onSuccess { sala ->
                        mostrarDialogoEntrarSala = false
                        Toast.makeText(context, "Bem-vindo à sala ${sala.nome}!", Toast.LENGTH_SHORT).show()
                        carregarMinhasSalas(usarCache = false)
                    }
                    resultado.onFailure { erro ->
                        Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { if (!carregandoSala) mostrarDialogoEntrarSala = false }
        )
    }

    // ── Opções de sala (criador) ─────────────────────────────────────────
    if (mostrarOpcoesSalaCriador) {
        salaSelecionada?.let { sala ->
            AlertDialog(
                onDismissRequest = { mostrarOpcoesSalaCriador = false },
                title = { Text("${sala.nome} - ${sala.classe}") },
                text = {
                    Column {
                        OpcaoTurmaItem(
                            icon = Icons.Default.Info,
                            label = "Ver Código",
                            onClick = {
                                mostrarOpcoesSalaCriador = false
                                mostrarCodigoSalaSelecionada = true
                            }
                        )
                        OpcaoTurmaItem(
                            icon = Icons.Default.Info,
                            label = "Informações",
                            onClick = {
                                mostrarOpcoesSalaCriador = false
                                carregandoInfoSala = true
                                mostrarInfoSalaSelecionada = true
                                coroutineScope.launch {
                                    salaManager.buscarSala(sala.salaId).onSuccess { salaCompleta ->
                                        infoSalaCompleta = salaCompleta
                                    }.onFailure { erro ->
                                        mostrarInfoSalaSelecionada = false
                                        Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                                    }
                                    carregandoInfoSala = false
                                }
                            }
                        )
                        OpcaoTurmaItem(
                            icon = Icons.Default.Edit,
                            label = "Editar Sala",
                            onClick = {
                                mostrarOpcoesSalaCriador = false
                                mostrarDialogoEditarSala = true
                            }
                        )
                        OpcaoTurmaItem(
                            icon = Icons.Default.Delete,
                            label = "Deletar Sala",
                            corTexto = MaterialTheme.colorScheme.error,
                            onClick = {
                                mostrarOpcoesSalaCriador = false
                                mostrarDialogoDeletarSala = true
                            }
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { mostrarOpcoesSalaCriador = false }) { Text("Fechar") }
                }
            )
        }
    }

    // ── Opções de sala (membro) ──────────────────────────────────────────
    if (mostrarOpcoesSalaMembro) {
        salaSelecionada?.let { sala ->
            AlertDialog(
                onDismissRequest = { mostrarOpcoesSalaMembro = false },
                title = { Text("${sala.nome} - ${sala.classe}") },
                text = {
                    Column {
                        OpcaoTurmaItem(
                            icon = Icons.Default.Info,
                            label = "Ver Código",
                            onClick = {
                                mostrarOpcoesSalaMembro = false
                                mostrarCodigoSalaSelecionada = true
                            }
                        )
                        OpcaoTurmaItem(
                            icon = Icons.Default.Info,
                            label = "Informações",
                            onClick = {
                                mostrarOpcoesSalaMembro = false
                                carregandoInfoSala = true
                                mostrarInfoSalaSelecionada = true
                                coroutineScope.launch {
                                    salaManager.buscarSala(sala.salaId).onSuccess { salaCompleta ->
                                        infoSalaCompleta = salaCompleta
                                    }.onFailure { erro ->
                                        mostrarInfoSalaSelecionada = false
                                        Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                                    }
                                    carregandoInfoSala = false
                                }
                            }
                        )
                        OpcaoTurmaItem(
                            icon = Icons.AutoMirrored.Filled.Logout,
                            label = "Sair da Sala",
                            corTexto = MaterialTheme.colorScheme.error,
                            onClick = {
                                mostrarOpcoesSalaMembro = false
                                coroutineScope.launch {
                                    salaManager.sairDaSala(sala.salaId).onSuccess {
                                        Toast.makeText(context, "Você saiu da sala", Toast.LENGTH_SHORT).show()
                                        carregarMinhasSalas(usarCache = false)
                                    }.onFailure { erro ->
                                        Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { mostrarOpcoesSalaMembro = false }) { Text("Fechar") }
                }
            )
        }
    }

    // ── Ver código da sala selecionada ───────────────────────────────────
    if (mostrarCodigoSalaSelecionada) {
        salaSelecionada?.let { sala ->
            AlertDialog(
                onDismissRequest = { mostrarCodigoSalaSelecionada = false },
                title = { Text("Código da Sala") },
                text = { Text("${sala.nome}\nClasse: ${sala.classe}\n\nCódigo:\n${sala.codigo}") },
                confirmButton = {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código", sala.codigo))
                        Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Copiar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { mostrarCodigoSalaSelecionada = false }) { Text("Fechar") }
                }
            )
        }
    }

    // ── Informações da sala ──────────────────────────────────────────────
    if (mostrarInfoSalaSelecionada) {
        AlertDialog(
            onDismissRequest = { mostrarInfoSalaSelecionada = false },
            title = { Text(infoSalaCompleta?.nome ?: "Informações") },
            text = {
                if (carregandoInfoSala || infoSalaCompleta == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Carregando...")
                    }
                } else {
                    val sala = infoSalaCompleta!!
                    Text(
                        "Criador: ${sala.criadorNome}\n\n" +
                            "Descrição: ${sala.descricao.ifBlank { "Sem descrição" }}\n\n" +
                            "Código: ${sala.codigo}\nMembros: ${sala.totalMembros}"
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = infoSalaCompleta != null,
                    onClick = {
                        val codigo = infoSalaCompleta?.codigo ?: return@TextButton
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código", codigo))
                        Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Copiar Código")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    mostrarInfoSalaSelecionada = false
                    infoSalaCompleta = null
                }) { Text("Fechar") }
            }
        )
    }

    // ── Editar sala ───────────────────────────────────────────────────────
    if (mostrarDialogoEditarSala) {
        salaSelecionada?.let { sala ->
            DialogoEditarSala(
                salaRef = sala,
                carregando = processandoSala,
                onConfirmar = { nome, classe, descricao ->
                    processandoSala = true
                    coroutineScope.launch {
                        salaManager.editarSala(sala.salaId, nome, classe, descricao).onSuccess {
                            processandoSala = false
                            mostrarDialogoEditarSala = false
                            Toast.makeText(context, "Sala atualizada", Toast.LENGTH_SHORT).show()
                            carregarMinhasSalas(usarCache = false)
                        }.onFailure { erro ->
                            processandoSala = false
                            Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onDismiss = { if (!processandoSala) mostrarDialogoEditarSala = false }
            )
        }
    }

    // ── Deletar sala ──────────────────────────────────────────────────────
    if (mostrarDialogoDeletarSala) {
        salaSelecionada?.let { sala ->
            AlertDialog(
                onDismissRequest = { if (!processandoSala) mostrarDialogoDeletarSala = false },
                title = { Text("Deletar Sala") },
                text = { Text("Deseja realmente excluir a sala '${sala.nome}'? Esta ação não pode ser desfeita.") },
                confirmButton = {
                    TextButton(
                        enabled = !processandoSala,
                        onClick = {
                            processandoSala = true
                            coroutineScope.launch {
                                salaManager.deletarSala(sala.salaId).onSuccess {
                                    processandoSala = false
                                    mostrarDialogoDeletarSala = false
                                    Toast.makeText(context, "Sala '${sala.nome}' excluída", Toast.LENGTH_SHORT).show()
                                    carregarMinhasSalas(usarCache = false)
                                }.onFailure { erro ->
                                    processandoSala = false
                                    Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    ) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !processandoSala,
                        onClick = { mostrarDialogoDeletarSala = false }
                    ) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────
//  EDITAR SALA
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoEditarSala(
    salaRef: SalaRef,
    carregando: Boolean,
    onConfirmar: (nome: String, classe: String, descricao: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf(salaRef.nome) }
    var classe by remember { mutableStateOf(salaRef.classe) }
    var descricao by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Sala") },
        text = {
            Column {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome da sala") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = classe,
                    onValueChange = { classe = it },
                    label = { Text("Classe") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    label = { Text("Descrição (opcional)") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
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
            TextButton(
                enabled = !carregando,
                onClick = {
                    if (nome.isBlank() || classe.isBlank()) return@TextButton
                    onConfirmar(nome.trim(), classe.trim(), descricao.trim())
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  CRIAR SALA (turma online na escola)
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoCriarSala(
    carregando: Boolean,
    onConfirmar: (nome: String, classe: String, descricao: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Criar Sala") },
        text = {
            Column {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome da sala") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = classe,
                    onValueChange = { classe = it },
                    label = { Text("Classe (ex: 7ª classe)") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    label = { Text("Descrição (opcional)") },
                    singleLine = true,
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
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
            TextButton(
                enabled = !carregando,
                onClick = {
                    if (nome.isBlank()) return@TextButton
                    if (classe.isBlank()) return@TextButton
                    onConfirmar(nome.trim(), classe.trim(), descricao.trim())
                }
            ) {
                Text("Criar Sala")
            }
        },
        dismissButton = {
            TextButton(enabled = !carregando, onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  ENTRAR NUMA SALA POR CÓDIGO
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoEntrarSala(
    carregando: Boolean,
    onConfirmar: (codigo: String) -> Unit,
    onDismiss: () -> Unit
) {
    var codigo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entrar numa Sala") },
        text = {
            Column {
                OutlinedTextField(
                    value = codigo,
                    onValueChange = { codigo = it.uppercase() },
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
            TextButton(
                enabled = !carregando,
                onClick = {
                    if (codigo.isBlank()) return@TextButton
                    onConfirmar(codigo.trim())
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
//  MENU DE OPÇÕES DA TURMA (long-press)
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoOpcoesTurma(
    nomeTurma: String,
    onEditar: () -> Unit,
    onGerirOnline: () -> Unit,
    onApagar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(nomeTurma) },
        text = {
            Column {
                OpcaoTurmaItem(icon = Icons.Default.Edit, label = "Editar", onClick = onEditar)
                OpcaoTurmaItem(icon = Icons.Default.CloudUpload, label = "Gerir Online", onClick = onGerirOnline)
                OpcaoTurmaItem(
                    icon = Icons.Default.Delete,
                    label = "Apagar",
                    corTexto = MaterialTheme.colorScheme.error,
                    onClick = onApagar
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun OpcaoTurmaItem(
    icon: ImageVector,
    label: String,
    corTexto: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = corTexto)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = corTexto)
    }
}

// ─────────────────────────────────────────────────────────
//  EDITAR TURMA
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoEditarTurma(
    turma: TurmaEntity,
    onConfirmar: (nome: String, descricao: String, classe: String, diretor: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf(turma.nome) }
    var descricao by remember { mutableStateOf(turma.descricao) }
    var classe by remember { mutableStateOf(turma.classe) }
    var diretor by remember { mutableStateOf(turma.diretor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Turma") },
        text = {
            Column {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    label = { Text("Descrição") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = classe,
                    onValueChange = { classe = it },
                    label = { Text("Classe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = diretor,
                    onValueChange = { diretor = it },
                    label = { Text("Diretor de turma") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (nome.isNotBlank()) {
                    onConfirmar(nome.trim(), descricao.trim(), classe.trim(), diretor.trim())
                }
            }) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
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
            onExpandidoChange(false)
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
//  CARD SALA (turma online — Firestore)
// ─────────────────────────────────────────────────────────

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CardSala(
    salaRef: SalaRef,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = salaRef.nome,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = salaRef.classe,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CARD TURMA
// ─────────────────────────────────────────────────────────

private data class AtalhoTurma(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CardTurma(
    turma: TurmaEntity,
    onDisciplina: () -> Unit,
    onAlunos: () -> Unit,
    onPauta: () -> Unit,
    onPresenca: () -> Unit,
    onExames: () -> Unit,
    onMapas: () -> Unit,
    onHorario: () -> Unit,
    onLongPress: () -> Unit,
    onBackup: () -> Unit,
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
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            ),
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
                    contentDescription = "Fazer backup da turma",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(26.dp)
                        .clickable(onClick = onBackup)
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
