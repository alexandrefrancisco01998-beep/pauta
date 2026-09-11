package com.ap.pautaa.main.ui.perfil

import android.app.Application
import android.util.Patterns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.TokenSyncWorker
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
import kotlinx.coroutines.tasks.await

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
    val autenticadoComSucesso: Boolean = false,
    val ehContaNova: Boolean = false
)

class LoginViewModel(application: Application) : AndroidViewModel(application) {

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

    fun definirErroGeral(mensagem: String?) {
        _uiState.update { it.copy(carregandoGoogle = false, mensagemErroGeral = mensagem) }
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

    fun submeterFormularioEmail() {
        if (_uiState.value.modoCadastro) {
            cadastrarComEmail()
        } else {
            entrarComEmail()
        }
    }

    private fun entrarComEmail() {
        if (!validarCampos()) return
        _uiState.update { it.copy(carregando = true) }

        viewModelScope.launch {
            val emailTrim = _uiState.value.email.trim()
            val senhaTrim = _uiState.value.senha.trim()

            try {
                auth.signInWithEmailAndPassword(emailTrim, senhaTrim).await()
                val userId = auth.currentUser?.uid

                if (userId != null) {
                    TokenSyncWorker.agendar(getApplication(), userId)
                    garantirNomePreenchido(userId, emailTrim)
                }

                _uiState.update {
                    it.copy(
                        carregando = false,
                        autenticadoComSucesso = true,
                        ehContaNova = false
                    )
                }
            } catch (ex: Exception) {
                val msg = when (ex) {
                    is FirebaseAuthInvalidCredentialsException -> "Email ou senha incorretos"
                    is FirebaseAuthInvalidUserException -> when (ex.errorCode) {
                        "ERROR_USER_NOT_FOUND" -> "Utilizador não encontrado. Crie uma conta primeiro"
                        "ERROR_USER_DISABLED" -> "Esta conta foi desativada"
                        else -> "Erro ao encontrar utilizador"
                    }
                    else -> "Erro no login: ${ex.localizedMessage}"
                }
                _uiState.update { it.copy(carregando = false, mensagemErroGeral = msg) }
            }
        }
    }

    private fun cadastrarComEmail() {
        if (!validarCampos()) return
        _uiState.update { it.copy(carregando = true) }

        viewModelScope.launch {
            val nomeTrim = _uiState.value.nome.trim()
            val emailTrim = _uiState.value.email.trim()
            val senhaTrim = _uiState.value.senha.trim()

            try {
                auth.createUserWithEmailAndPassword(emailTrim, senhaTrim).await()
                val userId = auth.currentUser?.uid

                if (userId != null) {
                    criarPerfilBasico(userId, nomeTrim, emailTrim)
                } else {
                    _uiState.update {
                        it.copy(carregando = false, mensagemErroGeral = "Erro ao obter ID do utilizador")
                    }
                }
            } catch (ex: Exception) {
                val msg = when (ex) {
                    is FirebaseAuthUserCollisionException -> "Este email já está cadastrado. Faça login"
                    is FirebaseAuthWeakPasswordException -> "Senha muito fraca. Use pelo menos 6 caracteres"
                    is FirebaseAuthInvalidCredentialsException -> "Email inválido"
                    else -> "Falha no cadastro: ${ex.localizedMessage}"
                }
                _uiState.update { it.copy(carregando = false, mensagemErroGeral = msg) }
            }
        }
    }

    private suspend fun garantirNomePreenchido(userId: String, email: String) {
        try {
            val docRef = firestore.collection("users").document(userId)
            val document = docRef.get().await()

            val nomeAtual = document.getString("name")
            if (nomeAtual.isNullOrBlank()) {
                val nomeDoEmail = nomeAPartirDoEmail(email)
                docRef.update("name", nomeDoEmail).await()
            }
        } catch (_: Exception) {
            // Falhas não impedem o login
        }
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

    private suspend fun criarPerfilBasico(userId: String, nomeUsuario: String, emailUsuario: String) {
        val dados = hashMapOf(
            "name" to nomeUsuario,
            "email" to emailUsuario,
            "provider" to "email",
            "createdAt" to System.currentTimeMillis()
        )

        try {
            firestore.collection("users").document(userId).set(dados).await()
            TokenSyncWorker.agendar(getApplication(), userId)
            _uiState.update {
                it.copy(
                    carregando = false,
                    autenticadoComSucesso = true,
                    ehContaNova = true
                )
            }
        } catch (ex: Exception) {
            _uiState.update {
                it.copy(
                    carregando = false,
                    mensagemErroGeral = "Erro ao criar perfil de utilizador: ${ex.localizedMessage}"
                )
            }
        }
    }

    fun autenticarComGoogleToken(idToken: String) {
        limparErros()
        _uiState.update { it.copy(carregandoGoogle = true) }

        viewModelScope.launch {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                auth.signInWithCredential(credential).await()

                val user = auth.currentUser
                val userId = user?.uid

                if (userId == null) {
                    _uiState.update {
                        it.copy(carregandoGoogle = false, mensagemErroGeral = "Erro ao obter ID do utilizador")
                    }
                    return@launch
                }

                val docRef = firestore.collection("users").document(userId)
                val document = docRef.get().await()

                val ehContaNova = !document.exists()

                if (ehContaNova) {
                    val dados = hashMapOf(
                        "name" to (user.displayName ?: ""),
                        "email" to (user.email ?: ""),
                        "photoUrl" to (user.photoUrl?.toString() ?: ""),
                        "provider" to "google",
                        "createdAt" to System.currentTimeMillis()
                    )
                    docRef.set(dados).await()
                } else {
                    garantirNomePreenchido(userId, user.email ?: "")
                }

                TokenSyncWorker.agendar(getApplication(), userId)
                _uiState.update {
                    it.copy(
                        carregandoGoogle = false,
                        autenticadoComSucesso = true,
                        ehContaNova = ehContaNova
                    )
                }
            } catch (ex: Exception) {
                _uiState.update {
                    it.copy(carregandoGoogle = false, mensagemErroGeral = "Falha na autenticação: ${ex.localizedMessage}")
                }
            }
        }
    }
}