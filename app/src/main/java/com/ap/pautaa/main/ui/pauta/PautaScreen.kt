package com.ap.pautaa.main.ui.pauta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowUpward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * As 12 pautas reais geradas pelo módulo `pauta` (ver Pautas.kt /
 * BilhetinhoPdfGenerator.kt): os 9 estilos de bilhetinho + Frequência +
 * Exames + Boletim. Cor de capa e nome vêm dos próprios estilos/geradores,
 * não são placeholders.
 */
data class PautaItem(
    val id: String,
    val nome: String,
    val descricao: String,
    val corCapa: Color,
    val corCapaSecundaria: Color
)

private val pautas = listOf(
    PautaItem("estilo1", "Clipboard Verde-Água", "Bilhetinho de resultados", Color(0xFF5FA88E), Color(0xFFF5B9D2)),
    PautaItem("estilo2", "Clipboard Cinza", "Bilhetinho de aprovados", Color(0xFF787878), Color(0xFFE6E6E6)),
    PautaItem("estilo3", "Nota com Fita Adesiva", "Bilhetinho de reprovados", Color(0xFFB4784F), Color(0xFFFCF8F2)),
    PautaItem("estilo4", "Clipboard Azul", "Bilhetinho de exame", Color(0xFF648CB4), Color(0xFFFFB6C1)),
    PautaItem("estilo5", "Etiqueta", "Notas parciais", Color(0xFF505050), Color(0xFFFFFFFF)),
    PautaItem("estilo6", "Clipboard Bege/Rosa", "Bilhetinho de frequência", Color(0xFFD2AFA5), Color(0xFFF5EEEB)),
    PautaItem("estilo7", "Clipboard Roxo", "Final de ano", Color(0xFF7A5FA0), Color(0xFFEFE6F7)),
    PautaItem("estilo8", "Clipboard Laranja", "Bilhetinho de média", Color(0xFFE08A3C), Color(0xFFFFF1E0)),
    PautaItem("estilo9", "Clipboard Escuro", "Personalizado", Color(0xFF2B2B2E), Color(0xFF6B6B70)),
    PautaItem("frequencia", "Pauta de Frequência", "Presenças por trimestre", Color(0xFF3D7A5C), Color(0xFFE3F0E9)),
    PautaItem("exames", "Pauta de Exames", "Notas de exame final", Color(0xFF8F4A4F), Color(0xFFFFDADA)),
    PautaItem("boletim", "Boletim", "Resumo geral da turma", Color(0xFF4A6FA5), Color(0xFFDCE6F5))
)

private enum class ModoExibicao { GRADE, LISTA }

@Composable
fun PautaScreen(turmaId: String, onAbrirDisciplina: (String, String) -> Unit) {
    var modo by remember { mutableStateOf(ModoExibicao.GRADE) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Nome", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Icon(
                    Icons.AutoMirrored.Filled.ArrowUpward,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 6.dp).size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = modo == ModoExibicao.LISTA,
                    onClick = { modo = ModoExibicao.LISTA },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) { Icon(Icons.Default.ViewList, contentDescription = "Lista", modifier = Modifier.size(18.dp)) }
                SegmentedButton(
                    selected = modo == ModoExibicao.GRADE,
                    onClick = { modo = ModoExibicao.GRADE },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) { Icon(Icons.Default.GridView, contentDescription = "Grade", modifier = Modifier.size(18.dp)) }
            }
        }

        if (modo == ModoExibicao.GRADE) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(pautas, key = { it.id }) { pauta ->
                    PautaCardGrade(pauta) { onAbrirDisciplina(pauta.id, pauta.nome) }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                lazyColumnItems(pautas, key = { it.id }) { pauta ->
                    PautaCardLista(pauta) { onAbrirDisciplina(pauta.id, pauta.nome) }
                }
            }
        }
    }
}

@Composable
private fun PautaCardGrade(pauta: PautaItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    pauta.nome,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { /* menu do arquivo: renomear, partilhar, remover */ }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Mais opções", modifier = Modifier.size(18.dp))
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .aspectRatio(1.5f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pauta.corCapa)
            ) {
                Text(
                    pauta.nome.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = pauta.corCapaSecundaria,
                    maxLines = 3,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp)
                )
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PautaCardLista(pauta: PautaItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(pauta.corCapa),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = pauta.corCapaSecundaria, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(pauta.nome, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pauta.descricao, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { /* menu do arquivo: renomear, partilhar, remover */ }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
        }
    }
}
