package com.ap.pautaa.main.ui.disciplinas

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

data class DisciplinaOnlineItem(
    val id: Long,
    val firestoreId: String,
    val nome: String,
    val professor: String,
    val cargaHoraria: String,
    val detalhes: String,
    val descricaoFormatada: String
)

@Composable
fun DisciplinasSalaOnlineScreen(
    salaId: String,
    onAbrirDisciplina: (id: String, nome: String, firestoreId: String) -> Unit
) {
    val context = LocalContext.current
    val disciplinasOnline = remember { mutableStateListOf<DisciplinaOnlineItem>() }
    var carregando by remember { mutableStateOf(true) }

    DisposableEffect(salaId) {
        val db = FirebaseFirestore.getInstance()
        val registration = db.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .addSnapshotListener { snapshot, error ->
                carregando = false
                if (error != null) {
                    Toast.makeText(context, "Erro ao carregar disciplinas online", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    disciplinasOnline.clear()
                    snapshot.documents.forEachIndexed { index, doc ->
                        val nome = doc.getString("nome") ?: ""
                        val prof = doc.getString("professor") ?: ""
                        val carga = doc.getString("cargaHoraria") ?: ""
                        val desc = doc.getString("descricao") ?: ""

                        disciplinasOnline.add(
                            DisciplinaOnlineItem(
                                id = index.toLong() + 1,
                                firestoreId = doc.id,
                                nome = nome,
                                professor = prof,
                                cargaHoraria = carga,
                                detalhes = desc,
                                descricaoFormatada = prof.ifBlank { "Pauta e notas" }
                            )
                        )
                    }
                }
            }
        onDispose { registration.remove() }
    }

    var sheetAberto by remember { mutableStateOf(false) }
    var disciplinaParaEditar by remember { mutableStateOf<DisciplinaOnlineItem?>(null) }
    var disciplinaParaApagar by remember { mutableStateOf<DisciplinaOnlineItem?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (carregando) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else if (disciplinasOnline.isEmpty()) {
            EmptyStateOnline(modifier = Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = disciplinasOnline,
                    key = { it.firestoreId }
                ) { disciplina ->
                    CardDisciplinaOnline(
                        disciplina = disciplina,
                        onClick = {
                            onAbrirDisciplina(
                                disciplina.id.toString(),
                                disciplina.nome,
                                disciplina.firestoreId
                            )
                        },
                        onEditar = { disciplinaParaEditar = disciplina },
                        onApagar = { disciplinaParaApagar = disciplina }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { sheetAberto = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Adicionar disciplina")
        }
    }

    if (sheetAberto) {
        DisciplinaFormSheet(
            titulo = "Adicionar disciplina online",
            textoBotao = "Adicionar",
            onDismiss = { sheetAberto = false },
            onConfirmar = { nova ->
                sheetAberto = false
                val data = hashMapOf(
                    "nome" to nova.nome,
                    "professor" to nova.professor,
                    "cargaHoraria" to nova.cargaHoraria,
                    "descricao" to nova.detalhes,
                    "criadorId" to FirebaseAuth.getInstance().currentUser?.uid,
                    "criadoEm" to System.currentTimeMillis()
                )
                FirebaseFirestore.getInstance()
                    .collection("salas")
                    .document(salaId)
                    .collection("disciplinas")
                    .add(data)
            }
        )
    }

    disciplinaParaEditar?.let { item ->
        DisciplinaFormSheet(
            titulo = "Editar disciplina",
            textoBotao = "Salvar alterações",
            dadosIniciais = NovaDisciplina(
                nome = item.nome,
                professor = item.professor,
                cargaHoraria = item.cargaHoraria,
                detalhes = item.detalhes
            ),
            onDismiss = { disciplinaParaEditar = null },
            onConfirmar = { editada ->
                disciplinaParaEditar = null
                val updates = hashMapOf<String, Any>(
                    "nome" to editada.nome,
                    "professor" to editada.professor,
                    "cargaHoraria" to editada.cargaHoraria,
                    "descricao" to editada.detalhes
                )
                FirebaseFirestore.getInstance()
                    .collection("salas")
                    .document(salaId)
                    .collection("disciplinas")
                    .document(item.firestoreId)
                    .update(updates)
            }
        )
    }

    disciplinaParaApagar?.let { item ->
        AlertDialog(
            onDismissRequest = { disciplinaParaApagar = null },
            title = { Text("Apagar disciplina") },
            text = { Text("Tem certeza que deseja apagar \"${item.nome}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        disciplinaParaApagar = null
                        FirebaseFirestore.getInstance()
                            .collection("salas")
                            .document(salaId)
                            .collection("disciplinas")
                            .document(item.firestoreId)
                            .delete()
                    }
                ) {
                    Text("Apagar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { disciplinaParaApagar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun EmptyStateOnline(modifier: Modifier = Modifier) {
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
            text = "Nenhuma disciplina nesta sala",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Toque no botão '+' para adicionar uma disciplina online.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private val CorInicial = Color(0xFFF7B955)
private val LarguraCorte = 18.dp
private val AlturaIcone = 78.dp
private val LarguraIcone = 64.dp

/** Mesmo contorno desenhado no Canvas abaixo — usado só para recortar a
 *  sombra externa (.shadow) no formato exato do cartão dobrado. */
private val FormatoCartaoDobrado = GenericShape { size, _ ->
    val corte = with(androidx.compose.ui.unit.Density(1f)) { LarguraCorte.toPx() }
    val raio = size.height * 0.16f

    moveTo(raio, 0f)
    lineTo(size.width - corte, 0f)
    lineTo(size.width, corte)
    lineTo(size.width, size.height - raio)
    quadraticTo(size.width, size.height, size.width - raio, size.height)
    lineTo(raio, size.height)
    quadraticTo(0f, size.height, 0f, size.height - raio)
    lineTo(0f, raio)
    quadraticTo(0f, 0f, raio, 0f)
    close()
}

private val AmberClaro = Color(0xFF8B4A16)
private val AmberMedio = Color(0xFF6B3A0F)
private val AmberEscuro = Color(0xFF4E2A0A)
private val DobraEscuro = Color(0xFF3A1F07)

/** Ícone "cartão dobrado" da disciplina, desenhado à mão com Canvas —
 *  corpo em gradiente âmbar diagonal (claro no canto superior esquerdo,
 *  escuro no canto inferior direito), dobra em gradiente marrom escuro
 *  no canto superior direito, e um brilho (sheen) sutil por cima para dar
 *  a sensação de logotipo Material com profundidade 2D. Sem sombra
 *  interna sob a dobra. */
@Composable
private fun IconeDisciplina(inicial: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val corte = LarguraCorte.toPx()
            val raio = h * 0.16f

            val corpo = Path().apply {
                moveTo(raio, 0f)
                lineTo(w - corte, 0f)
                lineTo(w, corte)
                lineTo(w, h - raio)
                quadraticBezierTo(w, h, w - raio, h)
                lineTo(raio, h)
                quadraticBezierTo(0f, h, 0f, h - raio)
                lineTo(0f, raio)
                quadraticBezierTo(0f, 0f, raio, 0f)
                close()
            }

            val dobra = Path().apply {
                moveTo(w - corte, 0f)
                lineTo(w, corte)
                lineTo(w - corte, corte)
                close()
            }

            drawPath(
                path = corpo,
                brush = Brush.linearGradient(
                    colors = listOf(AmberClaro, AmberMedio, AmberEscuro),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            drawPath(
                path = dobra,
                brush = Brush.linearGradient(
                    colors = listOf(AmberEscuro, DobraEscuro),
                    start = Offset(w - corte, 0f),
                    end = Offset(w, corte)
                )
            )

            drawPath(
                path = corpo,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.35f
                )
            )
        }

        Text(
            text = inicial,
            style = MaterialTheme.typography.headlineSmall.copy(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.3f),
                    offset = Offset(0f, 2f),
                    blurRadius = 2f
                )
            ),
            fontWeight = FontWeight.Bold,
            color = CorInicial
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardDisciplinaOnline(
    disciplina: DisciplinaOnlineItem,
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
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 10.dp, start = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconeDisciplina(
                    inicial = disciplina.nome.trim().take(1).uppercase(),
                    modifier = Modifier
                        .size(width = LarguraIcone, height = AlturaIcone)
                        .offset(y = 5.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = FormatoCartaoDobrado,
                            clip = false
                        )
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
                text = { Text("Editar") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null)
                },
                onClick = {
                    menuExpandido = false
                    onEditar()
                }
            )
            DropdownMenuItem(
                text = { Text("Apagar", color = MaterialTheme.colorScheme.error) },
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
private fun DisciplinaFormSheet(
    titulo: String,
    textoBotao: String,
    dadosIniciais: NovaDisciplina? = null,
    onDismiss: () -> Unit,
    onConfirmar: (NovaDisciplina) -> Unit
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
                // Barra superior — seta de voltar + título + ação principal,
                // no mesmo espírito do formulário de aluno.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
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
                                NovaDisciplina(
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
                        label = { Text("Nome da disciplina *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )

                    OutlinedTextField(
                        value = professor,
                        onValueChange = { professor = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Professor") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )

                    OutlinedTextField(
                        value = cargaHoraria,
                        onValueChange = { cargaHoraria = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Carga horária") },
                        placeholder = { Text("Ex.: 4 horas/semana") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )

                    OutlinedTextField(
                        value = detalhes,
                        onValueChange = { detalhes = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Detalhes") },
                        minLines = 3
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}