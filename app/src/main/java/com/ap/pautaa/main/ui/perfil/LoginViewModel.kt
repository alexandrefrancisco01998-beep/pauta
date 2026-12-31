package com.ap.pautaa.main.ui.perfil

import android.app.Application
import android.content.Context
import android.util.Patterns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.TokenSyncWorker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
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

    fun definirCarregandoGoogle(carregando: Boolean) {
        _uiState.update { it.copy(carregandoGoogle = carregando) }
    }

    private fun validarCampos(context: Context): Boolean {
        limparErros()
        val state = _uiState.value
        var valido = true

        var eNome: String? = null
        var eEmail: String? = null
        var eSenha: String? = null
        var eConfirmar: String? = null

        if (state.modoCadastro && state.nome.trim().length < 3) {
            eNome = context.getString(R.string.erro_nome_curto)
            valido = false
        }
        if (state.email.isBlank()) {
            eEmail = context.getString(R.string.erro_email_vazio)
            valido = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(state.email.trim()).matches()) {
            eEmail = context.getString(R.string.erro_email_invalido)
            valido = false
        }
        if (state.senha.isBlank()) {
            eSenha = context.getString(R.string.erro_senha_vazia)
            valido = false
        } else if (state.senha.length < 6) {
            eSenha = context.getString(R.string.erro_senha_curta)
            valido = false
        }
        if (state.modoCadastro && state.senha != state.confirmarSenha) {
            eConfirmar = context.getString(R.string.erro_senhas_diferentes)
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

    fun submeterFormularioEmail(context: Context) {
        if (_uiState.value.modoCadastro) {
            cadastrarComEmail(context)
        } else {
            entrarComEmail(context)
        }
    }

    private fun entrarComEmail(context: Context) {
        if (!validarCampos(context)) return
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
                    is FirebaseAuthInvalidCredentialsException -> context.getString(R.string.erro_email_senha_incorretos)
                    is FirebaseAuthInvalidUserException -> when (ex.errorCode) {
                        "ERROR_USER_NOT_FOUND" -> context.getString(R.string.erro_usuario_nao_encontrado)
                        "ERROR_USER_DISABLED" -> context.getString(R.string.erro_conta_desativada)
                        else -> context.getString(R.string.erro_encontrar_usuario)
                    }
                    else -> String.format(context.getString(R.string.erro_login_generico), ex.localizedMessage)
                }
                _uiState.update { it.copy(carregando = false, mensagemErroGeral = msg) }
            }
        }
    }

    private fun cadastrarComEmail(context: Context) {
        if (!validarCampos(context)) return
        _uiState.update { it.copy(carregando = true) }

        viewModelScope.launch {
            val nomeTrim = _uiState.value.nome.trim()
            val emailTrim = _uiState.value.email.trim()
            val senhaTrim = _uiState.value.senha.trim()

            try {
                auth.createUserWithEmailAndPassword(emailTrim, senhaTrim).await()
                val userId = auth.currentUser?.uid

                if (userId != null) {
                    criarPerfilBasico(userId, nomeTrim, emailTrim, context)
                } else {
                    _uiState.update {
                        it.copy(carregando = false, mensagemErroGeral = context.getString(R.string.erro_obter_id))
                    }
                }
            } catch (ex: Exception) {
                val msg = when (ex) {
                    is FirebaseAuthUserCollisionException -> context.getString(R.string.erro_email_cadastrado)
                    is FirebaseAuthWeakPasswordException -> context.getString(R.string.erro_senha_fraca)
                    is FirebaseAuthInvalidCredentialsException -> context.getString(R.string.erro_email_invalido)
                    else -> String.format(context.getString(R.string.erro_cadastro_generico), ex.localizedMessage)
                }
                _uiState.update { it.copy(carregando = false, mensagemErroGeral = msg) }
            }
        }
    }

    private suspend fun garantirNomePreenchido(userId: String, email: String, displayName: String? = null) {
        try {
            val docRef = firestore.collection("users").document(userId)
            val document = docRef.get().await()

            val nomeAtual = document.getString("name")
            if (nomeAtual.isNullOrBlank()) {
                val nomeResolvido = displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: nomeAPartirDoEmail(email)
                docRef.set(mapOf("name" to nomeResolvido), SetOptions.merge()).await()
            }
        } catch (_: Exception) {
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
            .ifBlank { getApplication<Application>().getString(R.string.usuario_padrao) }
    }

    private suspend fun criarPerfilBasico(userId: String, nomeUsuario: String, emailUsuario: String, context: Context) {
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
                    mensagemErroGeral = String.format(context.getString(R.string.erro_criar_perfil), ex.localizedMessage)
                )
            }
        }
    }

    fun autenticarComGoogleToken(idToken: String) {
        limparErros()
        _uiState.update { it.copy(carregandoGoogle = true) }
        val context = getApplication<Application>()

        viewModelScope.launch {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken.trim(), null)
                auth.signInWithCredential(credential).await()

                val user = auth.currentUser
                val userId = user?.uid

                if (userId == null) {
                    _uiState.update {
                        it.copy(carregandoGoogle = false, mensagemErroGeral = context.getString(R.string.erro_obter_id))
                    }
                    return@launch
                }

                val email = user.email.orEmpty()
                val nomeResolvido = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: nomeAPartirDoEmail(email)
                val photoUrl = user.photoUrl?.toString().orEmpty()

                var ehContaNova = false
                try {
                    val docRef = firestore.collection("users").document(userId)
                    val document = docRef.get().await()
                    ehContaNova = !document.exists()

                    if (ehContaNova) {
                        val dados = hashMapOf(
                            "name" to nomeResolvido,
                            "email" to email,
                            "photoUrl" to photoUrl,
                            "provider" to "google",
                            "createdAt" to System.currentTimeMillis()
                        )
                        docRef.set(dados, SetOptions.merge()).await()
                    } else {
                        val atualizacoes = mutableMapOf<String, Any>()
                        if (document.getString("name").isNullOrBlank()) atualizacoes["name"] = nomeResolvido
                        if (document.getString("email").isNullOrBlank() && email.isNotBlank()) atualizacoes["email"] = email
                        if (document.getString("photoUrl").isNullOrBlank() && photoUrl.isNotBlank()) atualizacoes["photoUrl"] = photoUrl
                        if (atualizacoes.isNotEmpty()) {
                            docRef.set(atualizacoes, SetOptions.merge()).await()
                        }
                    }
                } catch (_: Exception) {
                    // Auth já concluiu; não bloqueia o login se o Firestore estiver offline ou lento.
                }

                runCatching { TokenSyncWorker.agendar(getApplication(), userId) }

                _uiState.update {
                    it.copy(
                        carregandoGoogle = false,
                        autenticadoComSucesso = true,
                        ehContaNova = ehContaNova
                    )
                }
            } catch (ex: Exception) {
                val msg = when (ex) {
                    is FirebaseAuthInvalidCredentialsException -> context.getString(R.string.erro_email_senha_incorretos)
                    is FirebaseAuthInvalidUserException -> context.getString(R.string.erro_conta_desativada)
                    else -> String.format(context.getString(R.string.erro_autenticacao_generica), ex.localizedMessage)
                }
                _uiState.update {
                    it.copy(carregandoGoogle = false, mensagemErroGeral = msg)
                }
            }
        }
    }
}