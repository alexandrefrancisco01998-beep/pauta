package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno

@Composable
fun OrfaosContent(
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    onExportPdf: () -> Unit
) {
    val total = orfaosHomens.size + orfaosMulheres.size

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniStatCard(Modifier.weight(1f), "MASCULINO", orfaosHomens.size.toString(), MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
            MiniStatCard(Modifier.weight(1f), "FEMININO", orfaosMulheres.size.toString(), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
            MiniStatCard(Modifier.weight(1f), "TOTAL", total.toString(), MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        }

        if (total == 0) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyIconState(Icons.Default.FamilyRestroom, "Nenhum aluno órfão registado")
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (orfaosHomens.isNotEmpty()) {
                    item { SectionLabel("Masculino (${orfaosHomens.size})", MaterialTheme.colorScheme.secondary) }
                    items(orfaosHomens, key = { "H${it.id}" }) { aluno -> OrfaoRow(aluno) }
                }
                if (orfaosMulheres.isNotEmpty()) {
                    item { SectionLabel("Feminino (${orfaosMulheres.size})", MaterialTheme.colorScheme.error) }
                    items(orfaosMulheres, key = { "M${it.id}" }) { aluno -> OrfaoRow(aluno) }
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
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor   = MaterialTheme.colorScheme.onTertiary,
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                text = { Text("Baixar relatório completo") }
            )
        }
    }
}

@Composable
fun OrfaoRow(aluno: Aluno) {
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
                Text("${aluno.idade} anos", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                Text(
                    aluno.tipoOrfao.ifEmpty { "N/E" },
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontSize = 11.sp
                )
            }
        }
    }
}

