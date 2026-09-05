package com.ap.pautaa.update

import android.app.Activity
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.tasks.Task
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Gere as atualizações In-App da Google Play (Play Core / Play Feature Delivery).
 *
 * Usa o modo FLEXIBLE: o professor continua a usar o Pautaa normalmente
 * enquanto a atualização baixa em segundo plano; só é interrompido no
 * fim, quando é convidado a reiniciar a app para concluir a instalação.
 *
 * IMPORTANTE: `registerForActivityResult` só pode ser chamado enquanto a
 * Activity ainda está CREATED (antes de STARTED). Por isso esta classe
 * TEM de ser instanciada em `onCreate`, nunca dentro de um `remember { }`
 * de um Composable (o Composable já corre depois de RESUMED e isso causa
 * `IllegalStateException: LifecycleOwner ... attempting to register while
 * current state is RESUMED`).
 *
 * Uso correto — MainActivity:
 *
 *   class MainActivity : ComponentActivity() {
 *       private lateinit var inAppUpdateManager: InAppUpdateManager
 *
 *       override fun onCreate(savedInstanceState: Bundle?) {
 *           super.onCreate(savedInstanceState)
 *           inAppUpdateManager = InAppUpdateManager(this)
 *
 *           setContent {
 *               App(inAppUpdateManager = inAppUpdateManager)
 *           }
 *       }
 *   }
 *
 * Dentro do App() Composable, o registo do listener de progresso e a
 * verificação de atualização (que não mexem no ActivityResultLauncher)
 * continuam num DisposableEffect normal:
 *
 *   DisposableEffect(inAppUpdateManager) {
 *       inAppUpdateManager?.registrar()
 *       inAppUpdateManager?.verificarAtualizacao()
 *       onDispose { inAppUpdateManager?.limpar() }
 *   }
 *
 *   // Quando quiseres mostrar o botão/snackbar "Reiniciar para atualizar":
 *   if (inAppUpdateManager?.downloadConcluido == true) {
 *       Snackbar(action = { TextButton(onClick = { inAppUpdateManager.completarAtualizacao() }) { Text("Reiniciar") } }) {
 *           Text("Atualização pronta")
 *       }
 *   }
 */
class InAppUpdateManager(private val activity: ComponentActivity) {

    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(activity)

    private var installStateListener: InstallStateUpdatedListener? = null

    /** true quando o download flexível terminou e falta só reiniciar a app. */
    var downloadConcluido: Boolean by mutableStateOf(false)
        private set

    /** true enquanto o download está em progresso (para mostrar um indicador discreto, se quiseres). */
    var baixando: Boolean by mutableStateOf(false)
        private set

    private val updateLauncher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                Log.w(TAG, "Utilizador cancelou ou falhou o fluxo de atualização (resultCode=${result.resultCode})")
            }
        }

    /** Regista o listener de progresso. Chamar em onCreate/DisposableEffect. */
    fun registrar() {
        if (installStateListener != null) return
        val listener = InstallStateUpdatedListener { state -> onEstadoAtualizado(state) }
        installStateListener = listener
        appUpdateManager.registerListener(listener)
    }

    /** Remove o listener. Chamar em onDestroy/onDispose. */
    fun limpar() {
        installStateListener?.let { appUpdateManager.unregisterListener(it) }
        installStateListener = null
    }

    /**
     * Verifica se há atualização disponível na Play Store e, se o tipo
     * FLEXIBLE for permitido, inicia o fluxo automaticamente.
     */
    fun verificarAtualizacao() {
        val appUpdateInfoTask: Task<AppUpdateInfo> = appUpdateManager.appUpdateInfo

        appUpdateInfoTask.addOnSuccessListener { info ->
            val disponivel = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
            val flexivelPermitido = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)

            if (disponivel && flexivelPermitido) {
                iniciarAtualizacaoFlexivel(info)
            } else if (
                info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            ) {
                // Havia uma atualização flexível a meio (ex.: app foi fechada durante o download).
                // Retoma o fluxo para não perder o progresso.
                iniciarAtualizacaoFlexivel(info)
            }
        }.addOnFailureListener { erro ->
            Log.w(TAG, "Falha ao verificar atualização In-App", erro)
        }
    }

    private fun iniciarAtualizacaoFlexivel(info: AppUpdateInfo) {
        try {
            appUpdateManager.startUpdateFlowForResult(
                info,
                updateLauncher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Não foi possível iniciar o fluxo de atualização flexível", e)
        }
    }

    private fun onEstadoAtualizado(state: InstallState) {
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                baixando = true
            }
            InstallStatus.DOWNLOADED -> {
                baixando = false
                downloadConcluido = true
            }
            InstallStatus.INSTALLED, InstallStatus.CANCELED, InstallStatus.FAILED -> {
                baixando = false
                downloadConcluido = false
            }
            else -> Unit
        }
    }

    /**
     * Conclui a atualização flexível já baixada (reinicia a app para
     * aplicar a nova versão). Chamar a partir da ação do Snackbar/botão.
     */
    fun completarAtualizacao() {
        appUpdateManager.completeUpdate()
    }

    companion object {
        private const val TAG = "InAppUpdateManager"
    }
}
