package com.ap.pautaa.main.ui.notas

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.MTHelper
import com.ap.pautaa.main.navigation.NotasTopBarActions
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/**
 * Substitui a antiga NotaActivity: nada de Activity/toolbar/menu próprios —
 * este composable já vive dentro do NavHost/Scaffold do App.kt, que já dá
 * TopBar e BottomBar. Ele só monta o estado (repositório, cache, store,
 * exportador) e delega o desenho para [NotaScreen] (NotaScreen.kt, ficheiro
 * portado do pacote `notas` original).
 *
 * Os ícones de "Lançamento Rápido" e "Exportar" (que na Activity viviam na
 * toolbar) agora são publicados via [onTopBarActionsChange] — quem desenha
 * os botões de facto é a AppTopBar (navigation/TopBar.kt), que só lê o
 * [NotasTopBarActions] mais recente. Ao sair da rota, publicamos
 * `NotasTopBarActions()` (estado neutro) para os ícones desaparecerem da
 * TopBar assim que o utilizador navega para outro ecrã.
 *
 * [disciplinaNome] já vem preenchido pela rota `Notas` (ver Routes.kt),
 * passado por DisciplinasScreen/PautaScreen no momento da navegação.
 *
 * TODO: [turmaNome] e [professorNome] ainda não vêm na rota `Notas` atual
 * (Routes.kt só tem turmaId/disciplinaId/disciplinaNome). São precisos em
 * `sincronizarPendentes()` para a notificação ao encarregado. Mesma solução
 * usada para disciplinaNome: acrescentar os campos à rota `Notas` a partir
 * de quem já tem esses valores em mãos (DisciplinasScreen/PautaScreen/TurmasScreen).
 * Deixei placeholders "" para o projeto compilar entretanto.
 */
@Composable
fun NotasScreen(
    turmaId: String,
    disciplinaId: String,
    disciplinaNome: String = "",
    turmaNome: String = "",
    professorNome: String = "",
    onTopBarActionsChange: (NotasTopBarActions) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val turmaIdLong = remember(turmaId) { turmaId.toLongOrNull() ?: -1L }
    val disciplinaIdLong = remember(disciplinaId) { disciplinaId.toLongOrNull() ?: -1L }

    // Nome vem da rota Notas (preenchido em DisciplinasScreen/PautaScreen ao navegar).
    var disciplinaNome by remember(disciplinaNome) {
        mutableStateOf(disciplinaNome.ifBlank { "Disciplina" })
    }

    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }

    val notaRepository = remember { NotaRepository(context) }
    val notasCache = remember { NotasCache(notaRepository) }
    val mtHelper = remember { MTHelper(context) }
    val alunoHelper = remember { AlunoHelper(context) }
    val store = remember(disciplinaIdLong) { NotasStore(notasCache, disciplinaIdLong, scope) }

    // Busca dos alunos passa a ser assíncrona (fora da UI thread) e com
    // estado próprio de carregamento — antes rodava direto no remember{},
    // que é síncrono: se o Room demorasse, a tela desenhava a tabela vazia
    // sem nenhum spinner. Agora EstadoCarregando cobre esse intervalo também.
    var alunosList by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var carregandoAlunos by remember { mutableStateOf(true) }

    LaunchedEffect(turmaIdLong) {
        carregandoAlunos = true
        alunosList = withContext(Dispatchers.IO) {
            alunoHelper.getAlunosByTurma(turmaIdLong)
                .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
        }
        carregandoAlunos = false
    }

    val exportador = remember(alunosList, disciplinaNome, turmaIdLong) {
        CadernetaExporter(
            context = context,
            notasCache = notasCache,
            alunosList = { alunosList },
            disciplinaNome = { disciplinaNome },
            turmaId = { turmaIdLong }
        )
    }

    var mostrarDica by remember { mutableStateOf(false) }
    var modoRapido by remember { mutableStateOf(false) }
    var bytesPendentes by remember { mutableStateOf<ByteArray?>(null) }

    // Substitui a leitura/escrita de SharedPreferences do onCreate original.
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("pautaa_banners_prefs", android.content.Context.MODE_PRIVATE)
        mostrarDica = !prefs.getBoolean("banner_nota_activity", false)
    }

    // Só dispara depois que os alunos chegaram (evita chamar store.carregar
    // com lista vazia enquanto a busca real ainda está em curso).
    LaunchedEffect(alunosList, carregandoAlunos) {
        if (!carregandoAlunos) {
            store.carregar(alunosList.map { it.id })
        }
    }

    // Substitui o onPause() da Activity: dispara ao sair da composição
    // (trocar de aba, voltar atrás), igual à sincronização original. Também
    // "limpa" as ações da TopBar para os ícones de Notas não ficarem
    // pendurados quando o utilizador navega para outro ecrã.
    DisposableEffect(Unit) {
        onDispose {
            store.sincronizarPendentes(
                turmaId = turmaIdLong,
                turmaNome = turmaNome,
                disciplinaNome = disciplinaNome,
                professorNome = professorNome
            )
            onTopBarActionsChange(NotasTopBarActions())
        }
    }

    // ── Exportação: PDF direto; Word/Excel passam por gerarCadernetaRemota
    // (assíncrono) e só abrem o seletor de local quando os bytes chegam ──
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

    // Publica as ações mais atuais para a TopBar sempre que algo relevante
    // mudar (ex.: `modoRapido` liga/desliga o próprio ícone destacado).
    LaunchedEffect(modoRapido, disciplinaNome) {
        onTopBarActionsChange(
            NotasTopBarActions(
                ativo = true,
                disciplinaNome = disciplinaNome,
                modoRapido = modoRapido,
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
                alunoId, nome, turmaIdLong, disciplinaIdLong, disciplinaNome, tri, mt
            )
        }
    )

    // TODO: na Activity original, voltar atrás com `modoRapido = true`
    // fechava o modo rápido em vez de sair do ecrã (onBackPressedDispatcher).
    // Se quiser o mesmo comportamento aqui, adicione um
    // `BackHandler(enabled = modoRapido) { modoRapido = false }`
    // (import androidx.activity.compose.BackHandler).
}
