package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno

@Composable
fun DeficienciaContent(
    alunos: List<Aluno>,
    onExportPdf: () -> Unit
) {
    val porTipo = remember(alunos) { alunos.groupBy { it.tipoDeficiencia.ifEmpty { "Não especificado" } } }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            MiniStatCard(
                modifier = Modifier.fillMaxWidth(),
                label = "TOTAL COM NECESSIDADES ESPECIAIS",
                value = alunos.size.toString(),
                color = MaterialTheme.colorScheme.secondary,
                container = MaterialTheme.colorScheme.secondaryContainer
            )
        }

        if (alunos.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyIconState(Icons.Default.AccessibilityNew, "Nenhum aluno com deficiência registado")
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                porTipo.forEach { (tipo, lista) ->
                    item { SectionLabel("$tipo (${lista.size})", MaterialTheme.colorScheme.secondary) }
                    items(lista, key = { it.id }) { aluno -> DeficienciaRow(aluno) }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            ExtendedFloatingActionButton(
                onClick = onExportPdf,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor   = MaterialTheme.colorScheme.onSecondary,
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                text = { Text("Baixar relatório completo") }
            )
        }
    }
}

@Composable
fun DeficienciaRow(aluno: Aluno) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${aluno.numero}.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Text(aluno.nome, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${aluno.idade} anos · ${if (aluno.genero == "H") "Masculino" else "Feminino"}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
