package com.ap.pautaa.util

import com.google.firebase.functions.FirebaseFunctionsException

/**
 * Utilitário para formatar exceções do Firebase Cloud Functions / Neon SQL em mensagens claras para o usuário.
 */
object FirebaseErrorUtils {

    fun formatarMensagemErro(e: Throwable): String {
        if (e is FirebaseFunctionsException) {
            val msg = e.message ?: ""
            return when (e.code) {
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> {
                    val textoLiso = msg.replace(Regex("^[A-Z_]+:\\s*"), "").trim()
                    if (textoLiso.isNotEmpty() && !textoLiso.equals("PERMISSION_DENIED", ignoreCase = true)) {
                        textoLiso
                    } else {
                        "Você não tem permissão para realizar esta operação. Certifique-se de estar vinculado a uma escola."
                    }
                }
                FirebaseFunctionsException.Code.NOT_FOUND -> {
                    "A escola, turma ou registro solicitado não foi encontrado no banco Neon SQL."
                }
                FirebaseFunctionsException.Code.UNAUTHENTICATED -> {
                    "Sessão não autenticada. Por favor, faça login na sua conta para continuar."
                }
                FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED -> {
                    "Muitas requisições enviadas ao mesmo tempo. Por favor, aguarde alguns instantes."
                }
                FirebaseFunctionsException.Code.ALREADY_EXISTS -> {
                    "Este registro já existe no sistema."
                }
                FirebaseFunctionsException.Code.INVALID_ARGUMENT -> {
                    msg.replace(Regex("^[A-Z_]+:\\s*"), "").trim().ifEmpty {
                        "Dados informados são inválidos."
                    }
                }
                else -> {
                    val textoLiso = msg.replace(Regex("^[A-Z_]+:\\s*"), "").trim()
                    textoLiso.ifEmpty { "Erro ao consultar o servidor Neon SQL. Tente novamente." }
                }
            }
        }

        val mensagem = e.localizedMessage ?: e.message ?: ""
        return when {
            mensagem.contains("Unable to resolve host", ignoreCase = true) ||
            mensagem.contains("ConnectException", ignoreCase = true) ||
            mensagem.contains("timeout", ignoreCase = true) -> {
                "Falha na conexão com a internet. Verifique sua rede e tente novamente."
            }
            mensagem.contains("relation", ignoreCase = true) && mensagem.contains("does not exist", ignoreCase = true) -> {
                "As tabelas do banco Neon SQL não foram encontradas. Execute o arquivo schema_neon.sql no Neon."
            }
            else -> mensagem.ifEmpty { "Ocorreu um erro inesperado. Tente novamente." }
        }
    }
}
