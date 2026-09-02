package com.ap.pautaa.main.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import coil.compose.AsyncImage

private val trimestreTitulos = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppTopBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior? = null,
    escolaNome: String = "E.P.Q-Laranjeiras",
    onRestaurarTurmas: () -> Unit = {},
    onAbrirApoioTecnico: () -> Unit = {},
    onAbrirPerfil: () -> Unit = {},
    escolaActions: EscolaTopBarActions = EscolaTopBarActions(),
    notasActions: NotasTopBarActions = NotasTopBarActions(),
    pautaActions: com.ap.pautaa.main.ui.pauta.PautaTopBarActions = com.ap.pautaa.main.ui.pauta.PautaTopBarActions(),
    alunosActions: com.ap.pautaa.main.ui.alunos.AlunosTopBarActions = com.ap.pautaa.main.ui.alunos.AlunosTopBarActions(),
    seguidoresActions: com.ap.pautaa.main.ui.seguidores.SeguidoresTopBarActions = com.ap.pautaa.main.ui.seguidores.SeguidoresTopBarActions(),
    perfilPrecisaLogin: Boolean = false,
    perfilModoCadastro: Boolean = false,
    perfilNome: String = "",
    perfilFotoUrl: String = "",
    perfilRolado: Boolean = false,
    perfilCorTema: androidx.compose.ui.graphics.Color = com.ap.pautaa.main.ui.perfil.CoresTemaPerfil.first(),
    onPerfilCorTemaChange: (androidx.compose.ui.graphics.Color) -> Unit = {},
    onAbrirConfiguracoes: () -> Unit = {},
    onAbrirNotificacoes: () -> Unit = {},
    mapasActions: com.ap.pautaa.main.ui.mapas.MapasTopBarActions = com.ap.pautaa.main.ui.mapas.MapasTopBarActions(),
    presencaActions: com.ap.pautaa.main.ui.presenca.PresencaTopBarActions = com.ap.pautaa.main.ui.presenca.PresencaTopBarActions(),
    mapaManualActions: com.ap.pautaa.main.ui.mapamanual.MapaManualTopBarActions = com.ap.pautaa.main.ui.mapamanual.MapaManualTopBarActions()
) {
    val isHome = currentDestination?.hasRoute<Home>() == true
    val isNotas = currentDestination?.hasRoute<Notas>() == true
    val isPerfil = currentDestination?.hasRoute<Perfil>() == true
    val isPauta = currentDestination?.hasRoute<Pauta>() == true
    val isAlunos = currentDestination?.hasRoute<AlunosDaTurma>() == true
    val isSeguidores = currentDestination?.hasRoute<Seguidores>() == true && seguidoresActions.ativo
    val isEscola = currentDestination?.hasRoute<Escola>() == true
    val isPresenca = currentDestination?.hasRoute<Presenca>() == true && presencaActions.ativo
    val isMapa = currentDestination?.hasRoute<Mapas>() == true ||
            currentDestination?.hasRoute<MapaTurma>() == true ||
            currentDestination?.hasRoute<MapaEstatistico>() == true ||
            currentDestination?.hasRoute<MapaAproveitamento>() == true
    val isMapaComTrimestre = (currentDestination?.hasRoute<Mapas>() == true ||
            currentDestination?.hasRoute<MapaTurma>() == true) && mapasActions.ativo
    val mostrarBarraEscola = isEscola && escolaActions.ativo &&
            escolaActions.temEscola && escolaActions.isPedagogico
    val isRoot = isHome ||
            currentDestination?.hasRoute<Escola>() == true ||
            currentDestination?.hasRoute<Mapas>() == true ||
            currentDestination?.hasRoute<Perfil>() == true ||
            currentDestination?.hasRoute<Notificacoes>() == true

    val isConfigOuSub = currentDestination?.hasRoute<Configuracoes>() == true ||
            currentDestination?.hasRoute<ConfigPerfilPublico>() == true ||
            currentDestination?.hasRoute<ConfigInfoContacto>() == true ||
            currentDestination?.hasRoute<ConfigDadosPessoais>() == true ||
            currentDestination?.hasRoute<ConfigEscolaTrabalho>() == true ||
            currentDestination?.hasRoute<ConfigConta>() == true
    val isNotificacoes = currentDestination?.hasRoute<Notificacoes>() == true
    val isMapaManual = currentDestination?.hasRoute<MapaManual>() == true && mapaManualActions.ativo

    Column {
        TopAppBar(
            title = {
                if (isPerfil) {
                    if (perfilPrecisaLogin) {
                        Text(
                            text = if (perfilModoCadastro) "Criar conta" else "Login",
                            style = MaterialTheme.typography.titleLarge
                        )
                    } else {
                        Box(contentAlignment = Alignment.CenterStart) {
                            AnimatedVisibility(
                                visible = !perfilRolado,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Text(text = "Perfil", style = MaterialTheme.typography.titleLarge)
                            }
                            com.ap.pautaa.main.ui.perfil.PerfilPill(
                                fotoUrl = perfilFotoUrl,
                                nome = perfilNome,
                                visivel = perfilRolado,
                                corSelecionada = perfilCorTema,
                                onCorSelecionada = onPerfilCorTemaChange
                            )
                        }
                    }
                } else if (isHome) {
                    if (escolaNome.isBlank()) {
                        val hora = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
                        val saudacao = remember(hora) {
                            when (hora) {
                                in 5..11  -> "Bom dia, professor"
                                in 12..17 -> "Boa tarde, professor"
                                else      -> "Boa noite, professor"
                            }
                        }
                        Text(
                            text = saudacao,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Column {
                            Text(
                                text = "ESCOLA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = com.ap.pautaa.escola.abreviarNomeEscola(escolaNome),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (isNotas && notasActions.disciplinaNome.isNotBlank()) {
                    Text(
                        text = "Notas — ${notasActions.disciplinaNome}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isPauta) {
                    Text(
                        text = if (pautaActions.ativo) {
                            pautaActions.titulo
                        } else if (pautaActions.nomeTurma.isNotBlank()) {
                            "Pauta de ${pautaActions.nomeTurma}"
                        } else {
                            "Pauta"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isAlunos && alunosActions.ativo) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = when {
                            alunosActions.mostrarBuscaEPdf && alunosActions.buscaAtiva -> "search"
                            else -> "title"
                        },
                        transitionSpec = {
                            fadeIn(androidx.compose.animation.core.tween(220))
                                .togetherWith(fadeOut(androidx.compose.animation.core.tween(140)))
                        },
                        label = "alunosTopBarContent"
                    ) { state ->
                        when (state) {
                            "search" -> AlunosSearchField(
                                value = alunosActions.searchQuery,
                                onChange = alunosActions.onSearchChange,
                                onFechar = {
                                    if (alunosActions.searchQuery.isNotBlank()) {
                                        alunosActions.onGuardarHistorico(alunosActions.searchQuery)
                                    }
                                    alunosActions.onSearchChange("")
                                    alunosActions.onBuscaAtivaChange(false)
                                }
                            )
                            else -> AlunosTituloComContadores(alunosActions)
                        }
                    }
                } else if (isEscola && escolaActions.ativo) {
                    if (!escolaActions.temEscola) {
                        Text(
                            text = "Criar Minha Escola",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Column {
                            Text(
                                text = "ESCOLA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = escolaActions.escolaNome.ifBlank { "Minha Escola" }
                                    .let { com.ap.pautaa.escola.abreviarNomeEscola(it) },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (isMapaComTrimestre) {
                    var menuTrimestreAberto by remember { mutableStateOf(false) }
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { menuTrimestreAberto = true }
                        ) {
                            Text(
                                text = "Mapas · ${trimestreTitulos.getOrElse(mapasActions.trimestreAtual - 1) { "1º Trimestre" }}" +
                                        if (mapasActions.turmaNome.isNotBlank()) " — ${mapasActions.turmaNome}" else "",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = "Trocar trimestre",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuTrimestreAberto,
                            onDismissRequest = { menuTrimestreAberto = false }
                        ) {
                            trimestreTitulos.forEachIndexed { index, titulo ->
                                DropdownMenuItem(
                                    text = { Text(titulo) },
                                    onClick = {
                                        menuTrimestreAberto = false
                                        mapasActions.onTrimestreChange(index + 1)
                                    }
                                )
                            }
                        }
                    }
                } else if (isPresenca) {
                    Text(
                        text = presencaActions.tituloMes,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isSeguidores) {
                    Text(
                        text = seguidoresActions.titulo,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isMapaManual) {
                    Text(
                        text = "Cria Mapa",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isRoot) {
                    Text(
                        text = "Escola",
                        style = MaterialTheme.typography.titleLarge
                    )
                } else {
                    Text(
                        text = childTitle(currentDestination),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            },
            navigationIcon = {
                if (isPauta && pautaActions.ativo) {
                    IconButton(onClick = pautaActions.onFechar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                } else if (isAlunos && alunosActions.ativo && alunosActions.mostrarBuscaEPdf && alunosActions.buscaAtiva) {
                    IconButton(onClick = {
                        if (alunosActions.searchQuery.isNotBlank()) {
                            alunosActions.onGuardarHistorico(alunosActions.searchQuery)
                        }
                        alunosActions.onSearchChange("")
                        alunosActions.onBuscaAtivaChange(false)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Fechar pesquisa")
                    }
                } else if (isAlunos && alunosActions.onVoltarSubTela != null) {
                    IconButton(onClick = alunosActions.onVoltarSubTela) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                } else if (!isRoot && navController.previousBackStackEntry != null) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                }
            },
            actions = {
                if (isPauta && pautaActions.ativo) {
                    IconButton(onClick = pautaActions.onGerarPdf) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = "Baixar PDF")
                    }
                    IconButton(onClick = pautaActions.onResetar) {
                        Icon(Icons.Outlined.Close, contentDescription = "Resetar")
                    }
                } else if (isPerfil && !perfilPrecisaLogin) {
                    IconButton(onClick = onAbrirConfiguracoes) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações")
                    }
                } else if (isHome) {
                    // Ícone 1: Apoio Técnico (?)
                    IconButton(onClick = onAbrirApoioTecnico) {
                        Icon(Icons.Outlined.HelpOutline, contentDescription = "Apoio Técnico")
                    }
                    // Ícone 2: Sincronizar/Restaurar
                    IconButton(onClick = onRestaurarTurmas) {
                        Icon(Icons.Outlined.Sync, contentDescription = "Restaurar turmas")
                    }
                    // Ícone 3: Avatar do Perfil do Utilizador à direita
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable(onClick = onAbrirPerfil),
                        contentAlignment = Alignment.Center
                    ) {
                        if (perfilFotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = perfilFotoUrl,
                                contentDescription = "Perfil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = "Perfil",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else if (isNotas && notasActions.ativo) {
                    IconButton(onClick = notasActions.onToggleModoRapido) {
                        Icon(
                            Icons.Outlined.Bolt,
                            contentDescription = "Lançamento rápido",
                            tint = if (notasActions.modoRapido) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    var menuExportarAberto by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuExportarAberto = true }) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = "Exportar")
                    }
                    DropdownMenu(
                        expanded = menuExportarAberto,
                        onDismissRequest = { menuExportarAberto = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Exportar PDF") },
                            onClick = { menuExportarAberto = false; notasActions.onExportarPdf() }
                        )
                        DropdownMenuItem(
                            text = { Text("Exportar Word") },
                            onClick = { menuExportarAberto = false; notasActions.onExportarWord() }
                        )
                        DropdownMenuItem(
                            text = { Text("Exportar Excel") },
                            onClick = { menuExportarAberto = false; notasActions.onExportarExcel() }
                        )
                    }
                } else if (isAlunos && alunosActions.ativo) {
                    if (alunosActions.mostrarBuscaEPdf && !alunosActions.buscaAtiva) {
                        val mapaAtivo = alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.IDADE
                        IconButton(
                            onClick = {
                                alunosActions.onFiltroListaChange(
                                    if (mapaAtivo) com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS
                                    else com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.IDADE
                                )
                            }
                        ) {
                            Icon(
                                Icons.Outlined.BarChart,
                                contentDescription = "Mapa da Turma",
                                tint = if (mapaAtivo) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { alunosActions.onBuscaAtivaChange(true) }) {
                            Icon(Icons.Outlined.Search, contentDescription = "Pesquisar aluno")
                        }

                        var menuPdfAberto by remember { mutableStateOf(false) }
                        Box {
                            IconButton(
                                onClick = { menuPdfAberto = true },
                                enabled = !alunosActions.exportando
                            ) {
                                if (alunosActions.exportando) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Exportar PDF")
                                }
                            }
                            DropdownMenu(
                                expanded = menuPdfAberto,
                                onDismissRequest = { menuPdfAberto = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Todos") },
                                    onClick = {
                                        menuPdfAberto = false
                                        alunosActions.onExportarPdf(com.ap.pautaa.main.ui.alunos.FiltroExportacao.TODOS)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Homens") },
                                    onClick = {
                                        menuPdfAberto = false
                                        alunosActions.onExportarPdf(com.ap.pautaa.main.ui.alunos.FiltroExportacao.MASCULINO)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Mulheres") },
                                    onClick = {
                                        menuPdfAberto = false
                                        alunosActions.onExportarPdf(com.ap.pautaa.main.ui.alunos.FiltroExportacao.FEMININO)
                                    }
                                )
                            }
                        }
                    }
                } else if (isMapaComTrimestre) {
                    IconButton(onClick = mapasActions.onAbrirRegras) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Regras de avaliação")
                    }
                } else if (isMapa) {
                    IconButton(onClick = onAbrirConfiguracoes) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Regras de avaliação")
                    }
                } else if (isMapaManual) {
                    IconButton(onClick = mapaManualActions.onCriarMapa) {
                        Icon(Icons.Outlined.Add, contentDescription = "Criar Mapa")
                    }
                } else if (isPresenca) {
                    IconButton(onClick = presencaActions.onEscolherDia) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = "Escolher mês")
                    }
                    IconButton(
                        onClick = presencaActions.onBaixarPdf,
                        enabled = !presencaActions.exportando
                    ) {
                        if (presencaActions.exportando) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Outlined.Download, contentDescription = "Baixar PDF")
                        }
                    }
                } else if (!isPauta && !isConfigOuSub && !isNotificacoes) {
                    IconButton(onClick = onAbrirNotificacoes) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notificações")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            scrollBehavior = scrollBehavior,
            windowInsets = TopAppBarDefaults.windowInsets
        )

        AnimatedVisibility(
            visible = mostrarBarraEscola && escolaActions.mostrarIcones,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.Add,
                    label = "Adicionar",
                    onClick = escolaActions.onAdicionar
                )
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.Groups,
                    label = "Professores",
                    onClick = escolaActions.onAbrirProfessores
                )
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.Map,
                    label = "Mapas",
                    onClick = escolaActions.onAbrirMapaFimDeAno
                )
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.BarChart,
                    label = "Estatísticas",
                    onClick = escolaActions.onAbrirEstatisticas
                )
            }
        }

        AnimatedVisibility(
            visible = isAlunos && alunosActions.ativo && alunosActions.mostrarBuscaEPdf &&
                    alunosActions.buscaAtiva && alunosActions.searchQuery.isBlank() &&
                    alunosActions.historicoPesquisas.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            AlunosHistoricoPesquisas(
                itens = alunosActions.historicoPesquisas,
                onSelecionar = alunosActions.onSelecionarHistorico
            )
        }
    }
}

@Composable
private fun EscolaAtalhoIcone(
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(icone, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun childTitle(destination: NavDestination?): String = when {
    destination?.hasRoute<Disciplinas>() == true -> "Disciplinas"
    destination?.hasRoute<Pauta>() == true -> "Pauta"
    destination?.hasRoute<Notas>() == true -> "Notas"
    destination?.hasRoute<Horario>() == true -> "Horário"
    destination?.hasRoute<Presenca>() == true -> "Presença"
    destination?.hasRoute<Exames>() == true -> "Exames"
    destination?.hasRoute<MapaTurma>() == true -> "Mapas"
    destination?.hasRoute<MapaEstatistico>() == true -> "Mapa Estatístico"
    destination?.hasRoute<MapaAproveitamento>() == true -> "Mapa de Aproveitamento"
    destination?.hasRoute<AlunosDaTurma>() == true -> "Alunos"
    destination?.hasRoute<Configuracoes>() == true -> "Configurações"
    destination?.hasRoute<ConfigPerfilPublico>() == true -> "Perfil Público"
    destination?.hasRoute<ConfigInfoContacto>() == true -> "Informações de Contacto"
    destination?.hasRoute<ConfigDadosPessoais>() == true -> "Dados Pessoais"
    destination?.hasRoute<ConfigEscolaTrabalho>() == true -> "Escola e Trabalho"
    destination?.hasRoute<ConfigConta>() == true -> "Conta"
    destination?.hasRoute<Notificacoes>() == true -> "Notificações"
    destination?.hasRoute<PerfilProfessor>() == true -> "Perfil"
    else -> "Escola"
}

@Composable
private fun AlunosTituloComContadores(alunosActions: com.ap.pautaa.main.ui.alunos.AlunosTopBarActions) {
    var menuAberto by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable { menuAberto = true }
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = buildString {
                    append(alunosActions.titulo ?: "Alunos")
                    append(" ${alunosActions.total}")
                    if (alunosActions.deficientes > 0) append(" · Def. ${alunosActions.deficientes}")
                    if (alunosActions.orfaos > 0) append(" · Órfãos ${alunosActions.orfaos}")
                },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = "Mais filtros",
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = menuAberto,
            onDismissRequest = { menuAberto = false }
        ) {
            DropdownMenuItem(
                text = { Text("Todos os alunos (${alunosActions.total})") },
                leadingIcon = if (alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null,
                onClick = {
                    menuAberto = false
                    alunosActions.onFiltroListaChange(com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS)
                }
            )
            DropdownMenuItem(
                text = { Text("Deficientes (${alunosActions.deficientes})") },
                leadingIcon = if (alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.DEFICIENCIA) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null,
                onClick = {
                    menuAberto = false
                    alunosActions.onFiltroListaChange(
                        if (alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.DEFICIENCIA)
                            com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS
                        else com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.DEFICIENCIA
                    )
                }
            )
            DropdownMenuItem(
                text = { Text("Órfãos (${alunosActions.orfaos})") },
                leadingIcon = if (alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.ORFAOS) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null,
                onClick = {
                    menuAberto = false
                    alunosActions.onFiltroListaChange(
                        if (alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.ORFAOS)
                            com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS
                        else com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.ORFAOS
                    )
                }
            )
        }
    }
}

@Composable
private fun AlunosSearchField(value: String, onChange: (String) -> Unit, onFechar: () -> Unit) {
    val cor = MaterialTheme.colorScheme.onSurface
    val focusRequester = remember { FocusRequester() }

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(value, TextRange(value.length)))
    }

    LaunchedEffect(value) {
        if (value != textFieldValue.text) {
            textFieldValue = textFieldValue.copy(
                text = value,
                selection = TextRange(value.length)
            )
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = cor.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
        androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = textFieldValue,
            onValueChange = {
                textFieldValue = it
                if (value != it.text) {
                    onChange(it.text)
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = cor),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(cor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                if (textFieldValue.text.isEmpty()) {
                    Text(
                        "Pesquisar aluno...",
                        style = MaterialTheme.typography.titleMedium,
                        color = cor.copy(alpha = 0.5f)
                    )
                }
                inner()
            }
        )
        IconButton(
            onClick = { if (value.isNotEmpty()) onChange("") else onFechar() },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(Icons.Outlined.Close, contentDescription = if (value.isNotEmpty()) "Limpar" else "Fechar pesquisa", tint = cor, modifier = Modifier.size(16.dp))
        }
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

@Composable
private fun AlunosHistoricoPesquisas(itens: List<String>, onSelecionar: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        itens.forEach { termo ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelecionar(termo) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
                androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
                Text(
                    text = termo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "↖",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}