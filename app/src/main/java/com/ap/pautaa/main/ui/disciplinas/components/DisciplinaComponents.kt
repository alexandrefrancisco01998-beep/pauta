package com.ap.pautaa.main.ui.disciplinas.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ap.pautaa.R
import com.ap.pautaa.domain.model.DisciplinaModel

data class FormularioDisciplinaData(
    val nome: String,
    val professor: String,
    val cargaHoraria: String,
    val detalhes: String
)

private val AlturaIcone = 78.dp
private val LarguraIcone = 64.dp
private val CorteDobra = 18.dp

private val FormatoCartaoDobrado = GenericShape { size, _ ->
    val corte = with(androidx.compose.ui.unit.Density(1f)) { CorteDobra.toPx() }
    val raio = size.height * 0.16f

    moveTo(corte, 0f)
    lineTo(size.width - raio, 0f)
    quadraticTo(size.width, 0f, size.width, raio)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    lineTo(0f, corte)
    close()
}

private val FormatoDobra = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(0f, size.height)
    close()
}

@Composable
fun IconeDisciplina(inicial: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(FormatoCartaoDobrado)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = inicial,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(CorteDobra)
                .clip(FormatoDobra)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DisciplinaCard(
    disciplina: DisciplinaModel,
    onClick: () -> Unit,
    onEditar: () -> Unit,
    onApagar: () -> Unit
) {
    var menuExpandido by remember { mutableStateOf(false) }

    Box {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpandido = true }
                ),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 10.dp, start = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconeDisciplina(
                    inicial = disciplina.inicial,
                    modifier = Modifier.size(width = LarguraIcone, height = AlturaIcone)
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = disciplina.nome,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = disciplina.descricaoFormatada,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        DropdownMenu(
            expanded = menuExpandido,
            onDismissRequest = { menuExpandido = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.disciplinas_menu_editar)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = {
                    menuExpandido = false
                    onEditar()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.disciplinas_menu_apagar), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    menuExpandido = false
                    onApagar()
                }
            )
        }
    }
}

@Composable
fun DisciplinaFormSheet(
    titulo: String,
    textoBotao: String,
    dadosIniciais: FormularioDisciplinaData? = null,
    onDismiss: () -> Unit,
    onConfirmar: (FormularioDisciplinaData) -> Unit
) {
    var nome by remember {
        mutableStateOf(TextFieldValue(dadosIniciais?.nome ?: "", TextRange(dadosIniciais?.nome?.length ?: 0)))
    }
    var professor by remember {
        mutableStateOf(TextFieldValue(dadosIniciais?.professor ?: "", TextRange(dadosIniciais?.professor?.length ?: 0)))
    }
    var cargaHoraria by remember {
        mutableStateOf(TextFieldValue(dadosIniciais?.cargaHoraria ?: "", TextRange(dadosIniciais?.cargaHoraria?.length ?: 0)))
    }
    var detalhes by remember {
        mutableStateOf(TextFieldValue(dadosIniciais?.detalhes ?: "", TextRange(dadosIniciais?.detalhes?.length ?: 0)))
    }

    val podeGuardar = nome.text.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.disciplinas_cd_voltar)
                        )
                    }
                    Text(
                        text = titulo,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    Button(
                        enabled = podeGuardar,
                        shape = RoundedCornerShape(50),
                        onClick = {
                            onConfirmar(
                                FormularioDisciplinaData(
                                    nome = nome.text.trim(),
                                    professor = professor.text.trim(),
                                    cargaHoraria = cargaHoraria.text.trim(),
                                    detalhes = detalhes.text.trim()
                                )
                            )
                        }
                    ) { Text(textoBotao) }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    OutlinedTextField(
                        value = nome,
                        onValueChange = { nome = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.disciplinas_label_nome)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )

                    OutlinedTextField(
                        value = professor,
                        onValueChange = { professor = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.disciplinas_label_professor)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )

                    OutlinedTextField(
                        value = cargaHoraria,
                        onValueChange = { cargaHoraria = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.disciplinas_label_carga_horaria)) },
                        placeholder = { Text(stringResource(R.string.disciplinas_placeholder_carga_horaria)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )

                    OutlinedTextField(
                        value = detalhes,
                        onValueChange = { detalhes = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.disciplinas_label_detalhes)) },
                        minLines = 3
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
fun EmptyDisciplinasState(
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.sem_disciplina),
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = titulo,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitulo,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}