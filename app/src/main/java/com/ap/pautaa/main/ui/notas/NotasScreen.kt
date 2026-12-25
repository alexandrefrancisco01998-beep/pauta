package com.ap.pautaa.main.ui.notas

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.MTHelper
import com.ap.pautaa.main.navigation.NotasSyncStatus
import com.ap.pautaa.main.navigation.NotasTopBarActions
import com.ap.pautaa.repositorio.NotaRepository
import com.ap.pautaa.worker.NotasSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

@Composable
fun NotasScreen(
    turmaId: String,
    disciplinaId: String,
    disciplinaNome: String = "",
    turmaNome: String = "",
    professorNome: String = "",
    onTopBarActionsChange: (NotasTopBarActions) -> Unit = {},
    onExamesClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appScope = remember { ProcessLifecycleOwner.get().lifecycleScope }

    val turmaIdLong = remember(turmaId) { turmaId.toLongOrNull() ?: -1L }
    val disciplinaIdLong = remember(disciplinaId) { disciplinaId.toLongOrNull() ?: -1L }

    var disciplinaNomeState by remember(disciplinaNome) {
        mutableStateOf(disciplinaNome.ifBlank { "Disciplina" })
    }

    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }

    val notaRepository = remember { NotaRepository(context) }
    val notasCache = remember { NotasCache(notaRepository) }
    val mtHelper = remember { MTHelper(context) }
    val alunoHelper = remember { AlunoHelper(context) }
    val appDatabase = remember { AppDatabase.getDatabase(context) }
    val store = remember(disciplinaIdLong) {
        NotasStore(notasCache, disciplinaIdLong, scope, context, appScope)
    }

    var alunosList by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var carregandoAlunos by remember { mutableStateOf(true) }

    var codigoUnicoTurma by remember { mutableStateOf<String?>(null) }
    var codigoUnicoDisciplina by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(turmaIdLong, disciplinaIdLong) {
        store.configurarContexto(
            turmaId = turmaIdLong,
            turmaNome = turmaNome,
            codigoUnicoTurma = null,
            disciplinaNome = disciplinaNomeState,
            codigoUnicoDisciplina = null,
            professorNome = professorNome
        )
        val (codTurma, codDisc) = withContext(Dispatchers.IO) {
            val t = appDatabase.turmaDao().getTurmaById(turmaIdLong)?.codigo_unico
            val d = appDatabase.disciplinaDao().buscarPorId(disciplinaIdLong)?.codigo_unico
            t to d
        }
        codigoUnicoTurma = codTurma
        codigoUnicoDisciplina = codDisc
        
        store.configurarContexto(
            turmaId = turmaIdLong,
            turmaNome = turmaNome,
            codigoUnicoTurma = codTurma,
            disciplinaNome = disciplinaNomeState,
            codigoUnicoDisciplina = codDisc,
            professorNome = professorNome
        )
    }

    LaunchedEffect(turmaIdLong) {
        carregandoAlunos = true
        val lista = withContext(Dispatchers.IO) {
            alunoHelper.getAlunosByTurma(turmaIdLong)
                .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
        }
        alunosList = lista

        // Configura os códigos únicos dos alunos no store para o envio correto no payload
        val mapaCodigos = lista.associate { it.id to it.codigoUnicoAluno }
        store.configurarCodigosUnicosAlunos(mapaCodigos)

        carregandoAlunos = false
    }

    val exportador = remember(alunosList, disciplinaNomeState, turmaIdLong) {
        CadernetaExporter(
            context = context,
            notasCache = notasCache,
            alunosList = { alunosList },
            disciplinaNome = { disciplinaNomeState },
            turmaId = { turmaIdLong }
        )
    }

    var mostrarDica by remember { mutableStateOf(false) }
    var modoRapido by remember { mutableStateOf(false) }
    var bytesPendentes by remember { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("pautaa_banners_prefs", android.content.Context.MODE_PRIVATE)
        mostrarDica = !prefs.getBoolean("banner_nota_activity", false)
    }

    LaunchedEffect(alunosList, carregandoAlunos) {
        if (!carregandoAlunos) {
            store.carregar(alunosList.map { it.id })
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            store.sincronizarPendentes(externalScope = appScope)
            onTopBarActionsChange(NotasTopBarActions())
        }
    }

    val escolherLocalPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                exportador.exportarPdf(it)
                    .onSuccess { Toast.makeText(context, "PDF exportado com sucesso", Toast.LENGTH_LONG).show() }
                    .onFailure { e -> Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    fun gravarPendentes(uri: Uri, tipo: String) {
        val bytes = bytesPendentes ?: return
        scope.launch {
            exportador.gravarBytes(uri, bytes)
                .onSuccess { Toast.makeText(context, "$tipo guardado!", Toast.LENGTH_LONG).show() }
                .onFailure { e -> Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show() }
            bytesPendentes = null
        }
    }

    val escolherLocalExcel = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri: Uri? -> uri?.let { gravarPendentes(it, "Excel") } }

    val escolherLocalWord = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri: Uri? -> uri?.let { gravarPendentes(it, "Word") } }

    fun baixarCadernetaRemota(formato: String) {
        val ext = if (formato == "xlsx") "xlsx" else "docx"
        Toast.makeText(context, "A gerar $ext…", Toast.LENGTH_SHORT).show()
        scope.launch {
            exportador.gerarCadernetaRemota(formato)
                .onSuccess { bytes ->
                    bytesPendentes = bytes
                    val nome = exportador.nomeArquivoRemoto(formato)
                    if (formato == "xlsx") escolherLocalExcel.launch(nome) else escolherLocalWord.launch(nome)
                }
                .onFailure { e ->
                    bytesPendentes = null
                    Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    var sincronizandoManualmente by remember { mutableStateOf(false) }

    val pendentesCount by appDatabase.notaPendenteDao()
        .getQuantidadePendentesFlow()
        .collectAsState(initial = 0)

    val workManager = remember { WorkManager.getInstance(context) }
    val workInfos by workManager.getWorkInfosForUniqueWorkFlow(NotasSyncWorker.WORK_NAME)
        .collectAsState(initial = emptyList())

    LaunchedEffect(sincronizandoManualmente) {
        if (sincronizandoManualmente) {
            delay(1500L)
            sincronizandoManualmente = false
        }
    }

    val syncStatus = remember(pendentesCount, workInfos, sincronizandoManualmente) {
        val workInfo = workInfos.firstOrNull()
        val isRunning = workInfo?.state == WorkInfo.State.RUNNING || sincronizandoManualmente
        val isFailed = workInfo?.state == WorkInfo.State.FAILED || (workInfo?.runAttemptCount ?: 0) > 0

        when {
            isRunning -> NotasSyncStatus.SINCRONIZANDO
            isFailed && pendentesCount > 0 -> NotasSyncStatus.ERRO
            pendentesCount > 0 -> NotasSyncStatus.PENDENTE
            else -> NotasSyncStatus.OK
        }
    }

    LaunchedEffect(modoRapido, disciplinaNomeState, syncStatus) {
        onTopBarActionsChange(
            NotasTopBarActions(
                ativo = true,
                disciplinaNome = disciplinaNomeState,
                modoRapido = modoRapido,
                syncStatus = syncStatus,
                onGuardarNotas = {
                    sincronizandoManualmente = true
                    store.sincronizarPendentes(appScope)
                    NotasSyncWorker.agendar(context)
                },
                onToggleModoRapido = { modoRapido = !modoRapido },
                onExportarPdf = { escolherLocalPdf.launch(exportador.nomeArquivoPdf()) },
                onExportarWord = { baixarCadernetaRemota("docx") },
                onExportarExcel = { baixarCadernetaRemota("xlsx") }
            )
        )
    }

    NotaScreen(
        alunos = alunosList,
        store = store,
        carregandoAlunos = carregandoAlunos,
        mostrarDica = mostrarDica,
        modoRapido = modoRapido,
        onFecharDica = {
            mostrarDica = false
            context.getSharedPreferences("pautaa_banners_prefs", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("banner_nota_activity", true).apply()
        },
        onMTAtualizada = { alunoId, nome, tri, mt ->
            mtHelper.atualizarMTTrimestre(
                alunoId, nome, turmaIdLong, disciplinaIdLong, disciplinaNomeState, tri, mt
            )
        },
        onExamesClick = onExamesClick
    )
}
