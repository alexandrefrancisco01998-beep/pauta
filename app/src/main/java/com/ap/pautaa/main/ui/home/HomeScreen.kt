package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.BackupManager
import com.ap.pautaa.R
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.Sala

/**
 * HomeScreen refatorada.
 *
 * Responsabilidade única: orquestrar layout + delegar eventos aos
 * ViewModels (TurmaViewModel para turmas locais, SalasOnlineViewModel
 * para salas Firestore). Toda lógica de rede, retry/backoff e regras de
 * negócio foi movida para os ViewModels — ver SalasOnlineViewModel.kt
 * e TurmaViewModel.kt.
 *
 * O estado de "qual diálogo está aberto" (antes ~15 variáveis booleanas/
 * nullable soltas) agora é uma única sealed class `DialogoHome` — ver
 * HomeUiState.kt — o que torna impossível dois diálogos abertos ao
 * mesmo tempo por engano.
 */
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

    // ── PERMISSÕES EM RUNTIME (Notificação + Câmera) ────────────────────────
    // Notificação (Android 13+): sem isso o FCM entrega o push, mas o
    // sistema descarta a notificação silenciosamente — nenhum erro é gerado.
    // Câmera: necessária para fotos de perfil/publicações; sem o pedido em
    // runtime, o app quebra ou a ação de câmera falha silenciosamente mesmo
    // com a permissão declarada no Manifest.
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

    val salasViewModel: SalasOnlineViewModel = viewModel(factory = SalasOnlineViewModel.Factory(context))
    val salasUiState by salasViewModel.salasUiState.collectAsState()
    val operacaoSalaUiState by salasViewModel.operacaoUiState.collectAsState()
    val infoSala by salasViewModel.infoSala.collectAsState()

    val backupManager = remember {
        BackupManager(
            context = context,
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
    }

    var dialogo by remember { mutableStateOf<DialogoHome>(DialogoHome.Nenhum) }
    var speedDialExpandido by remember { mutableStateOf(false) }

    // Recarrega sempre que o ecrã volta a ficar visível — igual ao
    // onResume() do antigo HomeFragment.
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

    // Nenhuma turma local, nenhuma sala criada e nenhuma sala em que
    // entrou → mostra o estado vazio centralizado em vez das secções.
    val semConteudo = turmasLocais.isEmpty() && salasCriador.isEmpty() && salasMembro.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        if (semConteudo) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CabecalhoEscola(
                    escolaNome = escolaNome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    EstadoVazioHome(modifier = Modifier.padding(horizontal = 32.dp))
                }
            }
        } else {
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

                secaoComTitulo(
                    titulo = "Localmente",
                    itens = turmasLocais,
                    key = { "local_${it.id}" }
                ) { turma ->
                    CardTurma(
                        turma = turma,
                        onDisciplina = { onDisciplina(turma) },
                        onAlunos = { onAlunos(turma) },
                        onPauta = { onPauta(turma) },
                        onPresenca = { onPresenca(turma) },
                        onExames = { onExames(turma) },
                        onMapas = { onMapas(turma) },
                        onHorario = { onHorario(turma) },
                        onLongPress = { dialogo = DialogoHome.OpcoesTurma(turma) },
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
                                onErro = { mensagem -> Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show() }
                            )
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }

                secaoComTitulo(
                    titulo = "Que criei",
                    itens = salasCriador,
                    key = { "criador_${it.salaId}" }
                ) { salaRef ->
                    CardSala(
                        salaRef = salaRef,
                        onLongClick = { dialogo = DialogoHome.OpcoesSala(salaRef, souCriador = true) },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }

                secaoComTitulo(
                    titulo = "Que entrei",
                    itens = salasMembro,
                    key = { "membro_${it.salaId}" }
                ) { salaRef ->
                    CardSala(
                        salaRef = salaRef,
                        onLongClick = { dialogo = DialogoHome.OpcoesSala(salaRef, souCriador = false) },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
            }
        }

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

    HomeDialogsHost(
        dialogo = dialogo,
        onDialogoChange = { dialogo = it },
        turmaViewModel = turmaViewModel,
        salasViewModel = salasViewModel,
        infoSala = infoSala,
        operacaoEmProgresso = operacaoEmProgresso,
        context = context
    )
}

/**
 * Centraliza o `when` que decide qual diálogo renderizar, mantendo a
 * função HomeScreen focada em layout. Cada branch delega a ação real
 * para o ViewModel correspondente.
 */
@Composable
private fun HomeDialogsHost(
    dialogo: DialogoHome,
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
                salasViewModel.criarSala(nome, classe, descricao) { codigo ->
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

/**
 * Estado vazio central mostrado quando o usuário não tem turmas locais
 * nem salas online (nem criadas, nem em que entrou). Ilustração +
 * mensagem, no mesmo espírito do estado "Nenhuma mensagem não lida"
 * do WhatsApp.
 *
 * Ilustração esperada em res/drawable/ic_empty_state.xml (ou .png/.webp).
 */
@Composable
private fun EstadoVazioHome(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_empty_state),
            contentDescription = null,
            modifier = Modifier.size(180.dp)
        )
        Text(
            text = "Ainda não tens turmas nem salas",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp)
        )
    }
}
