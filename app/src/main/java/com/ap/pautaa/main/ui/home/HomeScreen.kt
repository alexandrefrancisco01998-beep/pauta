package com.ap.pautaa.main.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.main.backup.BackupTurmaHost
import com.ap.pautaa.main.backup.BackupTurmaViewModel
import com.ap.pautaa.sala.Sala

@Composable
fun HomeScreen(
    escolaNome: String = "",
    escolaId: String = "",
    turmasRestauradasVersion: Int = 0,
    onIniciarOnboarding: () -> Unit = {},
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    onDisciplina: (TurmaEntity) -> Unit,
    onAlunos: (TurmaEntity) -> Unit,
    onPauta: (TurmaEntity) -> Unit,
    onExames: (TurmaEntity) -> Unit,
    onHorario: (TurmaEntity) -> Unit,
    // Callbacks para navegação em Salas Online
    onDisciplinaSala: (salaId: String) -> Unit = {},
    onAlunosSala: (salaId: String) -> Unit = {},
    onPautaSala: (salaId: String) -> Unit = {},
    onExamesSala: (salaId: String) -> Unit = {},
    onMapasSala: (salaId: String) -> Unit = {}
) {
    val context = LocalContext.current

    val permissaoNotificacaoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedida ->
        if (!concedida) {
            Toast.makeText(
                context,
                "Sem permissão de notificações, você não receberá avisos do app.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val permissaoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedida ->
        if (!concedida) {
            Toast.makeText(
                context,
                "Sem permissão de câmera, não será possível tirar fotos no app.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notificacaoConcedida = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!notificacaoConcedida) {
                permissaoNotificacaoLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val cameraConcedida = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (!cameraConcedida) {
            permissaoCameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val turmaViewModel: TurmaViewModel = viewModel(factory = TurmaViewModel.Factory(context))
    val turmaUiState by turmaViewModel.uiState.collectAsState()

    // O diálogo de "trazer turmas de volta" (RestaurarBackupHost) é
    // montado no App.kt, fora desta tela, com seu próprio ViewModel — por
    // isso a restauração não recarrega turmaUiState sozinha. App.kt
    // incrementa turmasRestauradasVersion quando a restauração conclui;
    // reagimos aqui recarregando a lista local. skip(1) porque a
    // primeira composição já não precisa recarregar (o ViewModel acabou
    // de carregar no init{}).
    LaunchedEffect(turmasRestauradasVersion) {
        if (turmasRestauradasVersion > 0) {
            turmaViewModel.loadTurmas()
        }
    }

    val salasViewModel: SalasOnlineViewModel = viewModel(factory = SalasOnlineViewModel.Factory(context))
    val salasUiState by salasViewModel.salasUiState.collectAsState()
    val operacaoSalaUiState by salasViewModel.operacaoUiState.collectAsState()
    val infoSala by salasViewModel.infoSala.collectAsState()

    val backupTurmaViewModel: BackupTurmaViewModel = viewModel(
        factory = BackupTurmaViewModel.Factory(
            context = context,
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
    )

    var dialogo by remember { mutableStateOf<DialogoHome>(DialogoHome.Nenhum) }
    var speedDialExpandido by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) salasViewModel.carregarMinhasSalas()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(salasUiState) {
        (salasUiState as? SalasUiState.Erro)?.let {
            Toast.makeText(context, it.mensagem, Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(operacaoSalaUiState) {
        (operacaoSalaUiState as? OperacaoSalaUiState.Falha)?.let {
            Toast.makeText(context, "Erro: ${it.mensagem}", Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(turmaUiState.errorMessage) {
        turmaUiState.errorMessage?.let { mensagem ->
            Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show()
            turmaViewModel.clearError()
        }
    }

    val turmasLocais = turmaUiState.turmas
    val salasCriador = salasUiState.salasCriadorOuVazio()
    val salasMembro = salasUiState.salasMembroOuVazio()
    val operacaoEmProgresso = operacaoSalaUiState is OperacaoSalaUiState.EmProgresso

    val semConteudo = turmasLocais.isEmpty() && salasCriador.isEmpty() && salasMembro.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        if (semConteudo) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EstadoVazioHome(
                    onComecar = onIniciarOnboarding,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
            ) {
                secaoSemTitulo(
                    itens = turmasLocais,
                    key = { "local_${it.id}" }
                ) { turma ->
                    CardTurma(
                        turma = turma,
                        onDisciplina = { onDisciplina(turma) },
                        onAlunos = { onAlunos(turma) },
                        onPauta = { onPauta(turma) },
                        onExames = { onExames(turma) },
                        onHorario = { onHorario(turma) },
                        onLongPress = { dialogo = DialogoHome.OpcoesTurma(turma) },
                        onBackup = {
                            backupTurmaViewModel.pedirConfirmacao(turma)
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }

                secaoSemTitulo(
                    itens = salasCriador,
                    key = { "criador_${it.salaId}" }
                ) { salaRef ->
                    CardSala(
                        salaRef = salaRef,
                        onDisciplina = { onDisciplinaSala(salaRef.salaId) },
                        onAlunos = { onAlunosSala(salaRef.salaId) },
                        onMapas = { onMapasSala(salaRef.salaId) },
                        onLongClick = { dialogo = DialogoHome.OpcoesSala(salaRef, souCriador = true) },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }

                secaoSemTitulo(
                    itens = salasMembro,
                    key = { "membro_${it.salaId}" }
                ) { salaRef ->
                    CardSala(
                        salaRef = salaRef,
                        onDisciplina = { onDisciplinaSala(salaRef.salaId) },
                        onAlunos = { onAlunosSala(salaRef.salaId) },
                        onMapas = { onMapasSala(salaRef.salaId) },
                        onLongClick = { dialogo = DialogoHome.OpcoesSala(salaRef, souCriador = false) },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Sem turmas/salas ainda não faz sentido oferecer o menu de ações
        // rápidas (o FAB): o caminho único para começar é o botão "Começar"
        // do estado vazio, que leva ao Onboarding.
        if (!semConteudo) {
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
                    dialogo = DialogoHome.EntrarSalaOnline
                },
                onCriarNaEscola = {
                    speedDialExpandido = false
                    dialogo = DialogoHome.CriarSalaOnline
                },
                onCriarLocalmente = {
                    speedDialExpandido = false
                    dialogo = DialogoHome.CriarTurmaLocal
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)
            )
        }
    }

    HomeDialogsHost(
        dialogo = dialogo,
        escolaId = escolaId,
        onDialogoChange = { dialogo = it },
        turmaViewModel = turmaViewModel,
        salasViewModel = salasViewModel,
        infoSala = infoSala,
        operacaoEmProgresso = operacaoEmProgresso,
        context = context
    )

    // Guardar turma na nuvem agora roda em Compose (BackupTurmaViewModel +
    // BackupTurmaHost), no lugar do antigo backupManager.fazerBackupTurma(...).
    BackupTurmaHost(viewModel = backupTurmaViewModel)
}

@Composable
private fun HomeDialogsHost(
    dialogo: DialogoHome,
    escolaId: String,
    onDialogoChange: (DialogoHome) -> Unit,
    turmaViewModel: TurmaViewModel,
    salasViewModel: SalasOnlineViewModel,
    infoSala: Sala?,
    operacaoEmProgresso: Boolean,
    context: Context
) {
    fun fechar() = onDialogoChange(DialogoHome.Nenhum)

    when (val d = dialogo) {
        DialogoHome.Nenhum -> Unit

        DialogoHome.CriarTurmaLocal -> DialogoCriarTurma(
            onConfirmar = { nome, descricao, classe, diretor ->
                turmaViewModel.addTurma(nome, descricao, classe, diretor)
                fechar()
            },
            onDismiss = ::fechar
        )

        DialogoHome.CriarSalaOnline -> DialogoCriarSala(
            carregando = operacaoEmProgresso,
            onConfirmar = { nome, classe, descricao ->
                salasViewModel.criarSala(
                    nome = nome,
                    classe = classe,
                    descricao = descricao,
                    escolaId = escolaId
                ) { codigo ->
                    onDialogoChange(DialogoHome.CodigoAcesso(nome, codigo))
                }
            },
            onDismiss = ::fechar
        )

        DialogoHome.EntrarSalaOnline -> DialogoEntrarSala(
            carregando = operacaoEmProgresso,
            onConfirmar = { codigo ->
                salasViewModel.entrarNaSala(codigo) { nomeSala ->
                    Toast.makeText(context, "Bem-vindo à sala $nomeSala!", Toast.LENGTH_SHORT).show()
                    fechar()
                }
            },
            onDismiss = ::fechar
        )

        is DialogoHome.OpcoesTurma -> DialogoOpcoesTurma(
            nomeTurma = d.turma.nome,
            onEditar = { onDialogoChange(DialogoHome.EditarTurma(d.turma)) },
            onGerirOnline = { onDialogoChange(DialogoHome.GerirOnlineTurma(d.turma)) },
            onApagar = { onDialogoChange(DialogoHome.ApagarTurma(d.turma)) },
            onDismiss = ::fechar
        )

        is DialogoHome.EditarTurma -> DialogoEditarTurma(
            turma = d.turma,
            onConfirmar = { nome, descricao, classe, diretor ->
                turmaViewModel.updateTurma(
                    d.turma.copy(nome = nome, descricao = descricao, classe = classe, diretor = diretor)
                )
                fechar()
            },
            onDismiss = ::fechar
        )

        is DialogoHome.ApagarTurma -> DialogoConfirmacaoDestrutiva(
            titulo = "Apagar Turma",
            mensagem = "Deseja realmente excluir a turma '${d.turma.nome}'?",
            onConfirmar = {
                turmaViewModel.deleteTurma(d.turma.id)
                fechar()
            },
            onDismiss = ::fechar
        )

        is DialogoHome.GerirOnlineTurma -> DialogoGerirOnline(
            carregando = operacaoEmProgresso,
            onPublicar = {
                turmaViewModel.publicarOnline(
                    turma = d.turma,
                    onSucesso = { codigoSala ->
                        fechar()
                        Toast.makeText(context, "Turma publicada! Código: $codigoSala", Toast.LENGTH_LONG).show()
                    },
                    onErro = { mensagem ->
                        fechar()
                        Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show()
                    }
                )
            },
            onDismiss = ::fechar
        )

        is DialogoHome.OpcoesSala -> DialogoOpcoesSala(
            sala = d.sala,
            souCriador = d.souCriador,
            onVerCodigo = { onDialogoChange(DialogoHome.CodigoAcesso(d.sala.nome, d.sala.codigo)) },
            onInformacoes = {
                onDialogoChange(DialogoHome.InfoSala(d.sala.salaId, d.sala.nome))
                salasViewModel.buscarInfoSala(d.sala.salaId) { mensagem ->
                    Toast.makeText(context, "Erro: $mensagem", Toast.LENGTH_LONG).show()
                }
            },
            onEditar = { onDialogoChange(DialogoHome.EditarSala(d.sala)) },
            onApagar = { onDialogoChange(DialogoHome.ApagarSala(d.sala)) },
            onSair = {
                salasViewModel.sairDaSala(
                    salaId = d.sala.salaId,
                    onSucesso = {
                        Toast.makeText(context, "Você saiu da sala", Toast.LENGTH_SHORT).show()
                        fechar()
                    },
                    onErro = { mensagem -> Toast.makeText(context, "Erro: $mensagem", Toast.LENGTH_LONG).show() }
                )
            },
            onDismiss = ::fechar
        )

        is DialogoHome.EditarSala -> DialogoEditarSala(
            salaRef = d.sala,
            carregando = operacaoEmProgresso,
            onConfirmar = { nome, classe, descricao ->
                salasViewModel.editarSala(d.sala.salaId, nome, classe, descricao) {
                    Toast.makeText(context, "Sala atualizada", Toast.LENGTH_SHORT).show()
                    fechar()
                }
            },
            onDismiss = ::fechar
        )

        is DialogoHome.ApagarSala -> DialogoConfirmacaoDestrutiva(
            titulo = "Deletar Sala",
            mensagem = "Deseja realmente excluir a sala '${d.sala.nome}'? Esta ação não pode ser desfeita.",
            carregando = operacaoEmProgresso,
            textoCarregando = "Excluindo...",
            onConfirmar = {
                salasViewModel.deletarSala(d.sala.salaId) {
                    Toast.makeText(context, "Sala '${d.sala.nome}' excluída", Toast.LENGTH_SHORT).show()
                    fechar()
                }
            },
            onDismiss = ::fechar
        )

        is DialogoHome.CodigoAcesso -> DialogoCodigoAcesso(
            nome = d.nome,
            codigo = d.codigo,
            onCopiar = { context.copiarParaClipboard("Código", d.codigo) },
            onDismiss = ::fechar
        )

        is DialogoHome.InfoSala -> DialogoInfoSala(
            nome = infoSala?.nome ?: d.nomeFallback,
            carregando = infoSala == null,
            criadorNome = infoSala?.criadorNome,
            descricao = infoSala?.descricao,
            codigo = infoSala?.codigo,
            totalMembros = infoSala?.totalMembros,
            onCopiarCodigo = {
                infoSala?.codigo?.let { context.copiarParaClipboard("Código", it) }
            },
            onDismiss = {
                salasViewModel.limparInfoSala()
                fechar()
            }
        )
    }
}

@Composable
private fun EstadoVazioHome(
    onComecar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_empty_state),
            contentDescription = null,
            modifier = Modifier.size(240.dp)
        )
        Text(
            text = "Sem turmas, não sabe o que fazer?",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp)
        )
        Button(
            onClick = onComecar,
            modifier = Modifier.padding(top = 20.dp)
        ) {
            Text(text = "Cria sua primeira turma")
        }
    }
}