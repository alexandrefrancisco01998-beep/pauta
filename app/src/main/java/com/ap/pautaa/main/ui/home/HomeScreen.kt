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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.ap.pautaa.pro.Feature
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.pro.SubscriptionPolicyEngine
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.util.NetworkUtils
import com.google.firebase.auth.FirebaseAuth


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
    onDisciplinaSala: (salaId: String) -> Unit = {},
    onAlunosSala: (salaId: String) -> Unit = {},
    onPautaSala: (salaId: String) -> Unit = {},
    onExamesSala: (salaId: String) -> Unit = {},
    onMapasSala: (salaId: String) -> Unit = {},
    onAbrirPagamento: () -> Unit = {}
) {
    val context = LocalContext.current

    val msgPermNotificacao = stringResource(R.string.permissao_notificacoes_negada)
    val msgPermCamera = stringResource(R.string.permissao_camera_negada)

    val permissaoNotificacaoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedida ->
        if (!concedida) {
            Toast.makeText(context, msgPermNotificacao, Toast.LENGTH_LONG).show()
        }
    }

    val permissaoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedida ->
        if (!concedida) {
            Toast.makeText(context, msgPermCamera, Toast.LENGTH_LONG).show()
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
    var isPro by remember { mutableStateOf(false) }
    var temPlanoTurmaOuEscola by remember { mutableStateOf(false) }
    var mostrarDialogoPro by remember { mutableStateOf(false) }

    var mostrarBoasVindasInatividade by remember { mutableStateOf(false) }
    var diasInativoCalculado by remember { mutableIntStateOf(1) }

    LaunchedEffect(Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) {
            val prefsInativo = context.getSharedPreferences("pautaa_inatividade_prefs", Context.MODE_PRIVATE)
            val agora = System.currentTimeMillis()
            val ultimoAcessoLocal = prefsInativo.getLong("ultimo_acesso_${user.uid}", 0L)

            if (ultimoAcessoLocal > 0L) {
                val inativoMs = agora - ultimoAcessoLocal
                val umDiaMs = 24 * 60 * 60 * 1000L
                if (inativoMs >= umDiaMs) {
                    val dias = (inativoMs / umDiaMs).toInt().coerceAtLeast(1)
                    diasInativoCalculado = dias
                    mostrarBoasVindasInatividade = true
                }
            }
            prefsInativo.edit().putLong("ultimo_acesso_${user.uid}", agora).apply()
        }
    }

    // Verifica o estado Pro sempre que o ecrã volta ao primeiro plano
    val lifecycleOwnerPro = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwnerPro) {
        fun atualizarIsPro() {
            val user = FirebaseAuth.getInstance().currentUser
            if (user == null) {
                isPro = false
                temPlanoTurmaOuEscola = false
            } else {
                ProStatusChecker.isPro(user.uid) { pro ->
                    isPro = pro
                    val planId = ProStatusChecker.getCurrentPlan(user.uid)
                    temPlanoTurmaOuEscola = pro && (
                        SubscriptionPolicyEngine.hasAccess(planId, Feature.SALAS_COLABORATIVAS_ILIMITADAS) ||
                        SubscriptionPolicyEngine.hasAccess(planId, Feature.PAINEL_ESCOLA)
                    )
                }
            }
        }
        atualizarIsPro()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) atualizarIsPro()
        }
        lifecycleOwnerPro.lifecycle.addObserver(observer)
        onDispose { lifecycleOwnerPro.lifecycle.removeObserver(observer) }
    }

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
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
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
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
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
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }

        val totalTurmasLocais = turmaUiState.turmas.size
        val podeCriarLocalmente = isPro || totalTurmasLocais < 1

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
                isPro = temPlanoTurmaOuEscola,
                podeCriarLocalmente = podeCriarLocalmente,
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
                    if (podeCriarLocalmente) {
                        dialogo = DialogoHome.CriarTurmaLocal
                    } else {
                        mostrarDialogoPro = true
                    }
                },
                onOpcaoBloqueadaClick = {
                    speedDialExpandido = false
                    mostrarDialogoPro = true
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
        onAbrirPagamento = onAbrirPagamento,
        context = context
    )

    BackupTurmaHost(viewModel = backupTurmaViewModel)

    if (mostrarDialogoPro) {
        val temConexao = remember(context) { NetworkUtils.temInternet(context) }
        AlertDialog(
            onDismissRequest = { mostrarDialogoPro = false },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    if (temConexao) stringResource(R.string.dialogo_pro_titulo)
                    else "Sem Conexão à Internet"
                )
            },
            text = {
                Text(
                    if (temConexao) stringResource(R.string.dialogo_pro_texto)
                    else "Para ativar ou consultar as funcionalidades Premium, é necessária uma ligação à internet. Por favor, ligue os dados móveis ou Wi-Fi."
                )
            },
            confirmButton = {
                if (temConexao) {
                    Button(onClick = {
                        mostrarDialogoPro = false
                        onAbrirPagamento()
                    }) {
                        Text(stringResource(R.string.btn_obter_pro))
                    }
                } else {
                    Button(onClick = { mostrarDialogoPro = false }) {
                        Text("Entendido")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoPro = false }) {
                    Text(stringResource(R.string.btn_cancelar))
                }
            }
        )
    }

    if (mostrarBoasVindasInatividade) {
        val user = FirebaseAuth.getInstance().currentUser
        val nomeProf = user?.displayName.orEmpty().ifBlank { "Professor" }
        FolhaBoasVindasInatividade(
            nomeProfessor = nomeProf,
            diasInativo = diasInativoCalculado,
            onIrParaTurmas = { mostrarBoasVindasInatividade = false },
            onIrParaMapas = {
                mostrarBoasVindasInatividade = false
                turmasLocais.firstOrNull()?.let { onPauta(it) }
            },
            onIrParaMateriais = {
                mostrarBoasVindasInatividade = false
                onAbrirPagamento()
            },
            onFechar = { mostrarBoasVindasInatividade = false }
        )
    }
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
    onAbrirPagamento: () -> Unit,
    context: Context
) {
    fun fechar() = onDialogoChange(DialogoHome.Nenhum)

    val msgBemVindo = context.getString(R.string.bem_vindo_sala_msg)
    val msgTurmaPublicada = context.getString(R.string.turma_publicada_msg)
    val msgVoceSaiu = context.getString(R.string.voce_saiu_da_sala)
    val msgSalaAtualizada = context.getString(R.string.sala_atualizada)
    val msgExcluindo = context.getString(R.string.excluindo)
    val msgSalaExcluida = context.getString(R.string.sala_excluida_msg)
    val msgApagarTurmaTitulo = context.getString(R.string.apagar_turma_titulo)
    val msgApagarTurmaMsg = context.getString(R.string.apagar_turma_msg)
    val msgDeletarSalaTitulo = context.getString(R.string.deletar_sala)
    val msgDeletarSalaMsg = context.getString(R.string.deletar_sala_msg)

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
                    Toast.makeText(context, String.format(msgBemVindo, nomeSala), Toast.LENGTH_SHORT).show()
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
            titulo = msgApagarTurmaTitulo,
            mensagem = String.format(msgApagarTurmaMsg, d.turma.nome),
            onConfirmar = {
                turmaViewModel.deleteTurma(d.turma.id)
                fechar()
            },
            onDismiss = ::fechar
        )

        is DialogoHome.GerirOnlineTurma -> {
            var publicando by remember { mutableStateOf(false) }
            DialogoGerirOnline(
                carregando = publicando || operacaoEmProgresso,
                onPublicar = {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                    if (uid.isBlank()) {
                        fechar()
                        onAbrirPagamento()
                        return@DialogoGerirOnline
                    }
                    ProStatusChecker.isPro(uid) { pro ->
                        val planId = ProStatusChecker.getCurrentPlan(uid)
                        val temAcessoOnline = pro && SubscriptionPolicyEngine.hasAccess(planId, Feature.SALAS_COLABORATIVAS_ILIMITADAS)

                        if (!temAcessoOnline) {
                            fechar()
                            onAbrirPagamento()
                        } else {
                            publicando = true
                            turmaViewModel.publicarOnline(
                                turma = d.turma,
                                onSucesso = { codigoSala ->
                                    publicando = false
                                    fechar()
                                    salasViewModel.carregarMinhasSalas()
                                    turmaViewModel.loadTurmas()
                                    onDialogoChange(DialogoHome.CodigoAcesso(d.turma.nome, codigoSala))
                                },
                                onErro = { mensagem ->
                                    publicando = false
                                    fechar()
                                    Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    }
                },
                onDismiss = ::fechar
            )
        }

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
                        Toast.makeText(context, msgVoceSaiu, Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, msgSalaAtualizada, Toast.LENGTH_SHORT).show()
                    fechar()
                }
            },
            onDismiss = ::fechar
        )

        is DialogoHome.ApagarSala -> DialogoConfirmacaoDestrutiva(
            titulo = msgDeletarSalaTitulo,
            mensagem = String.format(msgDeletarSalaMsg, d.sala.nome),
            carregando = operacaoEmProgresso,
            textoCarregando = msgExcluindo,
            onConfirmar = {
                salasViewModel.deletarSala(d.sala.salaId) {
                    Toast.makeText(context, String.format(msgSalaExcluida, d.sala.nome), Toast.LENGTH_SHORT).show()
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
            text = stringResource(R.string.sem_turmas_duvida),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp)
        )
        Button(
            onClick = onComecar,
            modifier = Modifier.padding(top = 20.dp)
        ) {
            Text(text = stringResource(R.string.criar_primeira_turma))
        }
    }
}