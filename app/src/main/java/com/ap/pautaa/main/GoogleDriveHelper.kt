
package com.ap.pautaa

import android.app.ProgressDialog
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import com.itextpdf.text.factories.GreekAlphabetFactory.getString
class GoogleDriveHelper(private val context: Context) {

    companion object {
        private const val TAG = "GoogleDriveHelper"
        const val REQUEST_CODE_SIGN_IN = 1001
    }

    private var googleSignInClient: GoogleSignInClient? = null
    private var driveService: Drive? = null
    private var progressDialog: ProgressDialog? = null

    init {
        configurarGoogleSignIn()
        verificarAutenticacaoExistente()
    }

    private fun configurarGoogleSignIn() {
        Log.d(TAG, "Configurando Google Sign-In...")

        val signInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
            .build()

        googleSignInClient = GoogleSignIn.getClient(context, signInOptions)
        Log.d(TAG, "Google Sign-In configurado")
    }

    private fun verificarAutenticacaoExistente() {
        Log.d(TAG, "Verificando autenticacao existente...")

        val account = GoogleSignIn.getLastSignedInAccount(context)
        if (account != null && GoogleSignIn.hasPermissions(account, Scope(DriveScopes.DRIVE_FILE))) {
            Log.d(TAG, "Conta encontrada: ${account.email}")
            inicializarDriveService(account)
        } else {
            Log.d(TAG, "Nenhuma conta autenticada encontrada")
        }
    }

    fun isUsuarioAutenticado(): Boolean {
        val autenticado = driveService != null
        Log.d(TAG, "isUsuarioAutenticado: $autenticado")
        return autenticado
    }

    fun getSignInIntent(): Intent {
        if (googleSignInClient == null) {
            configurarGoogleSignIn()
        }
        return googleSignInClient!!.signInIntent
    }

    fun processarResultadoLogin(data: Intent?): Boolean {
        Log.d(TAG, "Processando resultado do login...")

        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(Exception::class.java)

            Log.d(TAG, "Conta obtida: ${account.email}")
            inicializarDriveService(account)

            Toast.makeText(context, getString(R.string.login_realizado_com_sucesso_2), Toast.LENGTH_SHORT).show()
            true

        } catch (e: Exception) {
            Log.e(TAG, "Erro no login: ${e.message}", e)
            Toast.makeText(context, "Erro no login: ${e.message}", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun inicializarDriveService(account: GoogleSignInAccount) {
        Log.d(TAG, "Inicializando Drive Service...")

        try {
            val credential = GoogleAccountCredential.usingOAuth2(
                context,
                listOf(DriveScopes.DRIVE_FILE)
            )
            credential.selectedAccount = account.account

            driveService = Drive.Builder(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                credential
            )
                .setApplicationName("PAUTAA - Sistema Educacional")
                .build()

            Log.d(TAG, "Drive Service inicializado com sucesso")

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao inicializar Drive Service: ${e.message}", e)
        }
    }

    fun fazerBackupParaDrive(
        turmaId: Long,
        turmaNome: String,
        dadosJson: String,
        onSucesso: ((String) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        Log.d(TAG, "Iniciando backup para Google Drive")
        Log.d(TAG, "Turma: $turmaNome (ID: $turmaId)")

        if (driveService == null) {
            Log.e(TAG, "Drive Service nao inicializado")
            onErro?.invoke("Drive nao inicializado")
            return
        }

        CoroutineScope(Dispatchers.Main).launch {
            progressDialog = ProgressDialog(context).apply {
                setMessage("Salvando backup no Google Drive...")
                setCancelable(false)
                show()
            }

            withContext(Dispatchers.IO) {
                try {
                    val nomeArquivo = "backup_turma_${turmaId}_${turmaNome.replace(" ", "")}.json"
                    Log.d(TAG, "Nome do arquivo: $nomeArquivo")

                    val arquivoExistente = buscarArquivoPorNome(nomeArquivo)

                    val file = if (arquivoExistente != null) {
                        Log.d(TAG, "Atualizando arquivo existente (ID: ${arquivoExistente.id})")
                        atualizarArquivo(arquivoExistente.id, dadosJson)
                    } else {
                        Log.d(TAG, "Criando novo arquivo")
                        criarArquivo(nomeArquivo, dadosJson)
                    }

                    if (file == null) {
                        throw Exception("Falha ao criar/atualizar arquivo")
                    }

                    Log.d(TAG, "Backup salvo com sucesso! Nome: ${file.name} ID: ${file.id}")

                    withContext(Dispatchers.Main) {
                        progressDialog?.dismiss()

                        android.app.AlertDialog.Builder(context)
                            .setTitle(getString(R.string.backup_salvo_no_google_drive))
                            .setMessage(
                                "Turma: $turmaNome\n\n" +
                                        "Arquivo: ${file.name}\n\n" +
                                        (if (arquivoExistente != null) "Backup atualizado" else "Novo backup criado") +
                                        " com sucesso no Google Drive."
                            )
                            .setPositiveButton("OK") { dialog, _ -> dialog.dismiss() }
                            .setNeutralButton(getString(R.string.abrir_drive)) { dialog, _ ->
                                abrirGoogleDrive()
                                dialog.dismiss()
                            }
                            .show()

                        onSucesso?.invoke(file.id)
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao fazer backup: ${e.message}", e)

                    withContext(Dispatchers.Main) {
                        progressDialog?.dismiss()
                        Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                        onErro?.invoke(e.message ?: "Erro desconhecido")
                    }
                }
            }
        }
    }

    suspend fun restaurarBackupDoDrive(
        fileId: String,
        backupManager: BackupManager,
        onSucesso: (() -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val dadosJson = baixarArquivo(fileId)

        if (dadosJson != null) {
            backupManager.restaurarDeGoogleDriveSimples(
                dadosJson = dadosJson,
                onSucesso = onSucesso,
                onErro = onErro
            )
        } else {
            onErro?.invoke("Erro ao baixar arquivo")
        }
    }

    private suspend fun buscarArquivoPorNome(nomeArquivo: String): File? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "Buscando arquivo: $nomeArquivo")

                val result = driveService!!.files().list()
                    .setQ("name='$nomeArquivo' and trashed=false")
                    .setSpaces("drive")
                    .setFields("files(id, name, modifiedTime)")
                    .execute()

                val arquivo = result.files.firstOrNull()
                if (arquivo != null) {
                    Log.d(TAG, "Arquivo encontrado: ${arquivo.id}")
                } else {
                    Log.d(TAG, "Arquivo nao encontrado")
                }
                arquivo

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar arquivo: ${e.message}", e)
                null
            }
        }
    }

    private suspend fun criarArquivo(nomeArquivo: String, dadosJson: String): File? {
        return withContext(Dispatchers.IO) {
            try {
                val fileMetadata = File().apply {
                    name = nomeArquivo
                    mimeType = "application/json"
                }

                val mediaContent = com.google.api.client.http.ByteArrayContent(
                    "application/json",
                    dadosJson.toByteArray()
                )

                driveService!!.files()
                    .create(fileMetadata, mediaContent)
                    .setFields("id, name, webViewLink")
                    .execute()

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao criar arquivo: ${e.message}", e)
                null
            }
        }
    }

    private suspend fun atualizarArquivo(fileId: String, dadosJson: String): File? {
        return withContext(Dispatchers.IO) {
            try {
                val mediaContent = com.google.api.client.http.ByteArrayContent(
                    "application/json",
                    dadosJson.toByteArray()
                )

                driveService!!.files()
                    .update(fileId, null, mediaContent)
                    .setFields("id, name, modifiedTime")
                    .execute()

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao atualizar arquivo: ${e.message}", e)
                null
            }
        }
    }

    suspend fun obterPastaBackupId(): String? {
        return "root"
    }

    suspend fun listarArquivosBackup(folderId: String): List<File> {
        return withContext(Dispatchers.IO) {
            try {
                val result = driveService!!.files().list()
                    .setQ("mimeType='application/json' and trashed=false")
                    .setSpaces("drive")
                    .setFields("files(id, name, modifiedTime)")
                    .execute()

                result.files ?: emptyList()
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao listar backups: ${e.message}")
                emptyList()
            }
        }
    }

    suspend fun baixarArquivo(fileId: String): String? {
        return withContext(Dispatchers.IO) {
            try {
                val output = java.io.ByteArrayOutputStream()

                driveService!!.files()
                    .get(fileId)
                    .executeMediaAndDownloadTo(output)

                output.toString("UTF-8")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao baixar backup: ${e.message}")
                null
            }
        }
    }

    suspend fun lerBackupComoString(): String? {
        if (driveService == null) {
            Log.e(TAG, "Drive Service nao inicializado")
            return null
        }

        return try {
            val arquivos = listarArquivosBackup("root")

            if (arquivos.isEmpty()) {
                throw Exception("Nenhum backup encontrado no Drive")
            }

            val arquivoMaisRecente = arquivos.maxByOrNull { it.modifiedTime.value }
                ?: throw Exception("Erro ao determinar backup mais recente")

            Log.d(TAG, "Baixando backup: ${arquivoMaisRecente.name}")

            baixarArquivo(arquivoMaisRecente.id)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao ler backup do Drive: ${e.message}", e)
            null
        }
    }

    private fun abrirGoogleDrive() {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = android.net.Uri.parse("https://drive.google.com/drive/folders/")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            Log.d(TAG, "Abrindo Google Drive no navegador")
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao abrir Drive: ${e.message}", e)
            Toast.makeText(context, getString(R.string.erro_ao_abrir_drive), Toast.LENGTH_SHORT).show()
        }
    }

    fun fazerLogout(onComplete: (() -> Unit)? = null) {
        Log.d(TAG, "Fazendo logout...")

        googleSignInClient?.signOut()?.addOnCompleteListener {
            driveService = null
            Log.d(TAG, "Logout realizado")
            onComplete?.invoke()
        }
    }
}