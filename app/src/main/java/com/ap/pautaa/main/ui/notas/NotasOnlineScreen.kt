package com.ap.pautaa.main.ui.notas

import android.widget.Toast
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
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.MTHelper
import com.ap.pautaa.main.navigation.NotasSyncStatus
import com.ap.pautaa.main.navigation.NotasTopBarActions
import com.ap.pautaa.worker.NotasSyncWorker
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import java.text.Collator
import java.util.Locale

/**
 * Equivalente ao [NotasScreen], mas para disciplinas de salas ONLINE — os
 * alunos e as notas vêm do Firestore (`salas/{salaId}/...`) em vez do
 * SQLite local, tal como a Activity legada [com.ap.pautaa.sala.NotaProf]
 * fazia. Reutiliza o mesmo [NotaScreen] (UI da grelha).
 *
 * Aberta a partir de [com.ap.pautaa.main.ui.disciplinas.DisciplinasSalaOnlineScreen]
 * ao tocar numa disciplina.
 */
@Composable
fun NotasOnlineScreen(
    salaId: String,
    disciplinaFirestoreId: String,
    disciplinaNome: String = "",
    turmaNome: String = "",
    professorNome: String = "",
    onTopBarActionsChange: (NotasTopBarActions) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appScope = remember { ProcessLifecycleOwner.get().lifecycleScope }

    var disciplinaNomeState by remember(disciplinaNome) {
        mutableStateOf(disciplinaNome.ifBlank { "Disciplina" })
    }

    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }
    val mtHelper = remember { MTHelper(context) }
    val firestore = remember { FirebaseFirestore.getInstance() }

    val cache = remember(salaId, disciplinaFirestoreId) {
        NotasCacheOnline(salaId = salaId, disciplinaFirestoreId = disciplinaFirestoreId, firestore = firestore)
    }
    val store = remember(salaId, disciplinaFirestoreId) {
        NotasStoreOnline(cache, scope, context, appScope)
    }

    // Id numérico local usado só para o MTHelper (que persiste médias por turma/disciplina
    // no SQLite local) — deriva-se do id do Firestore, tal como fazia o NotaProf.
    val disciplinaIdLocal = remember(disciplinaFirestoreId) { disciplinaFirestoreId.hashCode().toLong() }
    val turmaIdLocal = remember(salaId) { salaId.hashCode().toLong() }

    LaunchedEffect(store, turmaIdLocal, disciplinaIdLocal, disciplinaNomeState) {
        store.configurarContexto(
            turmaId = turmaIdLocal,
            turmaNome = turmaNome,
            codigoUnicoTurma = salaId,
            disciplinaId = disciplinaIdLocal,
            disciplinaNome = disciplinaNomeState,
            codigoUnicoDisciplina = disciplinaFirestoreId,
            professorNome = professorNome
        )
    }

    var alunosList by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var carregandoAlunos by remember { mutableStateOf(true) }

    LaunchedEffect(salaId) {
        carregandoAlunos = true
        try {
            val documentos = firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .orderBy("nome")
                .get()
                .await()

            val alunos = documentos.mapNotNull { doc ->
                try {
                    Aluno(
                        id = doc.id.hashCode().toLong(),
                        nome = doc.getString("nome") ?: "",
                        genero = doc.getString("genero") ?: "Não definido",
                        idade = (doc.getLong("idade") ?: 0).toInt(),
                        disciplinaId = disciplinaIdLocal,
                        codigoUnicoAluno = doc.id
                    )
                } catch (e: Exception) {
                    null
                }
            }.sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }

            alunosList = alunos
            store.configurarCodigosUnicosAlunos(alunos.associate { it.id to it.codigoUnicoAluno })
            if (alunos.isEmpty()) {
                Toast.makeText(context, "Nenhum aluno encontrado", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Erro ao carregar alunos: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        carregandoAlunos = false
    }

    var mostrarDica by remember { mutableStateOf(false) }
    var modoRapido by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("pautaa_banners_prefs", android.content.Context.MODE_PRIVATE)
        mostrarDica = !prefs.getBoolean("banner_nota_activity", false)
    }

    LaunchedEffect(alunosList, carregandoAlunos) {
        if (!carregandoAlunos) {
            store.carregar(alunosList)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Sincronização remota utilizando o ciclo de vida do Processo para não ser abortada ao sair do Composable
            store.sincronizarPendentes(externalScope = appScope)
            onTopBarActionsChange(NotasTopBarActions())
        }
    }

    val appDatabase = remember { AppDatabase.getDatabase(context) }
    val pendentesCount by appDatabase.notaPendenteDao()
        .getQuantidadePendentesFlow()
        .collectAsState(initial = 0)

    val workManager = remember { WorkManager.getInstance(context) }
    val workInfos by workManager.getWorkInfosForUniqueWorkFlow(NotasSyncWorker.WORK_NAME)
        .collectAsState(initial = emptyList())

    var sincronizandoManualmente by remember { mutableStateOf(false) }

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
                // CadernetaExporter depende do NotaRepository/SQLite local, por isso
                // a exportação de disciplinas online ainda não está disponível.
                onExportarPdf = { Toast.makeText(context, "Exportação indisponível para disciplinas online por agora", Toast.LENGTH_SHORT).show() },
                onExportarWord = { Toast.makeText(context, "Exportação indisponível para disciplinas online por agora", Toast.LENGTH_SHORT).show() },
                onExportarExcel = { Toast.makeText(context, "Exportação indisponível para disciplinas online por agora", Toast.LENGTH_SHORT).show() }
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
                alunoId, nome, turmaIdLocal, disciplinaIdLocal, disciplinaNomeState, tri, mt
            )
        }
    )
}
