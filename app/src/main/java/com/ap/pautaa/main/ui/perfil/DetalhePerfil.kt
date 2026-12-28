package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ap.pautaa.R
import androidx.compose.ui.window.DialogProperties

data class Detalhe(
    val tela: String,
    val imagem: String,
    val titulo: String,
    val subtitulo: String,
    val linhas: List<Pair<String, String>>,
    val sobre: String,
    val partilhar: Boolean = false
)

@Composable
fun Imagem(emoji: String, tamanho: Int = 48) {
    Box(
        Modifier.size(tamanho.dp),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = (tamanho * 0.7f).sp) }
}

@Composable
private fun Bloco(conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = conteudo)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalheTela(d: Detalhe, onFechar: () -> Unit, onEditar: (() -> Unit)?) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onFechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(d.tela) },
                    navigationIcon = {
                        IconButton(onClick = onFechar) { Icon(Icons.Default.ArrowBack, stringResource(R.string.acao_voltar)) }
                    },
                    actions = { if (onEditar != null) TextButton(onClick = onEditar) { Text(stringResource(R.string.acao_editar)) } }
                )
            }
        ) { margens ->
            Column(
                Modifier.padding(margens).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Bloco {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        val univMatch = remember(d.titulo, d.subtitulo) {
                            UniversidadeLogoManager.encontrarUniversidade(d.titulo) ?: UniversidadeLogoManager.encontrarUniversidade(d.subtitulo)
                        }
                        val ifpMatch = remember(d.titulo, d.subtitulo) {
                            InstituicaoLogoManager.encontrarInstituicao(d.titulo) ?: InstituicaoLogoManager.encontrarInstituicao(d.subtitulo)
                        }

                        if (univMatch?.temLogo == true) {
                            LogoUniversidadeImage(univMatch.nome, tamanho = 72.dp)
                        } else if (ifpMatch?.temLogo == true) {
                            LogoInstituicaoImage(ifpMatch.nome, tamanho = 72.dp)
                        } else {
                            Imagem(d.imagem, 72)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(d.subtitulo, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                d.linhas.filter { it.second.isNotBlank() }.forEach { (rotulo, valor) ->
                    Bloco {
                        Text(rotulo, style = MaterialTheme.typography.bodyMedium)
                        Text(valor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Bloco {
                    Text(stringResource(R.string.perfil_detalhes_titulo), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    Text(d.sobre)
                }
                Button(onClick = onFechar, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.acao_voltar)) }
                if (d.partilhar) OutlinedButton(
                    onClick = {
                        val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, d.sobre)
                        context.startActivity(Intent.createChooser(envio, "Partilhar"))
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text(stringResource(R.string.acao_partilhar)) }
            }
        }
    }
}
