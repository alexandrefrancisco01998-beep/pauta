package com.ap.pautaa.main.ui.perfil

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed interface LoginUiState {
    object Idle : LoginUiState
    object Loading : LoginUiState
    object Success : LoginUiState
    data class Error(val message: String) : LoginUiState
}

class LoginViewModel : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun fazerLoginEmail(email: String, senha: String) {
        val emailTrim = email.trim()
        val senhaTrim = senha.trim()

        if (emailTrim.isEmpty() || senhaTrim.isEmpty()) {
            _uiState.value = LoginUiState.Error("Preencha todos os campos")
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState.Loading
            try {
                Log.d("LOGIN_DEBUG", "Iniciando login com email para: $emailTrim")
                auth.signInWithEmailAndPassword(emailTrim, senhaTrim).await()
                Log.d("LOGIN_DEBUG", "Login com email bem-sucedido!")
                _uiState.value = LoginUiState.Success
            } catch (e: FirebaseAuthException) {
                val errorCode = e.errorCode
                val errorMsg = e.localizedMessage ?: e.message ?: "Erro desconhecido"
                Log.e("LOGIN_DEBUG", "FirebaseAuthException code [$errorCode]: $errorMsg", e)
                _uiState.value = LoginUiState.Error("Auth Error ($errorCode): $errorMsg")
            } catch (e: Exception) {
                val errorMsg = e.localizedMessage ?: e.message ?: "Erro desconhecido"
                Log.e("LOGIN_DEBUG", "Exceção geral no login por email: $errorMsg", e)
                _uiState.value = LoginUiState.Error("Erro: $errorMsg")
            }
        }
    }

    fun fazerLoginComCredencial(credential: AuthCredential) {
        viewModelScope.launch {
            _uiState.value = LoginUiState.Loading
            try {
                Log.d("LOGIN_DEBUG", "Iniciando autenticação com credencial (Google/Outro)...")
                auth.signInWithCredential(credential).await()
                Log.d("LOGIN_DEBUG", "Autenticação com credencial bem-sucedida!")
                _uiState.value = LoginUiState.Success
            } catch (e: FirebaseAuthException) {
                val errorCode = e.errorCode
                val errorMsg = e.localizedMessage ?: e.message ?: "Erro desconhecido"
                Log.e("LOGIN_DEBUG", "FirebaseAuthException na credencial code [$errorCode]: $errorMsg", e)
                _uiState.value = LoginUiState.Error("Google Auth Error ($errorCode): $errorMsg")
            } catch (e: Exception) {
                val errorMsg = e.localizedMessage ?: e.message ?: "Erro desconhecido"
                Log.e("LOGIN_DEBUG", "Exceção geral na credencial: $errorMsg", e)
                _uiState.value = LoginUiState.Error("Erro Google: $errorMsg")
            }
        }
    }

    fun resetState() {
        _uiState.value = LoginUiState.Idle
    }
}