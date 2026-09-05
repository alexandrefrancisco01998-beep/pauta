package com.ap.pautaa.main.ui.alunos

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.escola.mapas.EstatisticaHelper
import com.ap.pautaa.foto.DialogImportarFotoCompose
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.Collator
import java.util.Locale

@Composable
fun AlunosSalaOnlineScreen(
    salaId: String,
    onTotalChange: (Int) -> Unit = {},
    onAbrirLogin: () -> Unit = {},
    onAbrirPagamento: () -> Unit = {},
    onTopBarActionsChange: (AlunosTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }
    val estatisticaHelper = remember { EstatisticaHelper(context) }

    var alunos by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var carregando by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var buscaAtiva by remember { mutableStateOf(false) }
    var historicoPesquisas by remember(salaId) {
        mutableStateOf(AlunosSearchHistory.carregar(context, salaId.hashCode().toLong()))
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var mostrarImportarFoto by remember { mutableStateOf(false) }
    var editingAluno by remember { mutableStateOf<Aluno?>(null) }
    var deletingAluno by remember { mutableStateOf<Aluno?>(null) }
    var alunoParaSituacao by remember { mutableStateOf<Aluno?>(null) }
    var codigoAlunoSelecionado by remember { mutableStateOf<Pair<String, String>?>(null) }
    var filtroLista by remember { mutableStateOf(FiltroListaAlunos.TODOS) }

    // ── Escuta em tempo real do Firestore + Sincronização SQLite Local ──────
    DisposableEffect(salaId) {
        carregando = true

        // Metadados da sala (escolaId real, nome, classe) — lidos uma única vez
        // por composição desta tela, não a cada emissão do listener de alunos
        // abaixo, para evitar uma leitura de rede repetida a cada mudança.
        var salaEscolaId: String? = null
        var salaNome = ""
        var salaClasse = ""
        val metadadosSalaProntos = coroutineScope.launch(Dispatchers.IO) {
            val salaDoc = runCatching {
                firestore.collection("salas").document(salaId).get().await()
            }.getOrNull()
            salaEscolaId = salaDoc?.getString("escolaId")
            salaNome = salaDoc?.getString("nome").orEmpty()
            salaClasse = salaDoc?.getString("classe").orEmpty()
        }

        val listener: ListenerRegistration = firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .addSnapshotListener { snapshot, error ->
                carregando = false
                if (error != null) {
                    Toast.makeText(context, "Erro ao carregar alunos online", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val lista = snapshot.documents.mapIndexed { index, doc ->
                        Aluno(
                            id = doc.id.hashCode().toLong(),
                            codigoUnicoAluno = doc.id,
                            nome = doc.getString("nome") ?: "",
                            genero = doc.getString("genero") ?: "H",
                            idade = doc.getLong("idade")?.toInt() ?: 0,
                            disciplinaId = salaId.hashCode().toLong(),
                            numero = index + 1,
                            temDeficiencia = doc.getBoolean("temDeficiencia") ?: false,
                            tipoDeficiencia = doc.getString("tipoDeficiencia") ?: "",
                            ehOrfao = doc.getBoolean("ehOrfao") ?: false,
                            tipoOrfao = doc.getString("tipoOrfao") ?: "",
                            // Situação na turma — usada pelo Mapa de Aproveitamento Pedagógico.
                            // Só existe no Firestore a partir desta versão; salas antigas sem
                            // estes campos caem nos defaults (matriculado normal, sem saída).
                            entradaTardia = doc.getBoolean("entradaTardia") ?: false,
                            statusSaida = doc.getString("statusSaida") ?: "",
                            motivoSaida = doc.getString("motivoSaida") ?: ""
                        )
                    }.sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }

                    alunos = lista
                    onTotalChange(lista.size)

                    // Persiste a lista atualizada no SQLite para consulta dos Mapas da Escola.
                    // O escolaId usado aqui tem de ser o MESMO usado por MapaEstatisticoScreen
                    // (o id do documento em "escolas"), nunca o nome da escola — por isso vem
                    // do próprio documento da sala (campo "escolaId"), não de EscolaHelper (que
                    // guarda o nome, não o id, e causaria os dados nunca baterem entre as duas
                    // telas). A turma também é gravada via salvarTurma: a consulta que monta o
                    // mapa estatístico parte da tabela de turmas com um JOIN para os alunos,
                    // então sem essa linha os alunos gravados aqui nunca apareceriam lá.
                    coroutineScope.launch(Dispatchers.IO) {
                        metadadosSalaProntos.join()
                        val escolaIdReal = salaEscolaId
                        if (escolaIdReal.isNullOrBlank()) return@launch

                        estatisticaHelper.salvarTurma(
                            escolaId = escolaIdReal,
                            turmaId = salaId,
                            nome = salaNome,
                            classe = salaClasse
                        )
                        estatisticaHelper.salvarAlunosDaTurma(
                            escolaId = escolaIdReal,
                            turmaId = salaId,
                            alunos = lista
                        )
                    }
                }
            }

        onDispose { listener.remove() }
    }

    val listState = rememberLazyListState()
    val fabExpandido by remember { derivedStateOf { !listState.isScrollInProgress } }

    val filteredAlunos = remember(alunos, searchQuery, filtroLista) {
        val porBusca = if (searchQuery.isBlank()) alunos
        else alunos.filter { it.nome.contains(searchQuery, ignoreCase = true) }
        when (filtroLista) {
            FiltroListaAlunos.DEFICIENCIA -> porBusca.filter { it.temDeficiencia }
            FiltroListaAlunos.ORFAOS -> porBusca.filter { it.ehOrfao }
            else -> porBusca
        }
    }

    LaunchedEffect(searchQuery, buscaAtiva, historicoPesquisas, alunos, filtroLista) {
        onTopBarActionsChange(
            AlunosTopBarActions(
                ativo = true,
                total = alunos.size,
                orfaos = alunos.count { it.ehOrfao },
                deficientes = alunos.count { it.temDeficiencia },
                searchQuery = searchQuery,
                mostrarBuscaEPdf = true,
                buscaAtiva = buscaAtiva,
                onBuscaAtivaChange = { buscaAtiva = it },
                onSearchChange = { searchQuery = it },
                historicoPesquisas = historicoPesquisas,
                onSelecionarHistorico = { termo -> searchQuery = termo },
                onGuardarHistorico = { termo ->
                    historicoPesquisas = AlunosSearchHistory.adicionar(context, salaId.hashCode().toLong(), termo)
                },
                filtroLista = filtroLista,
                onFiltroListaChange = { filtroLista = it }
            )
        )
    }

    val mapaTurmaEstado = rememberMapaTurmaState(
        turmaId = salaId.hashCode().toLong(),
        alunoHelper = remember { com.ap.pautaa.AlunoHelper(context) },
        alunosIniciais = alunos
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (filtroLista != FiltroListaAlunos.IDADE) {
                Column(horizontalAlignment = Alignment.End) {
                    ExtendedFloatingActionButton(
                        onClick = { mostrarImportarFoto = true },
                        expanded = fabExpandido,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                        text = { Text("Importar foto") }
                    )
                    Spacer(Modifier.height(12.dp))
                    FloatingActionButton(
                        onClick = { showAddDialog = true }
                    ) { Icon(Icons.Default.Add, contentDescription = "Adicionar aluno online") }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (carregando) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                }
            } else if (filtroLista == FiltroListaAlunos.IDADE) {
                MapaTurmaConteudo(estado = mapaTurmaEstado)
            } else {
                ListaAlunosContent(
                    alunos = filteredAlunos,
                    onEditAluno = { editingAluno = it },
                    onDeleteAluno = { deletingAluno = it },
                    onVerCodigoAluno = { aluno ->
                        codigoAlunoSelecionado = Pair(aluno.nome, "ONLINE-${aluno.id}")
                    },
                    onImprimirAluno = {},
                    onEditarSituacao = { aluno -> alunoParaSituacao = aluno },
                    listState = listState
                )
                AnimatedVisibility(
                    visible = filteredAlunos.isEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    EmptyState(isSearching = searchQuery.isNotBlank())
                }
            }
        }
    }

    // ── Importar fotos em lote no Firestore ─────────────────────────────────
    if (mostrarImportarFoto) {
        DialogImportarFotoCompose(
            disciplinaId = salaId.hashCode().toLong(),
            onDismiss = { mostrarImportarFoto = false },
            onNomesImportados = { nomes ->
                coroutineScope.launch {
                    val uid = auth.currentUser?.uid ?: ""
                    val batch = firestore.batch()
                    var contadorNovos = 0

                    nomes.forEach { (nomeRaw, genero) ->
                        val docRef = firestore.collection("salas").document(salaId).collection("alunos").document()
                        val dados = mapOf(
                            "nome" to nomeRaw.trim(),
                            "genero" to genero,
                            "idade" to 12,
                            "temDeficiencia" to false,
                            "tipoDeficiencia" to "",
                            "ehOrfao" to false,
                            "tipoOrfao" to "",
                            "criadoPor" to uid,
                            "dataCriacao" to Timestamp.now()
                        )
                        batch.set(docRef, dados)
                        contadorNovos++
                    }

                    if (contadorNovos > 0) {
                        val salaRef = firestore.collection("salas").document(salaId)
                        batch.update(salaRef, "totalAlunos", FieldValue.increment(contadorNovos.toLong()))
                    }

                    batch.commit().await()
                    Toast.makeText(context, "$contadorNovos aluno(s) adicionado(s)", Toast.LENGTH_SHORT).show()
                }
            },
            onAbrirLogin = onAbrirLogin,
            onAbrirPagamento = onAbrirPagamento
        )
    }

    // ── Adicionar um único aluno no Firestore ────────────────────────────────
    if (showAddDialog) {
        AlunoFormDialog(
            title = "Adicionar Aluno (Online)",
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                coroutineScope.launch {
                    try {
                        val uid = auth.currentUser?.uid ?: ""
                        val alunoData = hashMapOf(
                            "nome" to nome,
                            "idade" to idade,
                            "genero" to genero,
                            "temDeficiencia" to temDef,
                            "tipoDeficiencia" to tipoDef,
                            "ehOrfao" to ehOrfao,
                            "tipoOrfao" to tipoOrfao,
                            "criadoPor" to uid,
                            "dataCriacao" to Timestamp.now()
                        )

                        firestore.collection("salas")
                            .document(salaId)
                            .collection("alunos")
                            .add(alunoData)
                            .await()

                        firestore.collection("salas")
                            .document(salaId)
                            .update("totalAlunos", FieldValue.increment(1))
                            .await()

                        Toast.makeText(context, "Aluno adicionado com sucesso!", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Erro ao salvar aluno: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
                showAddDialog = false
            }
        )
    }

    // ── Editar aluno existente no Firestore ──────────────────────────────────
    editingAluno?.let { aluno ->
        AlunoFormDialog(
            title = "Editar Aluno (Online)",
            initial = aluno,
            onDismiss = { editingAluno = null },
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                coroutineScope.launch {
                    try {
                        val docs = firestore.collection("salas").document(salaId)
                            .collection("alunos").get().await()
                        val target = docs.documents.find { it.id.hashCode().toLong() == aluno.id }
                        target?.reference?.update(
                            mapOf(
                                "nome" to nome,
                                "genero" to genero,
                                "idade" to idade,
                                "temDeficiencia" to temDef,
                                "tipoDeficiencia" to tipoDef,
                                "ehOrfao" to ehOrfao,
                                "tipoOrfao" to tipoOrfao
                            )
                        )?.await()
                        Toast.makeText(context, "Aluno atualizado!", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Erro ao atualizar: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
                editingAluno = null
            }
        )
    }

    // ── Remover aluno no Firestore ───────────────────────────────────────────
    deletingAluno?.let { aluno ->
        AlertDialog(
            onDismissRequest = { deletingAluno = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Excluir aluno online") },
            text = { Text("Deseja realmente remover ${aluno.nome} desta sala?") },
            confirmButton = {
                TextButton(onClick = {
                    coroutineScope.launch {
                        try {
                            val docs = firestore.collection("salas").document(salaId)
                                .collection("alunos").get().await()
                            val target = docs.documents.find { it.id.hashCode().toLong() == aluno.id }
                            target?.reference?.delete()?.await()

                            firestore.collection("salas")
                                .document(salaId)
                                .update("totalAlunos", FieldValue.increment(-1))
                                .await()

                            Toast.makeText(context, "Aluno removido!", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Erro ao excluir: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    deletingAluno = null
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingAluno = null }) { Text("Cancelar") } }
        )
    }

    codigoAlunoSelecionado?.let { (nome, codigo) ->
        AlertDialog(
            onDismissRequest = { codigoAlunoSelecionado = null },
            icon = { Icon(Icons.Default.QrCode, contentDescription = null) },
            title = { Text("Código do Aluno") },
            text = {
                Column {
                    Text(nome, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(codigo, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = { TextButton(onClick = { codigoAlunoSelecionado = null }) { Text("OK") } }
        )
    }

    // ── Situação do aluno na turma (entrada tardia / saída) no Firestore ─────
    // Usado pelo Mapa de Aproveitamento Pedagógico (100% Firebase). Fica fora
    // do AlunoFormDialog (partilhado com a tela local) para não alterar a sua
    // assinatura.
    alunoParaSituacao?.let { aluno ->
        SituacaoNaTurmaDialog(
            aluno = aluno,
            onDismiss = { alunoParaSituacao = null },
            onSalvar = { entradaTardia, statusSaida, motivoSaida ->
                coroutineScope.launch {
                    try {
                        val docs = firestore.collection("salas").document(salaId)
                            .collection("alunos").get().await()
                        val target = docs.documents.find { it.id.hashCode().toLong() == aluno.id }
                        target?.reference?.update(
                            mapOf(
                                "entradaTardia" to entradaTardia,
                                "statusSaida" to statusSaida,
                                "motivoSaida" to motivoSaida
                            )
                        )?.await()
                        Toast.makeText(context, "Situação do aluno atualizada!", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Erro ao atualizar situação: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
                alunoParaSituacao = null
            }
        )
    }
}

/**
 * Dialog simples para editar a situação do aluno na turma — usado apenas pelo
 * cálculo do Mapa de Aproveitamento Pedagógico (matrículas/entradas/saídas).
 * Não faz parte do AlunoFormDialog partilhado com a tela local.
 */
@Composable
private fun SituacaoNaTurmaDialog(
    aluno: Aluno,
    onDismiss: () -> Unit,
    onSalvar: (entradaTardia: Boolean, statusSaida: String, motivoSaida: String) -> Unit
) {
    var entradaTardia by remember { mutableStateOf(aluno.entradaTardia) }
    var saiuDaTurma by remember { mutableStateOf(aluno.statusSaida == "saiu") }
    var motivoSaida by remember { mutableStateOf(aluno.motivoSaida) }
    val motivos = listOf("Desistência", "Transferência", "Outro")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Situação de ${aluno.nome}") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "Usado no Mapa de Aproveitamento Pedagógico (matrículas, entradas e saídas).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { entradaTardia = !entradaTardia },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = entradaTardia, onCheckedChange = { entradaTardia = it })
                    Text("Entrada depois de 3/3 (entrada tardia)")
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { saiuDaTurma = !saiuDaTurma },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = saiuDaTurma, onCheckedChange = { saiuDaTurma = it })
                    Text("Saiu da turma")
                }

                if (saiuDaTurma) {
                    Spacer(Modifier.height(8.dp))
                    Column {
                        motivos.forEach { opcao ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { motivoSaida = opcao },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = motivoSaida.equals(opcao, ignoreCase = true), onClick = { motivoSaida = opcao })
                                Text(opcao)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSalvar(
                    entradaTardia,
                    if (saiuDaTurma) "saiu" else "",
                    if (saiuDaTurma) motivoSaida else ""
                )
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
