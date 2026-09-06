package com.ap.pautaa.main.ui.mapas

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ap.pautaa.mapas.mapas.*
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tela "Mapas do trimestre" — versão 100% Firebase, para SALAS ONLINE.
 *
 * Equivalente a [MapasScreen], mas nenhuma fonte de dados é local: alunos,
 * disciplinas e notas vêm de [MapasOnlineDataSource] (Firestore em
 * salas/{salaId}/...), as regras de avaliação vêm de
 * [RegrasAvaliacaoOnlineRepository] e o nível de cumprimento de
 * [NivelCumprimentoOnlineRepository] — ambos também Firestore.
 *
 * Reaproveita toda a UI de tabelas/diálogos de MapasScreen.kt (mesmo pacote):
 * TrimestreState, MapasTopBarActions, TabelaAproveitamento, TabelaResultado,
 * TabelaNivelCumprimento, DialogRegrasAvaliacao e gerarPdf.
 */
@Composable
fun MapasOnlineScreen(
    salaId: String,
    salaNome: String = "",
    trimestre: Int = 1,
    abrirRegras: Boolean = false,
    onRegrasAbertas: () -> Unit = {},
    onTopBarActionsChange: (MapasTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firestore = remember { FirebaseFirestore.getInstance() }

    var turmaNome by remember(salaId) { mutableStateOf(salaNome) }
    var salaNaoEncontrada by remember(salaId) { mutableStateOf(false) }
    var pronto by remember(salaId) { mutableStateOf(false) }

    val estados = remember(salaId) {
        mapOf(1 to TrimestreState(), 2 to TrimestreState(), 3 to TrimestreState())
    }
    var regras by remember(salaId) { mutableStateOf(RegrasAvaliacaoTurma()) }
    var trimestreParaExportar by remember { mutableStateOf(1) }

    var salvarDebounceJob by remember { mutableStateOf<Job?>(null) }

    val criarPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { destino ->
            gerarPdf(
                context = context,
                trimestre = trimestreParaExportar,
                uri = destino,
                turmaNome = turmaNome,
                estado = estados[trimestreParaExportar]
            )
        }
    }

    suspend fun carregarTrimestreInternal(
        trimestreAlvo: Int,
        alunos: List<AlunoOnlineMapa>,
        disciplinas: List<DisciplinaOnlineMapa>,
        regrasAtuais: RegrasAvaliacaoTurma
    ) {
        val estado = estados[trimestreAlvo] ?: return
        withContext(Dispatchers.IO) {
            val resultado = MapasOnlineDataSource.calcularResultadoAvaliacao(
                firestore, salaId, trimestreAlvo, alunos, disciplinas, regrasAtuais
            )
            val classe = MapasOnlineDataSource.calcularAproveitamentoPedagogico(
                turmaNome, alunos, resultado
            )
            val nomesDisciplinas = resultado.map { it.nome }
            val nivelCumprimento = NivelCumprimentoOnlineRepository.buscar(
                firestore, salaId, trimestreAlvo, nomesDisciplinas
            )

            withContext(Dispatchers.Main) {
                estado.classe.value = classe
                estado.disciplinas.value = resultado
                estado.nivelCumprimento.value = nivelCumprimento
                estado.carregando.value = false
            }
        }
    }

    fun salvarCelulaNivelCumprimento(
        trimestreAlvo: Int,
        dados: NivelCumprimento,
        disciplina: String,
        classeIndex: Int,
        ap: Int,
        ad: Int
    ) {
        val estado = estados[trimestreAlvo] ?: return
        estado.nivelCumprimento.value = dados

        salvarDebounceJob?.cancel()
        salvarDebounceJob = scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(500)
            NivelCumprimentoOnlineRepository.salvarCelula(
                firestore, salaId, trimestreAlvo, disciplina, classeIndex, ap, ad
            )
        }
    }

    LaunchedEffect(salaId, trimestre) {
        if (salaId.isBlank()) {
            salaNaoEncontrada = true
            return@LaunchedEffect
        }

        // Nome da sala, caso não tenha vindo por parâmetro de navegação.
        if (turmaNome.isBlank()) {
            val salaDoc = withContext(Dispatchers.IO) {
                runCatching { firestore.collection("salas").document(salaId).get().await() }.getOrNull()
            }
            if (salaDoc == null || !salaDoc.exists()) {
                salaNaoEncontrada = true
                return@LaunchedEffect
            }
            turmaNome = salaDoc.getString("nome").orEmpty()
        }

        regras = RegrasAvaliacaoOnlineRepository.buscar(firestore, salaId)

        val alunos = MapasOnlineDataSource.buscarAlunos(firestore, salaId)
        val disciplinas = MapasOnlineDataSource.buscarDisciplinas(firestore, salaId)

        // 1. Carrega imediatamente o trimestre visível na UI.
        carregarTrimestreInternal(trimestre, alunos, disciplinas, regras)
        pronto = true

        // 2. Carrega os outros trimestres em segundo plano.
        scope.launch(Dispatchers.IO) {
            for (t in 1..3) {
                if (t != trimestre) {
                    carregarTrimestreInternal(t, alunos, disciplinas, regras)
                }
            }
        }
    }

    LaunchedEffect(turmaNome, trimestre, pronto) {
        if (pronto) {
            onTopBarActionsChange(
                MapasTopBarActions(
                    ativo = true,
                    turmaNome = turmaNome,
                    trimestreAtual = trimestre,
                    onTrimestreChange = {},
                    onAbrirRegras = {}
                )
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(MapasTopBarActions(ativo = false)) }
    }

    when {
        salaNaoEncontrada -> MapasEstadoVazio()
        !pronto -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }
        else -> {
            MapaConteudoComFab(
                estado = estados[trimestre] ?: TrimestreState(),
                trimestre = trimestre,
                turmaNome = turmaNome,
                abrirRegras = abrirRegras,
                onRegrasAbertas = onRegrasAbertas,
                regras = regras,
                onExportarPdf = {
                    trimestreParaExportar = trimestre
                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val nomeTrim = when (trimestre) { 1 -> "T1"; 2 -> "T2"; else -> "T3" }
                    criarPdfLauncher.launch(
                        "MapaCompleto_${turmaNome.replace(" ", "_")}_${nomeTrim}_$ts.pdf"
                    )
                },
                onSalvarRegras = { novasRegras ->
                    regras = novasRegras
                    scope.launch(Dispatchers.IO) {
                        RegrasAvaliacaoOnlineRepository.salvar(firestore, salaId, novasRegras)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Regras guardadas.", Toast.LENGTH_SHORT).show()
                        }
                        val alunos = MapasOnlineDataSource.buscarAlunos(firestore, salaId)
                        val disciplinas = MapasOnlineDataSource.buscarDisciplinas(firestore, salaId)
                        for (t in 1..3) carregarTrimestreInternal(t, alunos, disciplinas, novasRegras)
                    }
                },
                onSalvarNivelCumprimento = { novoNivel, disciplina, classeIndex, ap, ad ->
                    salvarCelulaNivelCumprimento(trimestre, novoNivel, disciplina, classeIndex, ap, ad)
                }
            )
        }
    }
}
