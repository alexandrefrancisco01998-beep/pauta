package com.ap.pautaa.main.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppTopBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
    escolaNome: String = "E.P.Q-Laranjeiras",
    onMenuEscola: () -> Unit = {},
    buscaAlunoTexto: String = "",
    onBuscaAlunoChange: (String) -> Unit = {},
    notasActions: NotasTopBarActions = NotasTopBarActions(),
    pautaActions: com.ap.pautaa.main.ui.pauta.PautaTopBarActions = com.ap.pautaa.main.ui.pauta.PautaTopBarActions(),
    perfilPrecisaLogin: Boolean = false,
    perfilModoCadastro: Boolean = false,
    perfilNome: String = "",
    perfilFotoUrl: String = "",
    perfilRolado: Boolean = false,
    perfilCorTema: androidx.compose.ui.graphics.Color = com.ap.pautaa.main.ui.perfil.CoresTemaPerfil.first(),
    onPerfilCorTemaChange: (androidx.compose.ui.graphics.Color) -> Unit = {},
    onAbrirConfiguracoes: () -> Unit = {}
) {
    val isHome = currentDestination?.hasRoute<Home>() == true
    val isAlunos = currentDestination?.hasRoute<Alunos>() == true ||
        currentDestination?.hasRoute<AlunosDaTurma>() == true
    val isNotas = currentDestination?.hasRoute<Notas>() == true
    val isPerfil = currentDestination?.hasRoute<Perfil>() == true
    val isPauta = currentDestination?.hasRoute<Pauta>() == true
    val isRoot = isHome ||
        currentDestination?.hasRoute<Turmas>() == true ||
        currentDestination?.hasRoute<Mapas>() == true ||
        currentDestination?.hasRoute<Perfil>() == true

    TopAppBar(
        title = {
            if (isPerfil) {
                if (perfilPrecisaLogin) {
                    Text(
                        text = if (perfilModoCadastro) "Criar conta" else "Login",
                        style = MaterialTheme.typography.titleLarge
                    )
                } else {
                    // Enquanto o cabeçalho está visível, mostra só "Perfil".
                    // Ao rolar, a pílula com foto + seletor de cor entra com
                    // animação no mesmo lugar — por isso os dois dividem um
                    // Box, evitando que um empurre o layout do outro.
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.CenterStart) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !perfilRolado,
                            enter = androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.fadeOut()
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
                // O cabeçalho "ESCOLA / Nome" vive na própria TopAppBar,
                // igual ao card de topo da imagem de referência — assim fica
                // sempre visível e no lugar correto, mesmo com a lista de
                // turmas rolando por baixo.
                Column {
                    Text(
                        text = "ESCOLA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = escolaNome,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (isAlunos) {
                // Em Alunos, o título vira um campo de busca real — igual à
                // barra "Pesquisar contatos" do app de Contactos — em vez de
                // um texto estático.
                OutlinedTextField(
                    value = buscaAlunoTexto,
                    onValueChange = onBuscaAlunoChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Pesquisar aluno") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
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
            } else if (isRoot) {
                Text(
                    text = "Escola Primária de Ramique",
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
                // Dentro do editor de pauta em branco, voltar fecha o editor
                // em vez de sair da tela de Pauta.
                IconButton(onClick = pautaActions.onFechar) {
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
                    Icon(Icons.Default.FileDownload, contentDescription = "Baixar PDF")
                }
                IconButton(onClick = pautaActions.onResetar) {
                    Icon(Icons.Default.Close, contentDescription = "Resetar")
                }
            } else if (isPerfil && !perfilPrecisaLogin) {
                IconButton(onClick = onAbrirConfiguracoes) {
                    Icon(Icons.Default.Settings, contentDescription = "Configurações")
                }
            } else if (isHome) {
                IconButton(onClick = onMenuEscola) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                }
            } else if (isNotas && notasActions.ativo) {
                // Ícones próprios de Notas: ligados diretamente ao estado
                // publicado pela NotasScreen (ver NotasTopBarActions).
                IconButton(onClick = notasActions.onToggleModoRapido) {
                    Icon(
                        Icons.Default.Bolt,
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
                    Icon(Icons.Default.FileDownload, contentDescription = "Exportar")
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
            } else if (!isAlunos && !isPauta) {
                IconButton(onClick = { }) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notificações")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        windowInsets = TopAppBarDefaults.windowInsets
    )
}

private fun childTitle(destination: NavDestination?): String = when {
    destination?.hasRoute<Disciplinas>() == true -> "Disciplinas"
    destination?.hasRoute<Pauta>() == true -> "Pauta"
    destination?.hasRoute<Notas>() == true -> "Notas"
    destination?.hasRoute<Horario>() == true -> "Horário"
    destination?.hasRoute<Presenca>() == true -> "Presença"
    destination?.hasRoute<Exames>() == true -> "Exames"
    destination?.hasRoute<MapaTurma>() == true -> "Mapas"
    destination?.hasRoute<AlunosDaTurma>() == true -> "Alunos"
    else -> "Escola Primária de Ramique"
}
