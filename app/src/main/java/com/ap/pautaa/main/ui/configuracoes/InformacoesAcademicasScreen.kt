package com.ap.pautaa.main.ui.configuracoes

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.main.ui.perfil.InstituicaoLogoManager
import com.ap.pautaa.main.ui.perfil.LogoInstituicaoImage
import com.ap.pautaa.main.ui.perfil.LogoUniversidadeImage
import com.ap.pautaa.main.ui.perfil.PerfilInteracaoViewModel
import com.ap.pautaa.main.ui.perfil.UniversidadeLogoManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

private data class LicenciaturaCursoItem(
    val id: String = "",
    val instituicao: String = "",
    val curso: String = "",
    val nota: String = "",
    val ano: String = "",
    val isPrincipal: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InformacoesAcademicasScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    val perfilInteracaoViewModel: PerfilInteracaoViewModel = viewModel()

    val prefs = remember(currentUserId) {
        context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
    }

    // 1. Formação de Professores
    var instituicaoFormacao by remember { mutableStateOf("") }
    var anoFormacao by remember { mutableStateOf("") }
    var nivelFormacao by remember { mutableStateOf("") }
    var especialidadeFormacao by remember { mutableStateOf("") }
    var dialogoFormacaoProfAberto by remember { mutableStateOf(false) }
    var formacaoInstTemp by remember { mutableStateOf("") }
    var formacaoAnoTemp by remember { mutableStateOf("") }
    var formacaoEspTemp by remember { mutableStateOf("") }
    var salvandoFormacaoProf by remember { mutableStateOf(false) }

    // 2. Licenciatura (lista de cursos com caneta por curso + '+' para adicionar)
    var licenciaturaCertId by remember(currentUserId) {
        mutableStateOf(prefs.getString("licenciatura_cert_id", "").orEmpty())
    }
    var cursosLicenciatura by remember { mutableStateOf<List<LicenciaturaCursoItem>>(emptyList()) }
    var dialogoLicenciaturaAberto by remember { mutableStateOf(false) }
    var cursoEmEdicao by remember { mutableStateOf<LicenciaturaCursoItem?>(null) }
    var licInstTemp by remember { mutableStateOf("") }
    var licCursoTemp by remember { mutableStateOf("") }
    var licNotaTemp by remember { mutableStateOf("") }
    var licAnoTemp by remember { mutableStateOf("") }
    var salvandoLicenciatura by remember { mutableStateOf(false) }

    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    fun sincronizarCachePrincipal(item: LicenciaturaCursoItem) {
        licenciaturaCertId = item.id
        prefs.edit()
            .putString("licenciatura_cert_id", item.id)
            .putString("licenciatura_instituicao", item.instituicao)
            .putString("licenciatura_curso", item.curso)
            .putString("licenciatura_nota", item.nota)
            .putString("licenciatura_ano", item.ano)
            .apply()
    }

    fun recarregarCursosLicenciatura() {
        if (currentUserId == null) return
        FirebaseDatabase.getInstance().getReference("userCertificados").child(currentUserId)
            .get().addOnSuccessListener { snapshot ->
                val lista = snapshot.children.mapNotNull { child ->
                    val id = child.key.orEmpty()
                    val inst = child.child("instituicao").value as? String ?: ""
                    val curso = child.child("curso").value as? String ?: ""
                    val nota = child.child("nota").value as? String ?: ""
                    val ano = child.child("ano").value as? String ?: ""
                    if (id.isBlank() || (inst.isBlank() && curso.isBlank())) {
                        null
                    } else {
                        LicenciaturaCursoItem(
                            id = id,
                            instituicao = inst,
                            curso = curso,
                            nota = nota,
                            ano = ano,
                            isPrincipal = id == licenciaturaCertId
                        )
                    }
                }.sortedByDescending { it.ano.toIntOrNull() ?: 0 }

                if (lista.isNotEmpty() && licenciaturaCertId.isBlank()) {
                    val primeiro = lista.first().copy(isPrincipal = true)
                    sincronizarCachePrincipal(primeiro)
                    cursosLicenciatura = lista.mapIndexed { idx, item ->
                        item.copy(isPrincipal = idx == 0)
                    }
                } else {
                    cursosLicenciatura = lista
                }
            }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId != null) {
            FirebaseDatabase.getInstance().getReference("userPerfilData").child(currentUserId)
                .get().addOnSuccessListener { s ->
                    instituicaoFormacao = s.child("especialidade").value as? String ?: ""
                    anoFormacao = s.child("formacaoAno").value as? String ?: ""
                    nivelFormacao = s.child("formacaoNivel").value as? String ?: ""
                    especialidadeFormacao = s.child("formacaoEspecialidade").value as? String ?: ""
                }

            recarregarCursosLicenciatura()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // CARD 1: Formação de Professores
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Formação de Professores",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        formacaoInstTemp = instituicaoFormacao
                        formacaoAnoTemp = anoFormacao
                        formacaoEspTemp = especialidadeFormacao
                        dialogoFormacaoProfAberto = true
                    }
                ) {
                    Icon(
                        imageVector = if (instituicaoFormacao.isBlank()) Icons.Filled.Add else Icons.Filled.Edit,
                        contentDescription = "Editar formação de professores",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (instituicaoFormacao.isBlank() && especialidadeFormacao.isBlank() && anoFormacao.isBlank()) {
                Text(
                    text = "Nenhuma formação registada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LogoInstituicaoImage(instituicaoNome = instituicaoFormacao, tamanho = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = instituicaoFormacao.ifBlank { "Instituição não definida" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        val detalhes = listOf(especialidadeFormacao, anoFormacao)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        if (detalhes.isNotBlank()) {
                            Text(
                                text = detalhes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // CARD 2: Licenciatura (lista de cursos com caneta em cada curso + '+' para adicionar)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Licenciatura",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        cursoEmEdicao = null
                        licInstTemp = ""
                        licCursoTemp = ""
                        licNotaTemp = ""
                        licAnoTemp = ""
                        dialogoLicenciaturaAberto = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Adicionar curso de licenciatura",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (cursosLicenciatura.isEmpty()) {
                Text(
                    text = "Nenhuma licenciatura registada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                cursosLicenciatura.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LogoUniversidadeImage(
                            nomeOuCurso = item.instituicao.ifBlank { item.curso },
                            tamanho = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.curso.ifBlank { "Curso não definido" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            val detalhes = listOf(
                                item.instituicao,
                                item.ano,
                                if (item.nota.isNotBlank()) "Nota: ${item.nota}" else ""
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                            if (detalhes.isNotBlank()) {
                                Text(
                                    text = detalhes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                cursoEmEdicao = item
                                licInstTemp = item.instituicao
                                licCursoTemp = item.curso
                                licNotaTemp = item.nota
                                licAnoTemp = item.ano
                                dialogoLicenciaturaAberto = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar ${item.curso}",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Diálogo 1: Formação de Professores
    if (dialogoFormacaoProfAberto) {
        val opcoesFormacao = listOf("10+1", "12+3", "12+1", "10+3")
        AlertDialog(
            onDismissRequest = { if (!salvandoFormacaoProf) dialogoFormacaoProfAberto = false },
            title = { Text("Formação de Professores") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LogoInstituicaoImage(instituicaoNome = formacaoInstTemp, tamanho = 36.dp)
                        OutlinedTextField(
                            value = formacaoInstTemp,
                            onValueChange = { formacaoInstTemp = it },
                            label = { Text(stringResource(R.string.perfil_instituicao_formacao)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val sugestoesFormacao = remember(formacaoInstTemp) {
                        if (formacaoInstTemp.isBlank()) emptyList()
                        else InstituicaoLogoManager.TODAS_INSTITUICOES.filter { inst ->
                            inst.nome.contains(formacaoInstTemp, ignoreCase = true)
                        }.take(3)
                    }

                    if (sugestoesFormacao.isNotEmpty() && !sugestoesFormacao.any { it.nome.equals(formacaoInstTemp, ignoreCase = true) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(4.dp)) {
                                sugestoesFormacao.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { formacaoInstTemp = item.nome }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LogoInstituicaoImage(instituicaoNome = item.nome, tamanho = 24.dp)
                                        Text(item.nome, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = formacaoAnoTemp,
                        onValueChange = { formacaoAnoTemp = it.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.perfil_ano_conclusao)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        opcoesFormacao.forEach { opt ->
                            FilterChip(
                                selected = formacaoEspTemp == opt,
                                onClick = { formacaoEspTemp = opt },
                                label = { Text(opt, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = formacaoEspTemp,
                        onValueChange = { formacaoEspTemp = it },
                        label = { Text("Formação (ex: 10+1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !salvandoFormacaoProf,
                    onClick = {
                        if (currentUserId == null) {
                            Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        salvandoFormacaoProf = true
                        val instTrim = formacaoInstTemp.trim()
                        val anoTrim = formacaoAnoTemp.trim()
                        val espTrim = formacaoEspTemp.trim()
                        FirebaseDatabase.getInstance().getReference("userPerfilData").child(currentUserId)
                            .updateChildren(
                                mapOf<String, Any>(
                                    "formacaoAno" to anoTrim,
                                    "formacaoNivel" to nivelFormacao.trim(),
                                    "formacaoEspecialidade" to espTrim
                                )
                            )
                            .addOnSuccessListener {
                                perfilInteracaoViewModel.salvarEspecialidade(
                                    userId = currentUserId,
                                    especialidade = instTrim,
                                    privado = false
                                ) { ok ->
                                    salvandoFormacaoProf = false
                                    if (ok) {
                                        instituicaoFormacao = instTrim
                                        anoFormacao = anoTrim
                                        especialidadeFormacao = espTrim
                                        dialogoFormacaoProfAberto = false
                                    }
                                    Toast.makeText(context, if (ok) sucesso else erroAoGuardar, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .addOnFailureListener {
                                salvandoFormacaoProf = false
                                Toast.makeText(context, erroAoGuardar, Toast.LENGTH_SHORT).show()
                            }
                    }
                ) {
                    Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !salvandoFormacaoProf,
                    onClick = { dialogoFormacaoProfAberto = false }
                ) {
                    Text(stringResource(R.string.acao_cancelar))
                }
            }
        )
    }

    // Diálogo 2: Adicionar / Editar Curso de Licenciatura
    if (dialogoLicenciaturaAberto) {
        AlertDialog(
            onDismissRequest = { if (!salvandoLicenciatura) dialogoLicenciaturaAberto = false },
            title = { Text(if (cursoEmEdicao == null) "Adicionar licenciatura" else "Editar licenciatura") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LogoUniversidadeImage(nomeOuCurso = licInstTemp, tamanho = 36.dp)
                        OutlinedTextField(
                            value = licInstTemp,
                            onValueChange = { licInstTemp = it },
                            label = { Text("Universidade ou Instituto") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val sugestoesLic = remember(licInstTemp) {
                        if (licInstTemp.isBlank()) emptyList()
                        else UniversidadeLogoManager.TODAS_UNIVERSIDADES.filter { univ ->
                            univ.nome.contains(licInstTemp, ignoreCase = true) || univ.id.contains(licInstTemp, ignoreCase = true)
                        }.take(3)
                    }

                    if (sugestoesLic.isNotEmpty() && !sugestoesLic.any { it.nome.equals(licInstTemp, ignoreCase = true) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(4.dp)) {
                                sugestoesLic.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { licInstTemp = item.nome }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LogoUniversidadeImage(nomeOuCurso = item.nome, tamanho = 24.dp)
                                        Text(item.nome, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = licCursoTemp,
                        onValueChange = { licCursoTemp = it },
                        label = { Text(stringResource(R.string.campo_curso)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = licNotaTemp,
                        onValueChange = { licNotaTemp = it },
                        label = { Text(stringResource(R.string.campo_nota)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = licAnoTemp,
                        onValueChange = { licAnoTemp = it.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.campo_ano)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !salvandoLicenciatura,
                    onClick = {
                        if (currentUserId == null) {
                            Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        val instTrim = licInstTemp.trim()
                        val cursoTrim = licCursoTemp.trim()
                        val notaTrim = licNotaTemp.trim()
                        val anoTrim = licAnoTemp.trim()

                        if (instTrim.isEmpty() || cursoTrim.isEmpty() || notaTrim.isEmpty() || anoTrim.length != 4) {
                            Toast.makeText(context, "Preencha instituição, curso, nota e ano (4 dígitos)", Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }

                        salvandoLicenciatura = true
                        val certsRef = FirebaseDatabase.getInstance()
                            .getReference("userCertificados")
                            .child(currentUserId)
                        val destino = cursoEmEdicao?.let { certsRef.child(it.id) } ?: certsRef.push()
                        val dados = mapOf(
                            "curso" to cursoTrim,
                            "instituicao" to instTrim,
                            "nota" to notaTrim,
                            "ano" to anoTrim,
                            "privado" to false,
                            "timestamp" to System.currentTimeMillis()
                        )
                        destino.setValue(dados)
                            .addOnSuccessListener {
                                val chaveSalva = destino.key.orEmpty()
                                val itemSalvo = LicenciaturaCursoItem(
                                    id = chaveSalva,
                                    instituicao = instTrim,
                                    curso = cursoTrim,
                                    nota = notaTrim,
                                    ano = anoTrim,
                                    isPrincipal = cursoEmEdicao?.isPrincipal == true || licenciaturaCertId.isBlank()
                                )
                                if (itemSalvo.isPrincipal && chaveSalva.isNotBlank()) {
                                    sincronizarCachePrincipal(itemSalvo)
                                }
                                salvandoLicenciatura = false
                                dialogoLicenciaturaAberto = false
                                recarregarCursosLicenciatura()
                                Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                salvandoLicenciatura = false
                                Toast.makeText(context, e.message ?: erroAoGuardar, Toast.LENGTH_SHORT).show()
                            }
                    }
                ) {
                    Text(stringResource(R.string.guardar), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !salvandoLicenciatura,
                    onClick = { dialogoLicenciaturaAberto = false }
                ) {
                    Text(stringResource(R.string.acao_cancelar))
                }
            }
        )
    }
}