package com.ap.pautaa.main.navigation

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.ap.pautaa.R
import com.ap.pautaa.main.ui.disciplinas.components.AtalhoCartaoMapas
import com.ap.pautaa.main.ui.perfil.CoresTemaPerfil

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
    perfilCorTema: Color = CoresTemaPerfil[1],
    onPerfilCorTemaChange: (androidx.compose.ui.graphics.Color) -> Unit = {},
    perfilPublicoEditandoBio: Boolean = false,
    onFecharEditarBio: () -> Unit = {},
    onAbrirConfiguracoes: () -> Unit = {},
    onAbrirNotificacoes: () -> Unit = {},
    temNovaNotificacao: Boolean = false,
    mapasActions: com.ap.pautaa.main.ui.mapas.MapasTopBarActions = com.ap.pautaa.main.ui.mapas.MapasTopBarActions(),
    presencaActions: com.ap.pautaa.main.ui.presenca.PresencaTopBarActions = com.ap.pautaa.main.ui.presenca.PresencaTopBarActions(),
    mapaManualActions: com.ap.pautaa.main.ui.mapamanual.MapaManualTopBarActions = com.ap.pautaa.main.ui.mapamanual.MapaManualTopBarActions()
) {
    val trimestreTitulos = listOf(
        stringResource(R.string.topbar_trimestre_1),
        stringResource(R.string.topbar_trimestre_2),
        stringResource(R.string.topbar_trimestre_3)
    )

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
    val isNotificacoes = currentDestination?.hasRoute<Notificacoes>() == true
    val isConfigPerfilPublicoEditandoBio = currentDestination?.hasRoute<ConfigPerfilPublico>() == true && perfilPublicoEditandoBio
    val isRoot = isHome ||
            currentDestination?.hasRoute<Escola>() == true ||
            currentDestination?.hasRoute<Mapas>() == true ||
            currentDestination?.hasRoute<Perfil>() == true

    val isMapaManual = currentDestination?.hasRoute<MapaManual>() == true && mapaManualActions.ativo

    Column {
        TopAppBar(
            title = {
                if (isPerfil) {
                    if (perfilPrecisaLogin) {
                        Text(
                            text = if (perfilModoCadastro) stringResource(R.string.topbar_criar_conta) else stringResource(R.string.topbar_login),
                            style = MaterialTheme.typography.titleLarge
                        )
                    } else {
                        Box(contentAlignment = Alignment.CenterStart) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !perfilRolado,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Text(text = stringResource(R.string.topbar_perfil), style = MaterialTheme.typography.titleLarge)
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
                        val saudacao = when (hora) {
                            in 5..11  -> stringResource(R.string.topbar_saudacao_bom_dia)
                            in 12..17 -> stringResource(R.string.topbar_saudacao_boa_tarde)
                            else      -> stringResource(R.string.topbar_saudacao_boa_noite)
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
                                text = stringResource(R.string.topbar_label_escola),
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
                        text = stringResource(R.string.topbar_titulo_notas, notasActions.disciplinaNome),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isPauta) {
                    Text(
                        text = if (pautaActions.ativo) {
                            pautaActions.titulo
                        } else if (pautaActions.nomeTurma.isNotBlank()) {
                            stringResource(R.string.topbar_titulo_pauta_turma, pautaActions.nomeTurma)
                        } else {
                            stringResource(R.string.topbar_titulo_pauta)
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
                            text = stringResource(R.string.topbar_criar_minha_escola),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Column {
                            Text(
                                text = stringResource(R.string.topbar_label_escola),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = escolaActions.escolaNome.ifBlank { stringResource(R.string.topbar_minha_escola) }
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
                    val trimestreNome = trimestreTitulos.getOrElse(mapasActions.trimestreAtual - 1) { stringResource(R.string.topbar_trimestre_1) }
                    val textoTitulo = if (mapasActions.turmaNome.isNotBlank()) {
                        stringResource(R.string.topbar_titulo_mapas_trimestre, trimestreNome, mapasActions.turmaNome)
                    } else {
                        stringResource(R.string.topbar_titulo_mapas_trimestre_simples, trimestreNome)
                    }
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { menuTrimestreAberto = true }
                        ) {
                            Text(
                                text = textoTitulo,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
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
                        text = stringResource(R.string.topbar_titulo_cria_mapa),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isNotificacoes) {
                    Text(
                        text = stringResource(R.string.topbar_rota_notificacoes),
                        style = MaterialTheme.typography.titleLarge
                    )
                } else if (isConfigPerfilPublicoEditandoBio) {
                    Text(
                        text = "Editar bio",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isRoot) {
                    Text(
                        text = stringResource(R.string.topbar_escola_generico),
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                } else if (isConfigPerfilPublicoEditandoBio) {
                    IconButton(onClick = onFecharEditarBio) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                } else if (isAlunos && alunosActions.ativo && alunosActions.mostrarBuscaEPdf && alunosActions.buscaAtiva) {
                    IconButton(onClick = {
                        if (alunosActions.searchQuery.isNotBlank()) {
                            alunosActions.onGuardarHistorico(alunosActions.searchQuery)
                        }
                        alunosActions.onSearchChange("")
                        alunosActions.onBuscaAtivaChange(false)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                } else if (isAlunos && alunosActions.onVoltarSubTela != null) {
                    IconButton(onClick = alunosActions.onVoltarSubTela) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                } else if (!isRoot && navController.previousBackStackEntry != null) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            },
            actions = {
                if (isPauta && pautaActions.ativo) {
                    val onSalvarAction = pautaActions.onSalvar
                    if (onSalvarAction != null) {
                        Button(
                            onClick = onSalvarAction,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Salvar",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        IconButton(onClick = pautaActions.onGerarPdf) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null)
                        }
                        IconButton(onClick = pautaActions.onResetar) {
                            Icon(Icons.Outlined.Close, contentDescription = null)
                        }
                    }
                } else if (isPerfil && !perfilPrecisaLogin) {
                    IconButton(onClick = onAbrirConfiguracoes) {
                        Icon(Icons.Outlined.Settings, contentDescription = null)
                    }
                } else if (isHome) {
                    IconButton(onClick = onAbrirApoioTecnico) {
                        Icon(Icons.Outlined.HelpOutline, contentDescription = null)
                    }
                    IconButton(onClick = onRestaurarTurmas) {
                        Icon(Icons.Outlined.Sync, contentDescription = null)
                    }
                    IconButton(onClick = onAbrirNotificacoes) {
                        Box {
                            Icon(Icons.Outlined.Notifications, contentDescription = null)
                            if (temNovaNotificacao) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                )
                            }
                        }
                    }
                } else if (isNotas && notasActions.ativo) {
                    NotasSyncIconButton(
                        status = notasActions.syncStatus,
                        onClick = notasActions.onGuardarNotas
                    )
                    IconButton(onClick = notasActions.onToggleModoRapido) {
                        Icon(
                            Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = if (notasActions.modoRapido) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    var menuExportarAberto by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuExportarAberto = true }) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = menuExportarAberto,
                        onDismissRequest = { menuExportarAberto = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.topbar_exportar_pdf)) },
                            onClick = { menuExportarAberto = false; notasActions.onExportarPdf() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.topbar_exportar_word)) },
                            onClick = { menuExportarAberto = false; notasActions.onExportarWord() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.topbar_exportar_excel)) },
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
                                contentDescription = null,
                                tint = if (mapaAtivo) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { alunosActions.onBuscaAtivaChange(true) }) {
                            Icon(Icons.Outlined.Search, contentDescription = null)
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
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                }
                            }
                            DropdownMenu(
                                expanded = menuPdfAberto,
                                onDismissRequest = { menuPdfAberto = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.topbar_filtro_todos)) },
                                    onClick = {
                                        menuPdfAberto = false
                                        alunosActions.onExportarPdf(com.ap.pautaa.main.ui.alunos.FiltroExportacao.TODOS)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.topbar_filtro_homens)) },
                                    onClick = {
                                        menuPdfAberto = false
                                        alunosActions.onExportarPdf(com.ap.pautaa.main.ui.alunos.FiltroExportacao.MASCULINO)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.topbar_filtro_mulheres)) },
                                    onClick = {
                                        menuPdfAberto = false
                                        alunosActions.onExportarPdf(com.ap.pautaa.main.ui.alunos.FiltroExportacao.FEMININO)
                                    }
                                )
                            }
                        }
                    }
                } else if (isEscola && escolaActions.ativo && escolaActions.temEscola && !escolaActions.isPedagogico) {
                    IconButton(onClick = escolaActions.onAbrirStories) {
                        Icon(
                            Icons.Outlined.Groups,
                            contentDescription = null,
                            tint = if (escolaActions.mostrarStories) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else if (isMapaComTrimestre || isMapa) {
                    IconButton(onClick = mapasActions.onAbrirRegras) {
                        Icon(Icons.Outlined.Tune, contentDescription = null)
                    }
                } else if (isMapaManual) {
                    IconButton(onClick = mapaManualActions.onCriarMapa) {
                        Icon(Icons.Outlined.Tune, contentDescription = null)
                    }
                } else if (currentDestination?.hasRoute<Disciplinas>() == true) {
                    AtalhoCartaoMapas()
                } else if (isPresenca) {
                    IconButton(onClick = presencaActions.onEscolherDia) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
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
                            Icon(Icons.Outlined.Download, contentDescription = null)
                        }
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
                    label = stringResource(R.string.topbar_atalho_adicionar),
                    onClick = escolaActions.onAdicionar
                )
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.Groups,
                    label = stringResource(R.string.topbar_atalho_professores),
                    onClick = escolaActions.onAbrirProfessores
                )
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.Map,
                    label = stringResource(R.string.topbar_atalho_mapas),
                    onClick = escolaActions.onAbrirMapaFimDeAno
                )
                EscolaAtalhoIcone(
                    icone = Icons.Outlined.BarChart,
                    label = stringResource(R.string.topbar_atalho_estatisticas),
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

@Composable
private fun childTitle(destination: NavDestination?): String = when {
    destination?.hasRoute<Disciplinas>() == true -> stringResource(R.string.topbar_rota_disciplinas)
    destination?.hasRoute<Pauta>() == true -> stringResource(R.string.topbar_titulo_pauta)
    destination?.hasRoute<Notas>() == true -> stringResource(R.string.topbar_titulo_notas, "")
    destination?.hasRoute<Horario>() == true -> stringResource(R.string.topbar_rota_horario)
    destination?.hasRoute<Presenca>() == true -> stringResource(R.string.topbar_rota_presenca)
    destination?.hasRoute<Exames>() == true -> stringResource(R.string.topbar_rota_exames)
    destination?.hasRoute<MapaTurma>() == true -> stringResource(R.string.bottom_nav_mapas)
    destination?.hasRoute<MapaEstatistico>() == true -> stringResource(R.string.topbar_rota_mapa_estatistico)
    destination?.hasRoute<MapaAproveitamento>() == true -> stringResource(R.string.topbar_rota_mapa_aproveitamento)
    destination?.hasRoute<AlunosDaTurma>() == true -> stringResource(R.string.topbar_rota_alunos)
    destination?.hasRoute<Configuracoes>() == true -> stringResource(R.string.topbar_rota_configuracoes)
    destination?.hasRoute<ConfigPerfilPublico>() == true -> stringResource(R.string.topbar_rota_perfil_publico)
    destination?.hasRoute<ConfigDadosPessoais>() == true -> "Informações Académicas"
    destination?.hasRoute<ConfigEscolaTrabalho>() == true -> stringResource(R.string.topbar_rota_escola_trabalho)
    destination?.hasRoute<ConfigServico>() == true -> "Serviço"
    destination?.hasRoute<ConfigConta>() == true -> stringResource(R.string.topbar_rota_conta)
    destination?.hasRoute<Notificacoes>() == true -> stringResource(R.string.topbar_rota_notificacoes)
    destination?.hasRoute<PerfilProfessor>() == true -> stringResource(R.string.topbar_perfil)
    destination?.hasRoute<Payment>() == true -> stringResource(R.string.topbar_rota_torne_super)
    else -> stringResource(R.string.topbar_escola_generico)
}

@Composable
private fun AlunosTituloComContadores(alunosActions: com.ap.pautaa.main.ui.alunos.AlunosTopBarActions) {
    var menuAberto by remember { mutableStateOf(false) }
    val defTxt = if (alunosActions.deficientes > 0) " · " + stringResource(R.string.topbar_alunos_deficientes, alunosActions.deficientes) else ""
    val orfTxt = if (alunosActions.orfaos > 0) " · " + stringResource(R.string.topbar_alunos_orfaos, alunosActions.orfaos) else ""
    val tituloCompleto = "${alunosActions.titulo ?: stringResource(R.string.topbar_rota_alunos)} ${alunosActions.total}$defTxt$orfTxt"

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable { menuAberto = true }
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = tituloCompleto,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = menuAberto,
            onDismissRequest = { menuAberto = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.topbar_dropdown_todos_alunos, alunosActions.total)) },
                leadingIcon = if (alunosActions.filtroLista == com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null,
                onClick = {
                    menuAberto = false
                    alunosActions.onFiltroListaChange(com.ap.pautaa.main.ui.alunos.FiltroListaAlunos.TODOS)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.topbar_dropdown_deficientes, alunosActions.deficientes)) },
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
                text = { Text(stringResource(R.string.topbar_dropdown_orfaos, alunosActions.orfaos)) },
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
private fun NotasSyncIconButton(
    status: NotasSyncStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val infiniteTransition = rememberInfiniteTransition(label = "syncRotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.8f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        finishedListener = { isPressed = false },
        label = "clickScale"
    )

    val contentDescription = when (status) {
        NotasSyncStatus.OK -> stringResource(R.string.notas_sync_status_ok)
        NotasSyncStatus.PENDENTE -> stringResource(R.string.notas_sync_status_pendente)
        NotasSyncStatus.ERRO -> stringResource(R.string.notas_sync_status_erro)
        NotasSyncStatus.SINCRONIZANDO -> stringResource(R.string.notas_sync_status_sincronizando)
    }

    val statusColor = when (status) {
        NotasSyncStatus.OK -> Color(0xFF4CAF50)
        NotasSyncStatus.PENDENTE -> Color(0xFFFF9800)
        NotasSyncStatus.ERRO -> MaterialTheme.colorScheme.error
        NotasSyncStatus.SINCRONIZANDO -> MaterialTheme.colorScheme.primary
    }

    val toastMsgOk = stringResource(R.string.notas_sync_msg_ok)
    val toastMsgPendente = stringResource(R.string.notas_sync_msg_pendente)
    val toastMsgErro = stringResource(R.string.notas_sync_msg_erro)
    val toastMsgSincronizando = stringResource(R.string.notas_sync_msg_sincronizando)

    IconButton(
        onClick = {
            isPressed = true
            onClick()
            val msg = when (status) {
                NotasSyncStatus.OK -> toastMsgOk
                NotasSyncStatus.PENDENTE -> toastMsgPendente
                NotasSyncStatus.ERRO -> toastMsgErro
                NotasSyncStatus.SINCRONIZANDO -> toastMsgSincronizando
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        },
        modifier = modifier.graphicsLayer(scaleX = scale, scaleY = scale)
    ) {
        Box(
            modifier = Modifier.size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Sync,
                contentDescription = contentDescription,
                tint = statusColor,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        rotationZ = if (status == NotasSyncStatus.SINCRONIZANDO) rotation else 0f
                    )
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(13.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    when (status) {
                        NotasSyncStatus.OK -> {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "OK",
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        NotasSyncStatus.PENDENTE -> {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = "Relógio",
                                tint = Color(0xFFFF9800),
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        NotasSyncStatus.ERRO -> {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Erro",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        NotasSyncStatus.SINCRONIZANDO -> {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = "A sincronizar",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
            }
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
        Spacer(Modifier.width(8.dp))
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
                        stringResource(R.string.topbar_placeholder_pesquisar_aluno),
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
            Icon(Icons.Outlined.Close, contentDescription = null, tint = cor, modifier = Modifier.size(16.dp))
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
                Spacer(Modifier.width(12.dp))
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