package com.ap.pautaa.main.ui.perfil

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.ap.pautaa.perfil.repositorio.ArquivoAvaliacao
import com.ap.pautaa.perfil.repositorio.Certificado
import com.ap.pautaa.perfil.repositorio.ComprovativoServico
import com.ap.pautaa.perfil.repositorio.MudancaEscalao
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData
import com.ap.pautaa.perfil.repositorio.ZipRegisto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.firebase.firestore.FirebaseFirestore

class PerfilInteracaoViewModel : ViewModel() {

    val perfilData = mutableStateOf(PerfilProfessorData())
    val avaliacoes = mutableStateOf<List<ArquivoAvaliacao>>(emptyList())
    val certificados = mutableStateOf<List<Certificado>>(emptyList())
    val ziRegistos = mutableStateOf<List<ZipRegisto>>(emptyList())
    val comprovativosServico = mutableStateOf<List<ComprovativoServico>>(emptyList())
    val trajetoriaEscalao = mutableStateOf<List<MudancaEscalao>>(emptyList())
    val carregando = mutableStateOf(true)

    private val listeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()

    private fun validarDono(userId: String): Boolean =
        FirebaseAuth.getInstance().currentUser?.uid == userId

    fun carregarPerfilData(userId: String) {
        val ref = FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                FirebaseFirestore.getInstance().collection("users").document(userId).get()
                    .addOnSuccessListener { doc ->
                        val provincia = doc.getString("provincia") ?: ""
                        val distrito = doc.getString("distrito") ?: ""
                        val formacaoProf = doc.getString("formacao_professores") ?: ""
                        val licInst = doc.getString("licenciatura_instituicao") ?: ""
                        val licCurso = doc.getString("licenciatura_curso") ?: ""

                        perfilData.value = PerfilProfessorData(
                            ultimaAvaliacaoNota = s.child("ultimaAvaliacaoNota").getValue(String::class.java) ?: "",
                            ultimaAvaliacaoAno = s.child("ultimaAvaliacaoAno").getValue(String::class.java) ?: "",
                            totalCertificados = s.child("totalCertificados").getValue(Int::class.java) ?: 0,
                            nomeZip = s.child("nomeZip").getValue(String::class.java) ?: "",
                            nomeEscola = s.child("nomeEscola").getValue(String::class.java) ?: "",
                            escalaoAtual = s.child("escalaoAtual").getValue(String::class.java) ?: "--",
                            anoInicioServico = s.child("anoInicioServico").getValue(String::class.java) ?: "",
                            anoInicioServicoPrivado = s.child("anoInicioServicoPrivado").getValue(Boolean::class.java) ?: true,
                            especialidade = s.child("especialidade").getValue(String::class.java) ?: "",
                            especialidadePrivada = s.child("especialidadePrivada").getValue(Boolean::class.java) ?: true,
                            provincia = provincia,
                            distrito = distrito,
                            formacaoProfessores = formacaoProf,
                            licenciaturaInstituicao = licInst,
                            licenciaturaCurso = licCurso
                        )
                        carregando.value = false
                    }
                    .addOnFailureListener {
                        perfilData.value = PerfilProfessorData(
                            ultimaAvaliacaoNota = s.child("ultimaAvaliacaoNota").getValue(String::class.java) ?: "",
                            ultimaAvaliacaoAno = s.child("ultimaAvaliacaoAno").getValue(String::class.java) ?: "",
                            totalCertificados = s.child("totalCertificados").getValue(Int::class.java) ?: 0,
                            nomeZip = s.child("nomeZip").getValue(String::class.java) ?: "",
                            nomeEscola = s.child("nomeEscola").getValue(String::class.java) ?: "",
                            escalaoAtual = s.child("escalaoAtual").getValue(String::class.java) ?: "--",
                            anoInicioServico = s.child("anoInicioServico").getValue(String::class.java) ?: "",
                            anoInicioServicoPrivado = s.child("anoInicioServicoPrivado").getValue(Boolean::class.java) ?: true,
                            especialidade = s.child("especialidade").getValue(String::class.java) ?: "",
                            especialidadePrivada = s.child("especialidadePrivada").getValue(Boolean::class.java) ?: true
                        )
                        carregando.value = false
                    }
            }
            override fun onCancelled(error: DatabaseError) { carregando.value = false }
        }
        ref.addValueEventListener(listener)
        listeners.add(ref to listener)
    }

    // ---------- Última Avaliação (Nota + Ano) ----------

    fun carregarAvaliacoes(userId: String) {
        val ref = FirebaseDatabase.getInstance().getReference("userAvaliacoes").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val lista = snapshot.children.map { c ->
                    ArquivoAvaliacao(
                        id = c.key ?: "",
                        nota = c.child("nota").getValue(String::class.java) ?: "",
                        ano = c.child("ano").getValue(String::class.java) ?: "",
                        documentUrl = c.child("documentUrl").getValue(String::class.java) ?: "",
                        documentName = c.child("documentName").getValue(String::class.java) ?: "",
                        privado = c.child("privado").getValue(Boolean::class.java) ?: true,
                        timestamp = c.child("timestamp").getValue(Long::class.java) ?: 0L
                    )
                }.sortedByDescending { it.timestamp }
                avaliacoes.value = lista
                if (lista.isNotEmpty()) atualizarUltimaAvaliacao(userId, lista.first())
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        listeners.add(ref to listener)
    }

    private fun atualizarUltimaAvaliacao(userId: String, avaliacao: ArquivoAvaliacao) {
        FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
            .updateChildren(mapOf(
                "ultimaAvaliacaoNota" to avaliacao.nota,
                "ultimaAvaliacaoAno" to avaliacao.ano
            ))
    }

    fun apagarAvaliacao(userId: String, id: String, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userAvaliacoes").child(userId).child(id)
            .removeValue()
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    // ---------- Certificados (Curso + Nota + Ano) ----------

    fun carregarCertificados(userId: String) {
        val ref = FirebaseDatabase.getInstance().getReference("userCertificados").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val lista = snapshot.children.map { c ->
                    Certificado(
                        id = c.key ?: "",
                        curso = c.child("curso").getValue(String::class.java) ?: "",
                        instituicao = c.child("instituicao").getValue(String::class.java) ?: "",
                        nota = c.child("nota").getValue(String::class.java) ?: "",
                        ano = c.child("ano").getValue(String::class.java) ?: "",
                        documentUrl = c.child("documentUrl").getValue(String::class.java) ?: "",
                        documentName = c.child("documentName").getValue(String::class.java) ?: "",
                        privado = c.child("privado").getValue(Boolean::class.java) ?: true,
                        timestamp = c.child("timestamp").getValue(Long::class.java) ?: 0L
                    )
                }.sortedByDescending { it.timestamp }
                certificados.value = lista
                atualizarTotalCertificados(userId, lista.size)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        listeners.add(ref to listener)
    }

    private fun atualizarTotalCertificados(userId: String, total: Int) {
        FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
            .updateChildren(mapOf("totalCertificados" to total))
    }

    fun apagarCertificado(userId: String, id: String, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userCertificados").child(userId).child(id)
            .removeValue()
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    // ---------- ZIP: Zona de Influência Pedagógica ----------

    fun carregarZipRegistos(userId: String) {
        val ref = FirebaseDatabase.getInstance().getReference("userZipRegistos").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val lista = snapshot.children.map { c ->
                    ZipRegisto(
                        id = c.key ?: "",
                        nomeZip = c.child("nomeZip").getValue(String::class.java) ?: "",
                        nomeEscola = c.child("nomeEscola").getValue(String::class.java) ?: "",
                        ano = c.child("ano").getValue(String::class.java) ?: "",
                        duracao = c.child("duracao").getValue(String::class.java) ?: "",
                        privado = c.child("privado").getValue(Boolean::class.java) ?: true,
                        timestamp = c.child("timestamp").getValue(Long::class.java) ?: 0L
                    )
                }.sortedByDescending { it.timestamp }
                ziRegistos.value = lista
                if (lista.isNotEmpty()) atualizarZipAtual(userId, lista.first())
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        listeners.add(ref to listener)
    }

    private fun atualizarZipAtual(userId: String, registo: ZipRegisto) {
        FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
            .updateChildren(mapOf(
                "nomeZip" to registo.nomeZip,
                "nomeEscola" to registo.nomeEscola
            ))
    }

    fun adicionarZipRegisto(
        userId: String,
        nomeZip: String,
        nomeEscola: String,
        ano: String,
        duracao: String,
        privado: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        if (!validarDono(userId)) { onDone(false); return }
        val ref = FirebaseDatabase.getInstance().getReference("userZipRegistos").child(userId)
        val id = ref.push().key ?: return onDone(false)
        val dados = mapOf(
            "nomeZip" to nomeZip,
            "nomeEscola" to nomeEscola,
            "ano" to ano,
            "duracao" to duracao,
            "privado" to privado,
            "timestamp" to System.currentTimeMillis()
        )
        ref.child(id).setValue(dados)
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    fun editarZipRegisto(
        userId: String,
        id: String,
        nomeZip: String,
        nomeEscola: String,
        ano: String,
        duracao: String,
        privado: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userZipRegistos").child(userId).child(id)
            .updateChildren(mapOf(
                "nomeZip" to nomeZip,
                "nomeEscola" to nomeEscola,
                "ano" to ano,
                "duracao" to duracao,
                "privado" to privado
            ))
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    fun apagarZipRegisto(userId: String, id: String, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userZipRegistos").child(userId).child(id)
            .removeValue()
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    // ---------- Comprovativos de Anos de Serviço ----------

    fun carregarComprovativosServico(userId: String) {
        val ref = FirebaseDatabase.getInstance().getReference("userComprovativosServico").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                comprovativosServico.value = snapshot.children.map { c ->
                    ComprovativoServico(
                        id = c.key ?: "",
                        titulo = c.child("titulo").getValue(String::class.java) ?: "",
                        ano = c.child("ano").getValue(String::class.java) ?: "",
                        documentUrl = c.child("documentUrl").getValue(String::class.java) ?: "",
                        documentName = c.child("documentName").getValue(String::class.java) ?: "",
                        privado = c.child("privado").getValue(Boolean::class.java) ?: true,
                        timestamp = c.child("timestamp").getValue(Long::class.java) ?: 0L
                    )
                }.sortedByDescending { it.timestamp }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        listeners.add(ref to listener)
    }

    fun apagarComprovativoServico(userId: String, id: String, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userComprovativosServico").child(userId).child(id)
            .removeValue()
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    fun salvarAnoInicioServico(userId: String, ano: String, privado: Boolean, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
            .updateChildren(mapOf("anoInicioServico" to ano, "anoInicioServicoPrivado" to privado))
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    // ---------- Especialidade ----------

    fun salvarEspecialidade(userId: String, especialidade: String, privado: Boolean, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        val updates = mapOf("specialty" to especialidade)
        FirebaseFirestore.getInstance().collection("users").document(userId).update(updates)
            .addOnSuccessListener {
                FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
                    .updateChildren(mapOf(
                        "especialidade" to especialidade,
                        "especialidadePrivada" to privado
                    ))
                onDone(true)
            }
            .addOnFailureListener { onDone(false) }
    }

    // ---------- Escalão ----------

    fun carregarTrajetoriaEscalao(userId: String) {
        val ref = FirebaseDatabase.getInstance().getReference("userEscalaoHistorico").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trajetoriaEscalao.value = snapshot.children.map { c ->
                    MudancaEscalao(
                        id = c.key ?: "",
                        categoria = c.child("categoria").getValue(String::class.java) ?: "",
                        data = c.child("data").getValue(String::class.java) ?: "",
                        observacao = c.child("observacao").getValue(String::class.java) ?: "",
                        privado = c.child("privado").getValue(Boolean::class.java) ?: true,
                        timestamp = c.child("timestamp").getValue(Long::class.java) ?: 0L
                    )
                }.sortedByDescending { it.timestamp }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        listeners.add(ref to listener)
    }

    fun adicionarMudancaEscalao(
        userId: String,
        categoria: String,
        data: String,
        observacao: String,
        privado: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        if (!validarDono(userId)) { onDone(false); return }
        val ref = FirebaseDatabase.getInstance().getReference("userEscalaoHistorico").child(userId)
        val id = ref.push().key ?: return onDone(false)
        val dados = mapOf(
            "categoria" to categoria, "data" to data,
            "observacao" to observacao, "privado" to privado,
            "timestamp" to System.currentTimeMillis()
        )
        ref.child(id).setValue(dados)
            .addOnSuccessListener {
                FirebaseDatabase.getInstance().getReference("userPerfilData").child(userId)
                    .updateChildren(mapOf("escalaoAtual" to categoria))
                onDone(true)
            }
            .addOnFailureListener { onDone(false) }
    }

    fun apagarMudancaEscalao(userId: String, id: String, onDone: (Boolean) -> Unit) {
        if (!validarDono(userId)) { onDone(false); return }
        FirebaseDatabase.getInstance().getReference("userEscalaoHistorico").child(userId).child(id)
            .removeValue()
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    override fun onCleared() {
        super.onCleared()
        listeners.forEach { (ref, l) -> ref.removeEventListener(l) }
        listeners.clear()
    }
}
