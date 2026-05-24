package com.ap.pautaa
import com.ap.pautaa.configuracoes.BaseActivity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.FieldValue


class Notificacoes : BaseActivity() {

    // UI Components
    private lateinit var toolbar: Toolbar
    private lateinit var rvNotificacoes: RecyclerView
    private lateinit var tvNoNotificacoes: LinearLayout
    private lateinit var tvTotalNotificacoes: TextView
    private lateinit var notificacoesAdapter: NotificacoesAdapter

    // Firebase
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notificacoes)

        initializeFirebase()

        if (!isUserAuthenticated()) {
            finish()
            return
        }
        configurarTema()
        initializeComponents()
        setupToolbar()
        setupRecyclerView()
        carregarNotificacoes()
    }

    private fun initializeFirebase() {
        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
    }

    private fun isUserAuthenticated(): Boolean {
        return auth.currentUser != null
    }

    private fun initializeComponents() {
        toolbar = findViewById(R.id.toolbar)
        rvNotificacoes = findViewById(R.id.rvNotificacoes)
        tvNoNotificacoes = findViewById(R.id.tvNoNotificacoes)
        tvTotalNotificacoes = findViewById(R.id.tvTotalNotificacoes)
    }

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "Notificações"
        }

        toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        notificacoesAdapter = NotificacoesAdapter(
            onItemClick = { notificacao -> onNotificacaoClick(notificacao) },
            onAcceptClick = { notificacao -> onAcceptInterest(notificacao) },
            onRejectClick = { notificacao -> onRejectInterest(notificacao) }
        )

        rvNotificacoes.apply {
            layoutManager = LinearLayoutManager(this@Notificacoes)
            adapter = notificacoesAdapter
        }
    }

    private fun carregarNotificacoes() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            showError("Usuário não autenticado")
            return
        }

        firestore.collection("notificacoes")
            .whereEqualTo("destinatarioId", currentUser.uid)
            .orderBy("criadoEm", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { documents, error ->

                documents?.let { snapshot ->
                    if (snapshot.isEmpty) {
                        showNoNotificacoes()
                        updateNotificationCount(0)
                        return@addSnapshotListener
                    }

                    val notificacoes = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Notificacao::class.java)?.copy(id = doc.id)
                        } catch (e: Exception) {
                            null
                        }
                    }

                    if (notificacoes.isEmpty()) {
                        showNoNotificacoes()
                        updateNotificationCount(0)
                    } else {
                        showNotificacoes(notificacoes)
                        updateNotificationCount(notificacoes.count { !it.lida })
                    }
                }
            }
    }
    private fun onNotificacaoClick(notificacao: Notificacao) {
        if (!notificacao.lida) {
            marcarComoLida(notificacao.id)
        }

        // Mostrar loading enquanto busca os dados
        val loadingDialog = AlertDialog.Builder(this)
            .setMessage(getString(R.string.carregando_contatos))
            .setCancelable(true)
            .create()
        loadingDialog.show()

        // Buscar meus dados primeiro
        buscarMeusDadosParaDialogo(notificacao, loadingDialog)
    }

    private fun buscarMeusDadosParaDialogo(notificacao: Notificacao, loadingDialog: AlertDialog) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            loadingDialog.dismiss()
            showError("Usuário não autenticado")
            return
        }

        // Dados básicos do usuário atual
        val meuNome = currentUser.displayName ?: "Usuário"
        val meuEmail = currentUser.email

        // Buscar meu telefone da minha permuta
        if (!notificacao.minhaPermutaId.isNullOrEmpty()) {
            firestore.collection("permuta_requests").document(notificacao.minhaPermutaId!!)
                .get()
                .addOnSuccessListener { document ->
                    val meuTelefone = if (document != null && document.exists()) {
                        val telefoneOriginal = document.getString("contact")
                        processarTelefone(telefoneOriginal)
                    } else {
                        null
                    }

                    // Agora buscar dados do remetente
                    buscarDadosRemetenteParaDialogo(
                        notificacao,
                        loadingDialog,
                        meuTelefone,
                        meuNome,
                        meuEmail
                    )
                }
                .addOnFailureListener {
                    // Continuar mesmo se falhar, usar dados básicos
                    buscarDadosRemetenteParaDialogo(
                        notificacao,
                        loadingDialog,
                        null,
                        meuNome,
                        meuEmail
                    )
                }
        } else {
            // Se não tem minhaPermutaId, continuar com dados básicos
            buscarDadosRemetenteParaDialogo(
                notificacao,
                loadingDialog,
                null,
                meuNome,
                meuEmail
            )
        }
    }

    private fun buscarDadosRemetenteParaDialogo(
        notificacao: Notificacao,
        loadingDialog: AlertDialog,
        meuTelefone: String?,
        meuNome: String,
        meuEmail: String?
    ) {
        // Dados básicos do remetente
        var nomeRemetente = notificacao.remetenteNome
        var emailRemetente: String? = notificacao.email // Pode vir da própria notificação
        var telefoneRemetente: String? = notificacao.telefone // Pode vir da própria notificação

        // Se não tem dados na notificação, buscar na permuta
        if ((telefoneRemetente.isNullOrEmpty() || nomeRemetente.isEmpty()) &&
            !notificacao.permutaId.isNullOrEmpty()) {

            firestore.collection("permuta_requests").document(notificacao.permutaId!!)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        // Buscar telefone se não temos
                        if (telefoneRemetente.isNullOrEmpty()) {
                            val telefoneOriginal = document.getString("contact")
                            telefoneRemetente = processarTelefone(telefoneOriginal)
                        }

                        // Buscar nome se não temos ou está vazio
                        if (nomeRemetente.isEmpty()) {
                            nomeRemetente = document.getString("userName") ?: "Usuário"
                        }
                    }

                    loadingDialog.dismiss()
                    mostrarDialogContatosMutuos(
                        notificacao,
                        meuTelefone, meuNome, meuEmail,
                        telefoneRemetente, nomeRemetente, emailRemetente
                    )
                }
                .addOnFailureListener {
                    loadingDialog.dismiss()
                    mostrarDialogContatosMutuos(
                        notificacao,
                        meuTelefone, meuNome, meuEmail,
                        telefoneRemetente, nomeRemetente, emailRemetente
                    )
                }
        } else {
            // Já temos os dados necessários
            loadingDialog.dismiss()
            mostrarDialogContatosMutuos(
                notificacao,
                meuTelefone, meuNome, meuEmail,
                telefoneRemetente, nomeRemetente, emailRemetente
            )
        }
    }
    private fun onAcceptInterest(notificacao: Notificacao) {
        showAcceptConfirmationDialog(notificacao)
    }

    private fun onRejectInterest(notificacao: Notificacao) {
        showRejectConfirmationDialog(notificacao)
    }

    private fun showAcceptConfirmationDialog(notificacao: Notificacao) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.aceitar_interesse))
            .setMessage("Deseja aceitar o interesse de ${notificacao.remetenteNome}?\n\n" +
                    "Ao aceitar, ambas as permutas ficarão em negociação e vocês poderão trocar contatos.")
            .setPositiveButton("Aceitar") { _, _ ->
                responderInteresse(notificacao, true)
            }
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.show()
    }

    private fun showRejectConfirmationDialog(notificacao: Notificacao) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.recusar_interesse))
            .setMessage("Deseja recusar o interesse de ${notificacao.remetenteNome}?")
            .setPositiveButton("Recusar") { _, _ ->
                responderInteresse(notificacao, false)
            }
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.show()
    }

    private fun responderInteresse(notificacao: Notificacao, aceitar: Boolean) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            showError("Usuário não autenticado")
            return
        }

        val loadingDialog = AlertDialog.Builder(this)
            .setMessage(if (aceitar) "Aceitando interesse..." else "Recusando interesse...")
            .setCancelable(false)
            .create()
        loadingDialog.show()

        // Primeiro, marcar notificação como respondida
        val updateNotif = hashMapOf<String, Any>(
            "respondida" to true,
            "resposta" to if (aceitar) "aceita" else "recusada",
            "lida" to true
        )

        firestore.collection("notificacoes").document(notificacao.id)
            .update(updateNotif)
            .addOnSuccessListener {
                if (aceitar) {
                    // Se aceitar, buscar dados de contato e mostrar dialog especial
                    buscarDadosContatoEMostrar(notificacao, loadingDialog)
                } else {
                    // Se recusar, apenas enviar notificação normal
                    enviarNotificacaoResposta(notificacao, false, loadingDialog)
                }
            }
            .addOnFailureListener { error ->
                loadingDialog.dismiss()
                showError("Erro ao responder interesse: ${error.message}")
            }
    }

    // CORRIGIDO: Buscar contact como string da permuta
    private fun buscarDadosContatoEMostrar(notificacao: Notificacao, loadingDialog: AlertDialog) {
        val currentUser = auth.currentUser!!

        // Buscar na minha permuta (minhaPermutaId) o campo contact
        if (!notificacao.minhaPermutaId.isNullOrEmpty()) {
            firestore.collection("permuta_requests").document(notificacao.minhaPermutaId!!)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        // CORRIGIDO: contact é uma string direta
                        val telefone = document.getString("contact") // "840343161/879791222"
                        val nome = document.getString("userName")
                            ?: currentUser.displayName ?: "Usuário"
                        // Email pode vir de currentUser ou de outro campo
                        val email = currentUser.email

                        // Processar telefone se tiver múltiplos números separados por /
                        val telefoneProcessado = processarTelefone(telefone)

                        enviarNotificacaoRespostaComContato(notificacao, telefoneProcessado, nome, email, loadingDialog)
                    } else {
                        // Fallback: usar dados básicos do Firebase Auth
                        val nome = currentUser.displayName ?: "Usuário"
                        val email = currentUser.email
                        enviarNotificacaoRespostaComContato(notificacao, null, nome, email, loadingDialog)
                    }
                }
                .addOnFailureListener { error ->
                    loadingDialog.dismiss()
                    showError("Erro ao buscar dados de contato: ${error.message}")
                }
        } else {
            // Se não tem minhaPermutaId, usar dados básicos
            val nome = currentUser.displayName ?: "Usuário"
            val email = currentUser.email
            enviarNotificacaoRespostaComContato(notificacao, null, nome, email, loadingDialog)
        }
    }

    private fun enviarNotificacaoRespostaComContato(
        notificacaoOriginal: Notificacao,
        telefone: String?,
        nome: String,
        email: String?,
        loadingDialog: AlertDialog
    ) {
        val currentUser = auth.currentUser!!

        val mensagem = "$nome aceitou sua proposta de permuta! Entre em contato para finalizar."

        val notificacaoResposta = hashMapOf(
            "destinatarioId" to notificacaoOriginal.remetenteId,
            "remetenteId" to currentUser.uid,
            "remetenteNome" to nome,
            "telefone" to telefone,
            "email" to email,
            "tipo" to "resposta",
            "mensagem" to mensagem,
            "lida" to false,
            "respondida" to false,
            "criadoEm" to FieldValue.serverTimestamp()
        )

        firestore.collection("notificacoes")
            .add(notificacaoResposta)
            .addOnSuccessListener {
                if (!notificacaoOriginal.permutaId.isNullOrEmpty() && !notificacaoOriginal.minhaPermutaId.isNullOrEmpty()) {
                    // Marcar ambas as permutas como em negociação
                    atualizarStatusPermutasEMostrarContatos(
                        notificacaoOriginal.permutaId!!,
                        notificacaoOriginal.minhaPermutaId!!,
                        notificacaoOriginal,
                        telefone,
                        nome,
                        email,
                        loadingDialog
                    )
                } else {
                    loadingDialog.dismiss()
                    mostrarDialogContatosCompartilhados(notificacaoOriginal, telefone, nome, email)
                }
            }
            .addOnFailureListener { error ->
                loadingDialog.dismiss()
                showError("Erro ao enviar resposta: ${error.message}")
            }
    }

    private fun atualizarStatusPermutasEMostrarContatos(
        permutaId: String,
        minhaPermutaId: String,
        notificacao: Notificacao,
        meuTelefone: String?,
        meuNome: String,
        meuEmail: String?,
        loadingDialog: AlertDialog
    ) {
        val batch = firestore.batch()

        val permutaRef = firestore.collection("permuta_requests").document(permutaId)
        val minhaPermutaRef = firestore.collection("permuta_requests").document(minhaPermutaId)

        batch.update(permutaRef, "status", "em_negociacao")
        batch.update(minhaPermutaRef, "status", "em_negociacao")

        batch.commit()
            .addOnSuccessListener {
                loadingDialog.dismiss()
                // Agora buscar dados do remetente para mostrar contatos de ambos
                buscarDadosRemetenteEMostrarContatos(notificacao, meuTelefone, meuNome, meuEmail)
            }
            .addOnFailureListener { error ->
                loadingDialog.dismiss()
                showError("Erro ao atualizar status das permutas: ${error.message}")
            }
    }

    // CORRIGIDO: Buscar contact como string do remetente
    private fun buscarDadosRemetenteEMostrarContatos(
        notificacao: Notificacao,
        meuTelefone: String?,
        meuNome: String,
        meuEmail: String?
    ) {
        // Buscar na permuta do remetente (permutaId) o campo contact
        if (!notificacao.permutaId.isNullOrEmpty()) {
            firestore.collection("permuta_requests").document(notificacao.permutaId!!)
                .get()
                .addOnSuccessListener { document ->
                    var telefoneRemetente: String? = null
                    var nomeRemetente = notificacao.remetenteNome
                    var emailRemetente: String? = null

                    if (document != null && document.exists()) {
                        // CORRIGIDO: contact é uma string direta
                        val telefoneOriginal = document.getString("contact") // "840343161/879791222"
                        telefoneRemetente = processarTelefone(telefoneOriginal)

                        // Nome pode vir de userName se disponível
                        nomeRemetente = document.getString("userName") ?: notificacao.remetenteNome
                    }

                    mostrarDialogContatosMutuos(
                        notificacao,
                        meuTelefone, meuNome, meuEmail,
                        telefoneRemetente, nomeRemetente, emailRemetente
                    )
                }
                .addOnFailureListener {
                    // Mesmo se falhar, mostrar pelo menos os dados que temos
                    mostrarDialogContatosCompartilhados(notificacao, meuTelefone, meuNome, meuEmail)
                }
        } else {
            // Se não tem permutaId, mostrar apenas os dados que temos
            mostrarDialogContatosCompartilhados(notificacao, meuTelefone, meuNome, meuEmail)
        }
    }

    // NOVA FUNÇÃO: Processar telefone (pode ter múltiplos separados por /)
    private fun processarTelefone(telefone: String?): String? {
        if (telefone.isNullOrEmpty()) return null

        // Se tem múltiplos números separados por /, pegar o primeiro
        val numeroLimpo = telefone.split("/")[0].trim()

        // Remover caracteres especiais e validar
        val apenasNumeros = numeroLimpo.replace(Regex("[^0-9]"), "")

        return if (apenasNumeros.isNotEmpty()) {
            formatarTelefone(apenasNumeros)
        } else {
            null
        }
    }

    // NOVA FUNÇÃO: Formatar telefone para Moçambique (+258)
    private fun formatarTelefone(telefone: String?): String? {
        if (telefone.isNullOrEmpty()) return null

        val numeroLimpo = telefone.replace(Regex("[^0-9]"), "")

        // Assumindo formato de Moçambique
        return when {
            // Já tem código do país
            numeroLimpo.startsWith("258") && numeroLimpo.length >= 12 -> numeroLimpo
            // Número sem código do país (ex: 840343161)
            numeroLimpo.length >= 9 -> "258$numeroLimpo"
            else -> numeroLimpo
        }
    }

    // NOVA FUNÇÃO: Formatar para exibição moçambicana
    private fun formatarTelefoneParaExibicao(telefone: String): String {
        val numeroLimpo = telefone.replace(Regex("[^0-9]"), "")

        return when {
            numeroLimpo.startsWith("258") && numeroLimpo.length >= 12 -> {
                val codigo = numeroLimpo.substring(0, 3) // 258
                val parte1 = numeroLimpo.substring(3, 5)  // 84
                val parte2 = numeroLimpo.substring(5, 8)  // 034
                val parte3 = numeroLimpo.substring(8)     // 3161
                "+$codigo $parte1 $parte2 $parte3"
            }
            numeroLimpo.length >= 9 -> {
                val parte1 = numeroLimpo.substring(0, 2)  // 84
                val parte2 = numeroLimpo.substring(2, 5)  // 034
                val parte3 = numeroLimpo.substring(5)     // 3161
                "$parte1 $parte2 $parte3"
            }
            else -> telefone
        }
    }

    // NOVA FUNÇÃO: Formatar para WhatsApp (+258)
    private fun formatarTelefoneParaWhatsApp(telefone: String): String {
        val numeroLimpo = telefone.replace(Regex("[^0-9]"), "")

        return when {
            numeroLimpo.startsWith("258") -> numeroLimpo
            numeroLimpo.length >= 9 -> "258$numeroLimpo"
            else -> "258$numeroLimpo"
        }
    }

    private fun mostrarDialogContatosMutuos(
        notificacao: Notificacao,
        meuTelefone: String?, meuNome: String, meuEmail: String?,
        telefoneRemetente: String?, nomeRemetente: String, emailRemetente: String?
    ) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_contatos_mutuos, null)

        // Configurar dados do remetente
        val tvNomeRemetente: TextView = dialogView.findViewById(R.id.tvNomeRemetente)
        val tvTelefoneRemetente: TextView = dialogView.findViewById(R.id.tvTelefoneRemetente)
        val tvEmailRemetente: TextView = dialogView.findViewById(R.id.tvEmailRemetente)
        val btnWhatsAppRemetente: MaterialCardView = dialogView.findViewById(R.id.cardWhatsAppRemetente)
        val btnCopiarRemetente: MaterialCardView = dialogView.findViewById(R.id.cardCopiarRemetente)

        // Configurar dados do usuário atual
        val tvMeuNome: TextView = dialogView.findViewById(R.id.tvMeuNome)
        val tvMeuTelefone: TextView = dialogView.findViewById(R.id.tvMeuTelefone)
        val tvMeuEmail: TextView = dialogView.findViewById(R.id.tvMeuEmail)
        val btnWhatsAppMeu: View = dialogView.findViewById(R.id.btnWhatsAppMeu)
        val btnCopiarMeu: MaterialCardView = dialogView.findViewById(R.id.btnCopiarMeu)

        // Preencher dados do remetente
        tvNomeRemetente.text = nomeRemetente
        if (!telefoneRemetente.isNullOrEmpty()) {
            tvTelefoneRemetente.text = formatarTelefoneParaExibicao(telefoneRemetente)
            tvTelefoneRemetente.visibility = View.VISIBLE
            btnWhatsAppRemetente.visibility = View.VISIBLE
            btnCopiarRemetente.visibility = View.VISIBLE

            btnWhatsAppRemetente.setOnClickListener {
                abrirWhatsApp(telefoneRemetente, "Olá! Vi seu interesse na permuta.")
            }

            btnCopiarRemetente.setOnClickListener {
                copiarParaClipboard("Telefone de $nomeRemetente", formatarTelefoneParaExibicao(telefoneRemetente))
            }
        } else {
            tvTelefoneRemetente.text = "Não informado"
            tvTelefoneRemetente.visibility = View.VISIBLE
            btnWhatsAppRemetente.visibility = View.GONE
            btnCopiarRemetente.visibility = View.GONE
        }

        if (!emailRemetente.isNullOrEmpty()) {
            tvEmailRemetente.text = emailRemetente
            tvEmailRemetente.visibility = View.VISIBLE
        } else {
            tvEmailRemetente.visibility = View.GONE
        }

        // Preencher meus dados
        tvMeuNome.text = "Seus dados compartilhados:"
        if (!meuTelefone.isNullOrEmpty()) {
            tvMeuTelefone.text = formatarTelefoneParaExibicao(meuTelefone)
            tvMeuTelefone.visibility = View.VISIBLE
            btnWhatsAppMeu.visibility = View.VISIBLE
            btnCopiarMeu.visibility = View.VISIBLE

            btnCopiarMeu.setOnClickListener {
                copiarParaClipboard("Meu telefone", formatarTelefoneParaExibicao(meuTelefone))
            }
        } else {
            tvMeuTelefone.text = "Não informado"
            tvMeuTelefone.visibility = View.VISIBLE
            btnWhatsAppMeu.visibility = View.GONE
            btnCopiarMeu.visibility = View.GONE
        }

        if (!meuEmail.isNullOrEmpty()) {
            tvMeuEmail.text = meuEmail
            tvMeuEmail.visibility = View.VISIBLE
        } else {
            tvMeuEmail.visibility = View.GONE
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.interesse_aceito))
            .setView(dialogView)
            .setPositiveButton("Fechar", null)
            .create()

        dialog.show()
    }

    private fun mostrarDialogContatosCompartilhados(
        notificacao: Notificacao,
        telefone: String?,
        nome: String,
        email: String?
    ) {
        val message = buildString {
            append("Interesse aceito com sucesso!\n\n")
            append("Seus dados foram compartilhados:\n")
            append("Nome: $nome\n")
            if (!telefone.isNullOrEmpty()) {
                append("Telefone: ${formatarTelefoneParaExibicao(telefone)}\n")
            }
            if (!email.isNullOrEmpty()) {
                append("Email: $email\n")
            }
            append("\nO usuário foi notificado e pode entrar em contato com você.")
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.interesse_aceito))
            .setMessage(message)
            .setPositiveButton("Fechar", null)
            .create()

        dialog.show()
    }

    private fun abrirWhatsApp(telefone: String, mensagem: String = "") {
        try {
            val numeroFormatado = formatarTelefoneParaWhatsApp(telefone)

            val intent = Intent(Intent.ACTION_VIEW)
            intent.data = Uri.parse("https://wa.me/$numeroFormatado?text=${Uri.encode(mensagem)}")
            startActivity(intent)
        } catch (e: Exception) {
            showError("Não foi possível abrir o WhatsApp")
        }
    }

    private fun copiarParaClipboard(label: String, texto: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, texto)
        clipboard.setPrimaryClip(clip)
        showSuccess("$label copiado para a área de transferência")
    }

    private fun enviarNotificacaoResposta(
        notificacaoOriginal: Notificacao,
        aceitar: Boolean,
        loadingDialog: AlertDialog
    ) {
        val currentUser = auth.currentUser!!

        val mensagem = if (aceitar) {
            "${currentUser.displayName ?: currentUser.email} aceitou sua proposta de permuta! Entre em contato para finalizar."
        } else {
            "${currentUser.displayName ?: currentUser.email} não pode aceitar sua proposta de permuta no momento."
        }

        val notificacaoResposta = hashMapOf(
            "destinatarioId" to notificacaoOriginal.remetenteId,
            "remetenteId" to currentUser.uid,
            "remetenteNome" to (currentUser.displayName ?: currentUser.email ?: "Usuário"),
            "tipo" to "resposta",
            "mensagem" to mensagem,
            "lida" to false,
            "respondida" to false,
            "criadoEm" to FieldValue.serverTimestamp()
        )

        firestore.collection("notificacoes")
            .add(notificacaoResposta)
            .addOnSuccessListener {
                if (aceitar && !notificacaoOriginal.permutaId.isNullOrEmpty() && !notificacaoOriginal.minhaPermutaId.isNullOrEmpty()) {
                    // Marcar ambas as permutas como em negociação
                    atualizarStatusPermutas(
                        notificacaoOriginal.permutaId!!,
                        notificacaoOriginal.minhaPermutaId!!,
                        loadingDialog
                    )
                } else {
                    loadingDialog.dismiss()
                    showSuccess(if (aceitar) "Interesse aceito!" else "Interesse recusado.")
                }
            }
            .addOnFailureListener { error ->
                loadingDialog.dismiss()
                showError("Erro ao enviar resposta: ${error.message}")
            }
    }

    private fun atualizarStatusPermutas(permutaId: String, minhaPermutaId: String, loadingDialog: AlertDialog) {
        val batch = firestore.batch()

        val permutaRef = firestore.collection("permuta_requests").document(permutaId)
        val minhaPermutaRef = firestore.collection("permuta_requests").document(minhaPermutaId)

        batch.update(permutaRef, "status", "em_negociacao")
        batch.update(minhaPermutaRef, "status", "em_negociacao")

        batch.commit()
            .addOnSuccessListener {
                loadingDialog.dismiss()
                showSuccess("Interesse aceito! O usuário foi notificado e ambas as permutas estão em negociação.")
            }
            .addOnFailureListener { error ->
                loadingDialog.dismiss()
                showError("Erro ao atualizar status das permutas: ${error.message}")
            }
    }

    private fun marcarComoLida(notificacaoId: String) {
        firestore.collection("notificacoes").document(notificacaoId)
            .update("lida", true)
            .addOnFailureListener { error ->
                // Erro silencioso - não precisa notificar o usuário
                android.util.Log.e("NotificacaoActivity", "Erro ao marcar como lida: ${error.message}")
            }
    }

    private fun showNotificationDetailsDialog(notificacao: Notificacao) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.detalhes_da_notificacao))
            .setMessage(buildNotificationDetailsMessage(notificacao))
            .setPositiveButton("Fechar", null)
            .create()

        dialog.show()
    }

    private fun buildNotificationDetailsMessage(notificacao: Notificacao): String {
        val dataFormatada = notificacao.criadoEm?.toDate()?.let { date ->
            java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(date)
        } ?: "Data não disponível"

        return """
            De: ${notificacao.remetenteNome}
            Data: $dataFormatada
            Tipo: ${getTipoNotificacao(notificacao.tipo)}
            
            ${notificacao.mensagem}
        """.trimIndent()
    }

    private fun getTipoNotificacao(tipo: String): String {
        return when (tipo) {
            "interesse" -> "Interesse em Permuta"
            "resposta" -> "Resposta de Interesse"
            else -> "Notificação"
        }
    }

    // UI State Methods
    private fun showNotificacoes(notificacoes: List<Notificacao>) {
        tvNoNotificacoes.visibility = View.GONE
        rvNotificacoes.visibility = View.VISIBLE
        notificacoesAdapter.submitList(notificacoes)
    }

    private fun showNoNotificacoes() {
        tvNoNotificacoes.visibility = View.VISIBLE
        rvNotificacoes.visibility = View.GONE
    }

    private fun updateNotificationCount(count: Int) {
        tvTotalNotificacoes.text = count.toString()
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showSuccess(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun configurarTema() {
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO
        changeBackground(isLightMode)
    }

    fun changeBackground(isLightMode: Boolean) {
        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_accent)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            val toolbarCard = findViewById<Toolbar>(R.id.toolbar)
            toolbarCard.setBackgroundColor(ContextCompat.getColor(this, R.color.color_accent))
            val bg_match = findViewById<LinearLayout>(R.id.bg_match)
            bg_match.setBackgroundColor(ContextCompat.getColor(this, R.color.color_surface))

        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary_dark)
            window.decorView.systemUiVisibility = 0
            val toolbarCard = findViewById<Toolbar>(R.id.toolbar)
            toolbarCard.setBackgroundColor(ContextCompat.getColor(this, R.color.color_primary_dark))
            val bg_match = findViewById<LinearLayout>(R.id.bg_match)
            bg_match.setBackgroundColor(ContextCompat.getColor(this, R.color.color_primary_dark))
        }
    }
}

// Data class para representar uma notificação
data class Notificacao(
    val id: String = "",
    val destinatarioId: String = "",
    val remetenteId: String = "",
    val remetenteNome: String = "",
    val tipo: String = "",
    val permutaId: String? = null,
    val minhaPermutaId: String? = null,
    val mensagem: String = "",
    val telefone: String? = null,
    val email: String? = null,
    val lida: Boolean = false,
    val respondida: Boolean = false,
    val resposta: String? = null,
    val criadoEm: com.google.firebase.Timestamp? = null,
)