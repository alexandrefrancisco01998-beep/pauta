package com.ap.pautaa.main.ui.perfil

import android.app.Activity
import android.content.Context
import android.util.Patterns
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.TokenSyncWorker
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val modoCadastro: Boolean = false,
    val nome: String = "",
    val email: String = "",
    val senha: String = "",
    val confirmarSenha: String = "",
    val senhaVisivel: Boolean = false,
    val erroNome: String? = null,
    val erroEmail: String? = null,
    val erroSenha: String? = null,
    val erroConfirmarSenha: String? = null,
    val mensagemErroGeral: String? = null,
    val carregando: Boolean = false,
    val carregandoGoogle: Boolean = false,
    val autenticadoComSucesso: Boolean = false
)

class LoginViewModel : ViewModel() {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onNomeChanged(novoNome: String) {
        _uiState.update { it.copy(nome = novoNome, erroNome = null) }
    }

    fun onEmailChanged(novoEmail: String) {
        _uiState.update { it.copy(email = novoEmail, erroEmail = null) }
    }

    fun onSenhaChanged(novaSenha: String) {
        _uiState.update { it.copy(senha = novaSenha, erroSenha = null) }
    }

    fun onConfirmarSenhaChanged(novaConfirmacao: String) {
        _uiState.update { it.copy(confirmarSenha = novaConfirmacao, erroConfirmarSenha = null) }
    }

    fun toggleSenhaVisivel() {
        _uiState.update { it.copy(senhaVisivel = !it.senhaVisivel) }
    }

    fun setModoCadastro(isCadastro: Boolean) {
        _uiState.update {
            it.copy(
                modoCadastro = isCadastro,
                erroNome = null,
                erroEmail = null,
                erroSenha = null,
                erroConfirmarSenha = null,
                mensagemErroGeral = null
            )
        }
    }

    fun limparErros() {
        _uiState.update {
            it.copy(
                erroNome = null,
                erroEmail = null,
                erroSenha = null,
                erroConfirmarSenha = null,
                mensagemErroGeral = null
            )
        }
    }

    private fun validarCampos(): Boolean {
        limparErros()
        val state = _uiState.value
        var valido = true

        var eNome: String? = null
        var eEmail: String? = null
        var eSenha: String? = null
        var eConfirmar: String? = null

        if (state.modoCadastro && state.nome.trim().length < 3) {
            eNome = "Nome deve ter pelo menos 3 caracteres"
            valido = false
        }
        if (state.email.isBlank()) {
            eEmail = "Insira seu email"
            valido = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(state.email.trim()).matches()) {
            eEmail = "Email inválido"
            valido = false
        }
        if (state.senha.isBlank()) {
            eSenha = "Insira sua senha"
            valido = false
        } else if (state.senha.length < 6) {
            eSenha = "A senha deve ter pelo menos 6 caracteres"
            valido = false
        }
        if (state.modoCadastro && state.senha != state.confirmarSenha) {
            eConfirmar = "As senhas não coincidem"
            valido = false
        }

        if (!valido) {
            _uiState.update {
                it.copy(
                    erroNome = eNome,
                    erroEmail = eEmail,
                    erroSenha = eSenha,
                    erroConfirmarSenha = eConfirmar
                )
            }
        }

        return valido
    }

    fun entrarComEmail(context: Context) {
        if (!validarCampos()) return
        _uiState.update { it.copy(carregando = true) }

        val emailTrim = _uiState.value.email.trim()
        val senhaTrim = _uiState.value.senha.trim()

        auth.signInWithEmailAndPassword(emailTrim, senhaTrim)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val userId = auth.currentUser?.uid
                    if (userId != null) {
                        TokenSyncWorker.agendar(context.applicationContext, userId)
                        garantirNomePreenchido(userId, emailTrim)
                    }
                    _uiState.update { it.copy(carregando = false, autenticadoComSucesso = true) }
                } else {
                    val msg = when (val ex = task.exception) {
                        is FirebaseAuthInvalidCredentialsException -> "Email ou senha incorretos"
                        is FirebaseAuthInvalidUserException -> when (ex.errorCode) {
                            "ERROR_USER_NOT_FOUND" -> "Utilizador não encontrado. Crie uma conta primeiro"
                            "ERROR_USER_DISABLED" -> "Esta conta foi desativada"
                            else -> "Erro ao encontrar utilizador"
                        }
                        else -> "Erro no login: ${ex?.message}"
                    }
                    _uiState.update { it.copy(carregando = false, mensagemErroGeral = msg) }
                }
            }
    }

    fun cadastrarComEmail(context: Context) {
        if (!validarCampos()) return
        _uiState.update { it.copy(carregando = true) }

        val nomeTrim = _uiState.value.nome.trim()
        val emailTrim = _uiState.value.email.trim()
        val senhaTrim = _uiState.value.senha.trim()

        auth.createUserWithEmailAndPassword(emailTrim, senhaTrim)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val userId = auth.currentUser?.uid
                    if (userId != null) {
                        criarPerfilBasico(context, userId, nomeTrim, emailTrim)
                    } else {
                        _uiState.update {
                            it.copy(carregando = false, mensagemErroGeral = "Erro ao obter ID do utilizador")
                        }
                    }
                } else {
                    val msg = when (val ex = task.exception) {
                        is FirebaseAuthUserCollisionException -> "Este email já está cadastrado. Faça login"
                        is FirebaseAuthWeakPasswordException -> "Senha muito fraca. Use pelo menos 6 caracteres"
                        is FirebaseAuthInvalidCredentialsException -> "Email inválido"
                        else -> "Falha no cadastro: ${ex?.message}"
                    }
                    _uiState.update { it.copy(carregando = false, mensagemErroGeral = msg) }
                }
            }
    }

    /**
     * Depois do login, garante que o utilizador tem um "name" no Firestore.
     * Se já existir e não estiver vazio, não mexe em nada. Se estiver vazio
     * ou ausente, deriva um nome simples a partir da parte antes do "@" do
     * e-mail (ex: "joao.silva" -> "Joao Silva") e salva.
     */
    private fun garantirNomePreenchido(userId: String, email: String) {
        val docRef = firestore.collection("users").document(userId)
        docRef.get()
            .addOnSuccessListener { document ->
                val nomeAtual = document.getString("name")
                if (!nomeAtual.isNullOrBlank()) return@addOnSuccessListener

                val nomeDoEmail = nomeAPartirDoEmail(email)
                docRef.update("name", nomeDoEmail)
            }
        // Falha ao ler/gravar aqui não deve travar o login; o utilizador
        // continua e pode preencher o nome depois na edição de perfil.
    }

    private fun nomeAPartirDoEmail(email: String): String {
        val parteLocal = email.substringBefore("@")
        return parteLocal
            .replace(".", " ")
            .replace("_", " ")
            .replace("-", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { palavra ->
                palavra.replaceFirstChar { it.uppercase() }
            }
            .ifBlank { "Utilizador" }
    }

    private fun criarPerfilBasico(context: Context, userId: String, nomeUsuario: String, emailUsuario: String) {
        val dados = hashMapOf(
            "name" to nomeUsuario,
            "email" to emailUsuario,
            "provider" to "email",
            "createdAt" to System.currentTimeMillis()
        )

        firestore.collection("users").document(userId).set(dados)
            .addOnSuccessListener {
                TokenSyncWorker.agendar(context.applicationContext, userId)
                _uiState.update { it.copy(carregando = false, autenticadoComSucesso = true) }
            }
            .addOnFailureListener { ex ->
                _uiState.update {
                    it.copy(
                        carregando = false,
                        mensagemErroGeral = "Erro ao criar perfil de utilizador: ${ex.localizedMessage}"
                    )
                }
            }
    }

    fun iniciarLoginGoogle(context: Context) {
        limparErros()
        _uiState.update { it.copy(carregandoGoogle = true) }

        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        viewModelScope.launch {
            try {
                val activity = context as? Activity
                val result = if (activity != null) {
                    credentialManager.getCredential(request = request, context = activity)
                } else {
                    credentialManager.getCredential(request = request, context = context)
                }

                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    try {
                        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                        autenticarComGoogleCredential(context, idToken)
                    } catch (e: GoogleIdTokenParsingException) {
                        _uiState.update {
                            it.copy(carregandoGoogle = false, mensagemErroGeral = "Token de autenticação inválido")
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(carregandoGoogle = false, mensagemErroGeral = "Credencial não suportada")
                    }
                }
            } catch (e: GetCredentialCancellationException) {
                // O utilizador fechou a janela do Google Sign-In. Apenas limpa o estado de carregamento.
                _uiState.update { it.copy(carregandoGoogle = false) }
            } catch (e: GetCredentialException) {
                _uiState.update {
                    it.copy(carregandoGoogle = false, mensagemErroGeral = "Falha na autenticação: ${e.message}")
                }
            }
        }
    }

    private fun autenticarComGoogleCredential(context: Context, idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val userId = user?.uid
                    if (userId == null) {
                        _uiState.update {
                            it.copy(carregandoGoogle = false, mensagemErroGeral = "Erro ao obter ID do utilizador")
                        }
                        return@addOnCompleteListener
                    }

                    firestore.collection("users").document(userId).get()
                        .addOnSuccessListener { document ->
                            if (!document.exists()) {
                                val dados = hashMapOf(
                                    "name" to (user.displayName ?: ""),
                                    "email" to (user.email ?: ""),
                                    "photoUrl" to (user.photoUrl?.toString() ?: ""),
                                    "provider" to "google",
                                    "createdAt" to System.currentTimeMillis()
                                )
                                firestore.collection("users").document(userId).set(dados)
                                    .addOnSuccessListener {
                                        TokenSyncWorker.agendar(context.applicationContext, userId)
                                        _uiState.update {
                                            it.copy(carregandoGoogle = false, autenticadoComSucesso = true)
                                        }
                                    }
                                    .addOnFailureListener { ex ->
                                        _uiState.update {
                                            it.copy(
                                                carregandoGoogle = false,
                                                mensagemErroGeral = "Erro ao guardar utilizador: ${ex.localizedMessage}"
                                            )
                                        }
                                    }
                            } else {
                                TokenSyncWorker.agendar(context.applicationContext, userId)
                                garantirNomePreenchido(userId, user.email ?: "")
                                _uiState.update {
                                    it.copy(carregandoGoogle = false, autenticadoComSucesso = true)
                                }
                            }
                        }
                        .addOnFailureListener { e ->
                            _uiState.update {
                                it.copy(carregandoGoogle = false, mensagemErroGeral = "Erro ao verificar utilizador: ${e.message}")
                            }
                        }
                } else {
                    _uiState.update {
                        it.copy(carregandoGoogle = false, mensagemErroGeral = "Falha na autenticação: ${task.exception?.message}")
                    }
                }
            }
    }
}