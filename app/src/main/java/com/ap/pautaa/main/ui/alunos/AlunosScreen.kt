package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class AlunoItem(val id: String, val nome: String, val numero: Int)

private val alunosPlaceholder = listOf(
    AlunoItem("1", "Abacar", 1),
    AlunoItem("2", "ABACAR", 2),
    AlunoItem("3", "Abdul", 3),
    AlunoItem("4", "Abdul", 4),
    AlunoItem("5", "Abel", 5),
    AlunoItem("6", "Adely", 6),
    AlunoItem("7", "Admiro", 7),
    AlunoItem("8", "Adélio", 8),
    AlunoItem("9", "Alexandre", 9)
)

@Composable
fun AlunosScreen(turmaId: String? = null) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) alunosPlaceholder
        else alunosPlaceholder.filter { it.nome.contains(query, ignoreCase = true) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                SearchPill(query = query, onQueryChange = { query = it })
                Spacer(Modifier.height(16.dp))
                ListToolbar()
                Spacer(Modifier.height(14.dp))
                CurrentUserCard()
                Spacer(Modifier.height(20.dp))
                Text("A", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
                Spacer(Modifier.height(6.dp))
            }

            items(filtered, key = { it.id }) { aluno ->
                StudentRow(aluno)
            }
        }

        FloatingActionButton(
            onClick = { },
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Icon(Icons.Default.Person, contentDescription = "Adicionar aluno")
        }
    }
}

@Composable
private fun SearchPill(query: String, onQueryChange: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, contentDescription = "Pesquisar", modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(14.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Pesquisar alunos", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    inner()
                }
            )
        }
    }
}

@Composable
private fun ListToolbar() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(27.dp))
        Spacer(Modifier.width(12.dp))
        Text("Todos os alunos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        IconButton(onClick = { }) { Icon(Icons.Default.Label, contentDescription = "Etiquetas") }
        IconButton(onClick = { }) { Icon(Icons.Default.FilterList, contentDescription = "Filtrar") }
    }
}

@Composable
private fun CurrentUserCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(letter = "A", tint = MaterialTheme.colorScheme.primaryContainer)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Suas informações", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Alexandre Francisco", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { }) { Icon(Icons.Default.Share, contentDescription = "Partilhar") }
        }
    }
}

@Composable
private fun StudentRow(aluno: AlunoItem) {
    Card(
        modifier = Modifier.fillMaxWidth().height(88.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            // Grupo de três bonequinhos à esquerda, como solicitado.
            Icon(Icons.Default.Group, contentDescription = "Aluno", modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(aluno.nome, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Nº ${aluno.numero}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${aluno.nome}")
            }
        }
    }
}

@Composable
private fun Avatar(letter: String, tint: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier.size(58.dp).clip(CircleShape).background(tint),
        contentAlignment = Alignment.Center
    ) {
        Text(letter, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
    }
}
