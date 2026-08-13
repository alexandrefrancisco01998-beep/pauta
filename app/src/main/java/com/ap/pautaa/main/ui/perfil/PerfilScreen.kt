package com.ap.pautaa.main.ui.perfil

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

/**
 * Ecrã de Perfil em Compose puro (rota do NavHost novo, main/navigation/App.kt).
 *
 * Layout inspirado nas referências enviadas pelo Miguel (header que colapsa
 * ao rolar mostrando foto+nome na topbar, card de métricas "Interação",
 * tabs com indicador, grids de conteúdo) — mas com os dados reais do
 * Pautaa: perfil do professor no Firestore, seguidores/seguindo no Realtime
 * Database, mapas pedagógicos, publicações e outros professores.
 *
 * Depende de coil-compose (AsyncImage) para carregar fotoUrl/imageUrl.
 * Se o módulo ainda não tiver a dependência, adicionar:
 *   implementation("io.coil-kt:coil-compose:2.6.0")
 */
@Composable
fun PerfilScreen(
    userId: String? = null,
    onVoltar: () -> Unit = {},
    onEditarPerfil: () -> Unit = {},
    onAbrirConfiguracoes: () -> Unit = {},
    onAbrirSeguidores: (aba: Int) -> Unit = {},
    onAbrirTodosProfessores: () -> Unit = {},
    onAbrirProfessor: (String) -> Unit = {},
    onAbrirMapa: (String) -> Unit = {},
    onAbrirMaterial: (Publicacao) -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: PerfilViewModel = viewModel(
        factory = PerfilViewModel.factory(context.applicationContext as android.app.Application)
    )
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userId) { viewModel.iniciar(userId) }

    LaunchedEffect(uiState.mensagem) {
        uiState.mensagem?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumirMensagem()
        }
    }

    // Sem utilizador autenticado: mostra só o login, sem Header nenhum.
    if (uiState.precisaLogin) {
        LoginScreen(onAutenticado = { viewModel.aoLogar() })
        return
    }

    val scrollState = rememberScrollState()
    val headerColapsado = scrollState.value > 200

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            PerfilTopBar(
                nome = uiState.nome,
                fotoUrl = uiState.fotoUrl,
                colapsado = headerColapsado,
                donoDoPerfil = uiState.donoDoPerfil,
                onVoltar = onVoltar,
                onEditarPerfil = onEditarPerfil,
                onAbrirConfiguracoes = onAbrirConfiguracoes
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                PerfilCabecalho(
                    uiState = uiState,
                    onSeguirClick = { viewModel.alternarSeguir() },
                    onSeguidoresClick = { onAbrirSeguidores(0) },
                    onSeguindoClick = { onAbrirSeguidores(1) },
                    onEncontrarColegas = onAbrirTodosProfessores
                )

                Spacer(Modifier.height(16.dp))
                InteracaoCard(uiState = uiState)
                Spacer(Modifier.height(20.dp))

                PerfilTabs(
                    abaSelecionada = uiState.abaSelecionada,
                    onAbaSelecionada = { viewModel.selecionarAba(it) }
                )

                Spacer(Modifier.height(12.dp))

                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    when (uiState.abaSelecionada) {
                        PerfilTab.DESTAQUES -> ConteudoDestaques(
                            uiState = uiState,
                            onAbrirTodosProfessores = onAbrirTodosProfessores,
                            onAbrirProfessor = onAbrirProfessor,
                            onAbrirMaterial = onAbrirMaterial
                        )
                        PerfilTab.AULAS -> ConteudoAulas(onAbrirMapa = onAbrirMapa)
                        PerfilTab.MATERIAIS -> ConteudoMateriais(
                            carregando = uiState.carregando,
                            publicacoes = uiState.publicacoes,
                            onAbrirMaterial = onAbrirMaterial
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────
//  TOP BAR — colapsa e mostra foto+nome ao rolar, como nas imagens
// ─────────────────────────────────────────────────────────

@Composable
private fun PerfilTopBar(
    nome: String,
    fotoUrl: String,
    colapsado: Boolean,
    donoDoPerfil: Boolean,
    onVoltar: () -> Unit,
    onEditarPerfil: () -> Unit,
    onAbrirConfiguracoes: () -> Unit
) {
    var menuAberto by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (colapsado) 4.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(visible = colapsado) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    FotoPerfil(fotoUrl = fotoUrl, tamanho = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = nome.ifBlank { "Perfil" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            AnimatedVisibility(visible = !colapsado) {
                IconButton(onClick = onVoltar) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
            }

            Spacer(Modifier.weight(1f))

            Box {
                IconButton(onClick = { menuAberto = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opções")
                }
                DropdownMenu(expanded = menuAberto, onDismissRequest = { menuAberto = false }) {
                    if (donoDoPerfil) {
                        DropdownMenuItem(
                            text = { Text("Editar Perfil") },
                            onClick = { menuAberto = false; onEditarPerfil() }
                        )
                        DropdownMenuItem(
                            text = { Text("Configurações") },
                            onClick = { menuAberto = false; onAbrirConfiguracoes() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Compartilhar Perfil") },
                            onClick = { menuAberto = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Reportar") },
                            onClick = { menuAberto = false }
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CABEÇALHO — foto grande, nome, especialidade, seguidores/seguindo
// ─────────────────────────────────────────────────────────

@Composable
private fun PerfilCabecalho(
    uiState: PerfilUiState,
    onSeguirClick: () -> Unit,
    onSeguidoresClick: () -> Unit,
    onSeguindoClick: () -> Unit,
    onEncontrarColegas: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                FotoPerfil(
                    fotoUrl = uiState.fotoUrl,
                    tamanho = 84.dp,
                    borda = uiState.isPro
                )
                if (uiState.isPro) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = "Pro",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp)
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = uiState.nomeFormatado,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.isPro) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verificado",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = uiState.especialidade.ifBlank { "Especialidade não definida" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row {
            ContadorTexto(valor = uiState.seguidores, label = "Seguidores", onClick = onSeguidoresClick)
            Spacer(Modifier.width(24.dp))
            ContadorTexto(valor = uiState.seguindo, label = "Seguindo", onClick = onSeguindoClick)
        }

        if (uiState.sobre.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = uiState.sobre,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.donoDoPerfil) {
                Button(
                    onClick = onEncontrarColegas,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Encontrar Colegas")
                }
            } else {
                Button(
                    onClick = onSeguirClick,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    colors = if (uiState.aSeguir) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(if (uiState.aSeguir) "Seguindo" else "Seguir")
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(onClick = { }) {
                    Icon(Icons.Default.Share, contentDescription = "Compartilhar perfil")
                }
            }
        }
    }
}

@Composable
private fun ContadorTexto(valor: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = formatarContador(valor), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatarContador(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> "$count"
}

// ─────────────────────────────────────────────────────────
//  CARD DE INTERAÇÃO — métricas do professor (equivalente ao card
//  "Interação" das imagens de referência, com dados reais do Pautaa)
// ─────────────────────────────────────────────────────────

@Composable
private fun InteracaoCard(uiState: PerfilUiState) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Interação", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))

            val totalMateriais = if (uiState.publicacoes.isNotEmpty()) uiState.publicacoes.size else uiState.materiaisRecentes.size
            val metricas = listOf(
                Triple(Icons.Default.Groups, "${uiState.seguidores}", "Seguidores"),
                Triple(Icons.Default.PersonAdd, "${uiState.seguindo}", "Seguindo"),
                Triple(Icons.Default.Description, "$totalMateriais", "Materiais"),
                Triple(Icons.Default.WorkspacePremium, if (uiState.isPro) "Sim" else "Não", "Conta Pro")
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                metricas.forEach { (icon, valor, label) ->
                    MetricaItem(icon = icon, valor = valor, label = label, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MetricaItem(icon: ImageVector, valor: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(valor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ─────────────────────────────────────────────────────────
//  TABS — Destaques / Aulas / Materiais
// ─────────────────────────────────────────────────────────

@Composable
private fun PerfilTabs(abaSelecionada: PerfilTab, onAbaSelecionada: (PerfilTab) -> Unit) {
    val abas = listOf(
        PerfilTab.DESTAQUES to "Destaques",
        PerfilTab.AULAS to "Aulas",
        PerfilTab.MATERIAIS to "Materiais"
    )
    val indiceSelecionado = abas.indexOfFirst { it.first == abaSelecionada }.coerceAtLeast(0)

    TabRow(selectedTabIndex = indiceSelecionado) {
        abas.forEach { (tab, label) ->
            Tab(
                selected = tab == abaSelecionada,
                onClick = { onAbaSelecionada(tab) },
                text = { Text(label, fontWeight = if (tab == abaSelecionada) FontWeight.Bold else FontWeight.Normal) }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────
//  ABA DESTAQUES — materiais recentes + outros professores
// ─────────────────────────────────────────────────────────

@Composable
private fun ConteudoDestaques(
    uiState: PerfilUiState,
    onAbrirTodosProfessores: () -> Unit,
    onAbrirProfessor: (String) -> Unit,
    onAbrirMaterial: (Publicacao) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text("Meus Materiais", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        if (uiState.materiaisRecentes.isEmpty()) {
            EstadoVazio(texto = "Nenhum material publicado ainda")
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(uiState.materiaisRecentes, key = { it.id }) { publicacao ->
                    CardMaterial(publicacao = publicacao, onClick = { onAbrirMaterial(publicacao) })
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Outros Professores", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "Ver todos",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onAbrirTodosProfessores)
            )
        }
        Spacer(Modifier.height(10.dp))

        if (uiState.professores.isEmpty()) {
            EstadoVazio(texto = "Nenhum professor encontrado")
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(uiState.professores, key = { it.id }) { professor ->
                    CardProfessor(professor = professor, onClick = { onAbrirProfessor(professor.id) })
                }
            }
        }
    }
}

@Composable
private fun CardMaterial(publicacao: Publicacao, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(140.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (!publicacao.imageUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = publicacao.imageUrl,
                    contentDescription = publicacao.titulo,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                publicacao.titulo,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                publicacao.materia.ifBlank { "Documento" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CardProfessor(professor: Professor, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(84.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FotoPerfil(fotoUrl = professor.photoUrl, tamanho = 64.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            professor.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            professor.specialty.ifBlank { "Sem especialidade" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ─────────────────────────────────────────────────────────
//  ABA AULAS — grid de mapas pedagógicos e ferramentas
// ─────────────────────────────────────────────────────────

private val itensAulas = listOf(
    Triple("Mapa de Aproveitamento Pedagógico", Icons.Default.Assignment, "aproveitamento"),
    Triple("Mapa de Nível de Cumprimento do Programa", Icons.Default.Bolt, "cumprimento"),
    Triple("Mapa de Resultados de Avaliação", Icons.Default.Star, "avaliacao"),
    Triple("Criar Horário", Icons.Default.Schedule, "horario"),
    Triple("Criar Provas e Testes", Icons.Default.Quiz, "provas")
)

@Composable
private fun ConteudoAulas(onAbrirMapa: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().height(420.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp)
    ) {
        items(itensAulas) { (titulo, icon, id) ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onAbrirMapa(id) },
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp).height(110.dp)) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.weight(1f))
                    Text(
                        titulo,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  ABA MATERIAIS — publicações do professor (com download)
// ─────────────────────────────────────────────────────────

@Composable
private fun ConteudoMateriais(
    carregando: Boolean,
    publicacoes: List<Publicacao>,
    onAbrirMaterial: (Publicacao) -> Unit
) {
    if (carregando) {
        Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (publicacoes.isEmpty()) {
        EstadoVazio(texto = "Nenhuma publicação disponível", modifier = Modifier.padding(top = 24.dp))
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().height(560.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp)
    ) {
        items(publicacoes, key = { it.id }) { publicacao ->
            CardMaterialCompleto(publicacao = publicacao, onClick = { onAbrirMaterial(publicacao) })
        }
    }
}

@Composable
private fun CardMaterialCompleto(publicacao: Publicacao, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!publicacao.imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = publicacao.imageUrl,
                        contentDescription = publicacao.titulo,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    publicacao.titulo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (publicacao.materia.isNotEmpty()) "${publicacao.materia} — ${formatarTempoAtras(publicacao.timestamp)}"
                    else formatarTempoAtras(publicacao.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!publicacao.documentUrl.isNullOrEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Baixar PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private fun formatarTempoAtras(timestamp: Long): String {
    if (timestamp == 0L) return "Recente"
    val diff = System.currentTimeMillis() - timestamp
    val minutos = diff / 60000
    val horas = minutos / 60
    val dias = horas / 24
    val semanas = dias / 7
    val meses = dias / 30
    return when {
        meses > 0 -> "${meses}m atrás"
        semanas > 0 -> "${semanas}sem atrás"
        dias > 0 -> "${dias}d atrás"
        horas > 0 -> "${horas}h atrás"
        minutos > 0 -> "${minutos}min atrás"
        else -> "Agora"
    }
}

// ─────────────────────────────────────────────────────────
//  COMPONENTES REUTILIZÁVEIS
// ─────────────────────────────────────────────────────────

@Composable
private fun FotoPerfil(fotoUrl: String, tamanho: Dp, borda: Boolean = false) {
    Box(
        modifier = Modifier
            .size(tamanho)
            .clip(CircleShape)
            .then(
                if (borda) Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
                else Modifier
            )
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (fotoUrl.isNotEmpty()) {
            AsyncImage(
                model = fotoUrl,
                contentDescription = "Foto de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.Person,
                contentDescription = "Foto de perfil",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(tamanho / 2)
            )
        }
    }
}

@Composable
private fun EstadoVazio(texto: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().height(80.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
